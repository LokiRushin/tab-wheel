package com.tabwheel;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.LongSupplier;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.Keybind;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Glue between the input (AWT thread), the game (client thread) and the overlay. Input calls only touch the
 * gesture under one lock and read snapshots; the one game action per release runs on the client thread.
 */
public final class WheelController implements WheelInput.Controller
{
	private static final Logger log = LoggerFactory.getLogger(WheelController.class);

	/** Wheel radius at 100 % size, canvas pixels. */
	static final int POINTER_RADIUS = 78;
	/** Key Remapping's idle chatbox text ("Press Enter to Chat..."). */
	private static final String PRESS_ENTER_TO_CHAT = "Press Enter to Chat...";

	/** What the client thread last saw, read by the other threads. Immutable. */
	private static final class Snapshot
	{
		final boolean loggedIn;
		final boolean typing;
		final boolean[] usable; // by Tab ordinal; null = not read yet (shown as all available)
		final Tab open;
		final Rectangle minimap; // null = none or hidden
		final int canvasW;
		final int canvasH;

		Snapshot(boolean loggedIn, boolean typing, boolean[] usable, Tab open, Rectangle minimap, int canvasW, int canvasH)
		{
			this.loggedIn = loggedIn;
			this.typing = typing;
			this.usable = usable;
			this.open = open;
			this.minimap = minimap;
			this.canvasW = canvasW;
			this.canvasH = canvasH;
		}
	}

	private final Client client;
	private final ClientThread clientThread;
	private final TabWheelConfig config;
	private final GameTabs gameTabs;
	private final TabHistory history;
	private final LongSupplier clock;
	private final ReportHistory reportHistory = new ReportHistory();

	private final Object lock = new Object();
	private final Gesture gesture = new Gesture(); // guarded by lock
	private List<Tab> held = Collections.emptyList(); // the slices of the hold in progress, guarded by lock
	private boolean minimapFallbackRecorded; // guarded by lock

	private volatile List<Tab> slices = Collections.emptyList();
	private volatile Set<Tab> hiddenByUs = Collections.emptySet();
	private Set<Tab> lastHiddenGiven; // client thread
	private volatile boolean panelShowing;
	private volatile Snapshot snap = new Snapshot(false, false, null, null, null, 0, 0);

	public WheelController(Client client, ClientThread clientThread, TabWheelConfig config, GameTabs gameTabs,
		TabHistory history, LongSupplier clockMs)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.config = config;
		this.gameTabs = gameTabs;
		this.history = history;
		this.clock = clockMs;
		reload();
	}

	/** Re-reads the tab order (config changed). */
	public void reload()
	{
		slices = Collections.unmodifiableList(WheelOrder.enabled(WheelOrder.parse(config.order())));
	}

	/**
	 * Client thread, every client tick. Returns whether the preview's game state changed.
	 *
	 * The game state and the open panel are read every tick. Which tabs the game offers and where the minimap is are
	 * read only while someone can see them (a hold is in progress, or the side panel's preview is showing): the wheel
	 * appears 100 ms after the press, several ticks later, and a pick checks the tab again when it acts. Whether chat
	 * takes typing is read only while a shortcut key is set.
	 */
	public boolean onClientTick()
	{
		boolean loggedIn = GameTabs.inGame(client.getGameState());
		int panel = gameTabs.openPanel();
		history.onPanel(panel);
		Snapshot previous = snap;
		boolean live = loggedIn && (panelShowing || holding()); // out of the game: no tabs to read (shown as available)
		boolean[] usable = previous.usable;
		Rectangle mapBounds = previous.minimap;
		if (live)
		{
			Set<Tab> ours = hiddenByUs;
			usable = new boolean[Tab.ALL.length];
			for (Tab t : Tab.ALL)
			{
				usable[t.ordinal()] = gameTabs.usable(t, ours);
			}
			if (Arrays.equals(usable, previous.usable))
			{
				usable = previous.usable;
			}
			Widget map = config.placement() == Placement.MINIMAP ? gameTabs.minimap() : null;
			mapBounds = map == null ? null : map.getBounds();
		}
		Keybind key = config.shortcutKey();
		boolean typing = key != null && !Keybind.NOT_SET.equals(key) && typingNow();
		Tab open = Tab.byPanel(panel);
		int w = client.getCanvasWidth();
		int h = client.getCanvasHeight();
		if (loggedIn != previous.loggedIn || typing != previous.typing || usable != previous.usable || open != previous.open
			|| !java.util.Objects.equals(mapBounds, previous.minimap) || w != previous.canvasW || h != previous.canvasH)
		{
			snap = new Snapshot(loggedIn, typing, usable, open, mapBounds, w, h);
		}
		return loggedIn != previous.loggedIn || (loggedIn && (open != previous.open || usable != previous.usable));
	}

	/** EDT: the side panel (and its preview) was shown or hidden. */
	void setPanelShowing(boolean showing)
	{
		panelShowing = showing;
	}

	boolean panelShowing()
	{
		return panelShowing;
	}

	private boolean holding()
	{
		synchronized (lock)
		{
			return gesture.active();
		}
	}

	/** Ring Menu's typing check: a text prompt is open, or chat takes characters (not Key Remapping's idle lock). */
	private boolean typingNow()
	{
		if (client.getFocusedInputFieldWidget() != null || client.getVarcIntValue(VarClientID.MESLAYERMODE) != 0)
		{
			return true;
		}
		Widget chatbox = client.getWidget(InterfaceID.Chatbox.UNIVERSE);
		if (chatbox == null || chatbox.getOnKeyListener() == null)
		{
			return false;
		}
		Widget input = client.getWidget(InterfaceID.Chatbox.INPUT);
		String text = input == null ? null : input.getText();
		return text == null || !text.endsWith(PRESS_ENTER_TO_CHAT);
	}

	public Set<Tab> hiddenByUs()
	{
		return hiddenByUs;
	}

	ReportHistory reportHistory()
	{
		return reportHistory;
	}

	/** Called every frame; only stores a new set when it changed. The set passed must not be changed afterwards. */
	public void setHiddenByUs(Set<Tab> tabs)
	{
		if (tabs == lastHiddenGiven)
		{
			return; // TabHider hands out the same set until it changes
		}
		lastHiddenGiven = tabs;
		if (tabs.equals(hiddenByUs))
		{
			return;
		}
		hiddenByUs = tabs.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(EnumSet.copyOf(tabs));
	}

	/** Drop any hold in progress without acting (focus lost, logout, plugin off). */
	public void cancel()
	{
		synchronized (lock)
		{
			if (gesture.active())
			{
				log.debug("Tab Wheel: hold cancelled");
			}
			gesture.cancel();
		}
	}

	// ------------------------------------------------------------------ WheelInput.Controller (AWT thread)

	@Override
	public boolean enabled()
	{
		return snap.loggedIn;
	}

	@Override
	public MouseButton mouseButton()
	{
		return config.mouseButton();
	}

	@Override
	public Keybind keybind()
	{
		return config.shortcutKey();
	}

	@Override
	public boolean blockUnusedSideButtons()
	{
		return config.blockSideButtons();
	}

	@Override
	public boolean typingTarget()
	{
		return snap.typing;
	}

	@Override
	public void begin(int x, int y)
	{
		synchronized (lock)
		{
			List<Tab> s = slices;
			if (gesture.press(clock.getAsLong(), x, y, s.size()))
			{
				held = s;
				minimapFallbackRecorded = false;
				log.debug("Tab Wheel: begin at {},{} ({} slices)", x, y, s.size());
			}
		}
	}

	@Override
	public void moved(int x, int y)
	{
		synchronized (lock)
		{
			gesture.move(x, y);
		}
	}

	@Override
	public void end(int x, int y)
	{
		Gesture.Outcome out;
		List<Tab> s;
		synchronized (lock)
		{
			if (!gesture.active())
			{
				return;
			}
			out = gesture.release(clock.getAsLong(), x, y);
			s = held;
		}
		log.debug("Tab Wheel: end at {},{}: {}", x, y, out);
		if (out.kind != Gesture.Kind.NONE)
		{
			clientThread.invoke(() -> act(out, s));
		}
	}

	@Override
	public void lost()
	{
		log.debug("Tab Wheel: release lost");
		reportHistory.record(ReportHistory.Event.RELEASE_LOST);
		cancel();
	}

	// ------------------------------------------------------------------ client thread

	private void act(Gesture.Outcome out, List<Tab> s)
	{
		Tab tab;
		if (out.kind == Gesture.Kind.PICK)
		{
			tab = out.index >= 0 && out.index < s.size() ? s.get(out.index) : null;
		}
		else
		{
			tab = Tab.byPanel(history.jumpTarget());
		}
		if (tab == null)
		{
			log.debug("Tab Wheel: {}: no tab", out.kind);
			reportHistory.record(ReportHistory.Event.NO_TAB);
			return;
		}
		if (!gameTabs.usable(tab, hiddenByUs))
		{
			log.debug("Tab Wheel: {} is not offered by the game now, nothing done", tab.label());
			reportHistory.record(ReportHistory.Event.TAB_UNAVAILABLE);
			return;
		}
		int before = gameTabs.openPanel();
		boolean ran = gameTabs.press(tab);
		log.debug("Tab Wheel: pressed {} ({}): panel {} -> {}", tab.label(), ran ? "ran" : "no listener", before,
			gameTabs.openPanel());
		if (!ran)
		{
			reportHistory.record(ReportHistory.Event.NO_TAB_LISTENER);
		}
	}

	// ------------------------------------------------------------------ overlay

	/** The wheel to draw now, or null (nothing held, before the show delay, or no slices). */
	public WheelView view()
	{
		int px;
		int py;
		int hover;
		List<Tab> s;
		Snapshot sn;
		boolean atMinimap;
		synchronized (lock)
		{
			if (!gesture.visible(clock.getAsLong()) || held.isEmpty())
			{
				return null;
			}
			px = gesture.pressX();
			py = gesture.pressY();
			hover = gesture.hover();
			s = held;
			sn = snap;
			atMinimap = config.placement() == Placement.MINIMAP;
			if (atMinimap && sn.minimap == null && !minimapFallbackRecorded)
			{
				reportHistory.record(ReportHistory.Event.MINIMAP_FALLBACK);
				minimapFallbackRecorded = true;
			}
		}
		int cx;
		int cy;
		int r;
		if (atMinimap && sn.minimap != null)
		{
			Rectangle m = sn.minimap;
			cx = m.x + m.width / 2;
			cy = m.y + m.height / 2;
			r = Math.max(m.width, m.height) / 2 + 4;
		}
		else
		{
			// the settings panel keeps this in 60..160; a hand-edited or damaged profile value must not break the wheel
			r = (int) Math.round(POINTER_RADIUS * clamp(config.size(), 60, 160) / 100.0);
			cx = clamp(px, r, sn.canvasW - r);
			cy = clamp(py, r, sn.canvasH - r);
		}
		return wheelView(cx, cy, r, s, sn.usable, hover, sn.open);
	}

	/** EDT: shows the proposed order with the latest game state, or all tabs available before login. */
	WheelView previewView(int cx, int cy, int radius, List<Tab> tabs)
	{
		Snapshot sn = snap;
		return wheelView(cx, cy, radius, tabs, sn.loggedIn ? sn.usable : null, -1, sn.loggedIn ? sn.open : null); // null: all available
	}

	private static WheelView wheelView(int cx, int cy, int radius, List<Tab> tabs, boolean[] available, int hover, Tab open)
	{
		boolean[] usable = new boolean[tabs.size()];
		for (int i = 0; i < usable.length; i++)
		{
			usable[i] = available == null || available[tabs.get(i).ordinal()];
		}
		return new WheelView(cx, cy, radius, tabs, usable, hover, open);
	}

	private static int clamp(int v, int lo, int hi)
	{
		return hi < lo ? v : Math.max(lo, Math.min(hi, v));
	}
}
