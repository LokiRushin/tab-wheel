package com.tabwheel;

import com.google.inject.Provides;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.FocusChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.widgets.Widget;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.ConfigProfile;
import net.runelite.client.config.RuneLiteConfig;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = TabWheelPlugin.NAME,
	description = "Hold a key or mouse button and flick to switch side-panel tabs",
	tags = {"tab", "wheel", "radial", "hotkey", "mouse", "interface"}
)
public class TabWheelPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(TabWheelPlugin.class);
	static final String NAME = "Tab Wheel";
	/** Shown in bug reports; raise it with every Plugin Hub update (BugReportTest keeps it equal to build.gradle). */
	static final String VERSION = "1.1.0";

	static final String SIDE_BUTTON_HINT =
		"Tab Wheel: to use a side mouse button, switch off \"Block extra mouse buttons\" in RuneLite's settings.";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private TabWheelConfig config;

	@Inject
	private RuneLiteConfig runeLiteConfig;

	@Inject
	private MouseManager mouseManager;

	@Inject
	private KeyManager keyManager;

	/** Escape cancels a side-panel drag; the game canvas normally owns keyboard focus, so it arrives through KeyManager. */
	private final KeyListener panelEscape = new KeyListener()
	{
		@Override
		public void keyTyped(java.awt.event.KeyEvent e)
		{
		}

		@Override
		public void keyPressed(java.awt.event.KeyEvent e)
		{
			TabWheelPanel p = panel;
			if (p != null)
			{
				p.cancelOnEscape(e);
			}
		}

		@Override
		public void keyReleased(java.awt.event.KeyEvent e)
		{
		}
	};

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private PluginManager pluginManager;

	GameTabs gameTabs;
	WheelController controller;
	WheelInput input;
	TabHider hider;
	ChatFold chatFold;
	private WheelOverlay overlay;
	private volatile boolean running;
	private volatile ConfigProfile profile;
	private boolean hintShown;
	/** sprite id -> trimmed sprite; client thread only. */
	private final Map<Integer, BufferedImage> sprites = new HashMap<>();
	/** Last icon seen per tab, for the side panel (read on the Swing thread). */
	private final Map<Tab, BufferedImage> panelIcons = new ConcurrentHashMap<>();
	private TabWheelPanel panel;
	private NavigationButton navButton;
	private boolean navShown;

	@Override
	protected void startUp()
	{
		assert SwingUtilities.isEventDispatchThread();
		if (chatFold == null)
		{
			gameTabs = new GameTabs(client);
			// Keep track of shifted widgets if startup races the previous client-thread cleanup.
			chatFold = new ChatFold(client, gameTabs,
				folded -> configManager.setConfiguration(TabWheelConfig.GROUP, TabWheelConfig.CHAT_FOLDED, folded));
		}
		controller = new WheelController(client, clientThread, config, gameTabs, new TabHistory(), System::currentTimeMillis);
		input = new WheelInput(controller);
		hider = new TabHider(gameTabs);
		chatFold.setFolded(config.chatFolded());
		chatFold.setEnabled(config.chatFold());
		overlay = new WheelOverlay(controller, config, this::icon, FontManager::getRunescapeBoldFont);
		hintShown = false;
		profile = configManager.getProfile();
		running = true;
		mouseManager.registerMouseListener(input);
		mouseManager.registerMouseListener(chatFold.mouseListener());
		keyManager.registerKeyListener(input);
		keyManager.registerKeyListener(panelEscape);
		overlayManager.add(overlay);
		overlayManager.add(chatFold);
		panel = new TabWheelPanel(configManager, config, controller, panelIcons::get, this::copyBugReport);
		syncTickBoxes(config.order());
		navButton = NavigationButton.builder()
			.tooltip("Tab Wheel")
			.icon(TabWheelPanel.ringIcon())
			.priority(10)
			.panel(panel)
			.build();
		navShown = false;
		updateNavButton();
		log.info("Tab Wheel started");
	}

	@Subscribe
	public void onCommandExecuted(CommandExecuted event)
	{
		if ("tabwheelreport".equalsIgnoreCase(event.getCommand()))
		{
			copyBugReport();
		}
	}

	private void copyBugReport()
	{
		if (!running)
		{
			return;
		}
		WheelController session = controller;
		clientThread.invoke(() -> {
			if (!running || session != controller)
			{
				return;
			}
			ReportHistory history = session.reportHistory();
			String report = BugReport.build(bugReportEnvironment(), config, enabledPluginNames(),
				input.seenSideButtons(), history.snapshot());
			SwingUtilities.invokeLater(() -> copyToClipboard(report, history));
		});
	}

	private BugReport.Environment bugReportEnvironment()
	{
		return new BugReport.Environment(RuneLiteProperties.getVersion(),
			System.getProperty("os.name") + " " + System.getProperty("os.version"), System.getProperty("java.version"),
			BugReport.clientMode(gameTabs.topLevel(), client.isResized()), client.isStretchedEnabled(),
			client.getCanvasWidth(), client.getCanvasHeight(), client.getGameState(), runeLiteConfig.blockExtraMouseButtons(),
			hider.hasHiddenTabButtons(), hider.hasHiddenStoneRows(), chatFold.reportState());
	}

	private List<String> enabledPluginNames()
	{
		List<String> names = new ArrayList<>();
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (pluginManager.isPluginEnabled(plugin))
			{
				names.add(plugin.getName());
			}
		}
		return names;
	}

	/** Swing thread only. Each attempt queues one local chat message. */
	private void copyToClipboard(String report, ReportHistory history)
	{
		String message;
		try
		{
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(report), null);
			message = NAME + ": bug report copied - paste it in your message to the developer.";
		}
		catch (IllegalStateException | HeadlessException | SecurityException ex)
		{
			history.record(ReportHistory.Event.CLIPBOARD_UNAVAILABLE);
			message = NAME + ": system clipboard unavailable - bug report was not copied.";
		}
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(message)
			.build());
	}

	@Override
	protected void shutDown()
	{
		assert SwingUtilities.isEventDispatchThread();
		running = false;
		final ChatFold fold = chatFold;
		fold.setEnabled(false);
		mouseManager.unregisterMouseListener(input);
		mouseManager.unregisterMouseListener(fold.mouseListener());
		keyManager.unregisterKeyListener(input);
		keyManager.unregisterKeyListener(panelEscape);
		overlayManager.remove(overlay);
		overlayManager.remove(fold);
		if (navShown)
		{
			clientToolbar.removeNavigation(navButton);
			navShown = false;
		}
		if (panel != null)
		{
			panel.onDeactivate();
			panel = null;
		}
		input.cancel();
		controller.cancel();
		// the instances being stopped, not whatever the fields hold when the client thread gets to it: after a quick
		// off-and-on that would be the new ones, and the buttons the old hider hid would stay hidden
		final WheelInput in = input;
		final WheelController wc = controller;
		final TabHider th = hider;
		clientThread.invoke(() -> teardown(in, wc, th, fold));
	}

	/** Drops any hold and shows the tab and chat buttons again (client thread). */
	void teardown()
	{
		teardown(input, controller, hider, chatFold);
	}

	private void teardown(WheelInput in, WheelController wc, TabHider th, ChatFold fold)
	{
		in.cancel();
		wc.cancel();
		th.restore();
		fold.restore();
		sprites.clear();
	}

	@Subscribe
	public void onClientTick(ClientTick e)
	{
		if (running)
		{
			input.tick(System.currentTimeMillis());
			boolean viewChanged = controller.onClientTick();
			if (controller.panelShowing() && collectPanelIcons())
			{
				updatePanel(TabWheelPanel::refreshIcons);
			}
			else if (viewChanged)
			{
				updatePanel(TabWheelPanel::refreshPreview);
			}
		}
	}

	/** Copy the same icons the overlay uses, including changes to the live widgets. Client thread, while the panel shows. */
	private boolean collectPanelIcons()
	{
		boolean changed = false;
		for (Tab t : Tab.ALL)
		{
			BufferedImage b = icon(t);
			if (b != null && panelIcons.get(t) != b)
			{
				panelIcons.put(t, b);
				changed = true;
			}
		}
		return changed;
	}

	private void updatePanel(Consumer<TabWheelPanel> update)
	{
		WheelController session = controller;
		SwingUtilities.invokeLater(() -> {
			if (running && controller == session)
			{
				update.accept(panel);
			}
		});
	}

	/** Swing thread: show or hide the side-bar button per the setting. */
	private void updateNavButton()
	{
		boolean want = running && config.showPanelButton();
		if (want && !navShown)
		{
			clientToolbar.addNavigation(navButton);
		}
		else if (!want && navShown)
		{
			clientToolbar.removeNavigation(navButton);
		}
		navShown = want;
	}

	@Subscribe
	public void onBeforeRender(BeforeRender e)
	{
		if (running)
		{
			// out of the game there are no tabs to hide, and RuneMod's client throws from getTopLevelInterfaceId()
			// while it is still starting
			if (GameTabs.inGame(client.getGameState()))
			{
				hider.apply(config.hideTabButtons());
				controller.setHiddenByUs(hider.hidden());
			}
			chatFold.apply();
		}
	}

	@Subscribe
	public void onFocusChanged(FocusChanged e)
	{
		if (!e.isFocused())
		{
			input.cancel();
			controller.cancel();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		GameState s = e.getGameState();
		if (s == GameState.LOADING)
		{
			return; // map load (region change, teleport): still in game, keep the hold and the folded chat
		}
		if (!GameTabs.inGame(s))
		{
			if (running)
			{
				chatFold.restore();
			}
			input.cancel();
			controller.cancel();
			if (s == GameState.LOGIN_SCREEN || s == GameState.HOPPING)
			{
				hintShown = false;
			}
			return;
		}
		sideButtonHint();
	}

	/**
	 * Makes the settings tick boxes ("Tabs on the wheel") show what the order string says. Writes only boxes that
	 * differ, so the change events this causes come back as no-ops.
	 */
	private void syncTickBoxes(String order)
	{
		for (WheelOrder.Entry en : WheelOrder.parse(order))
		{
			String k = TabWheelConfig.showKey(en.tab);
			Boolean cur = configManager.getConfiguration(TabWheelConfig.GROUP, k, Boolean.class);
			if (cur == null || cur != en.on)
			{
				configManager.setConfiguration(TabWheelConfig.GROUP, k, en.on);
			}
		}
	}

	@Subscribe
	public void onProfileChanged(ProfileChanged e)
	{
		if (!running)
		{
			return;
		}
		profile = configManager.getProfile();
		controller.reload();
		syncTickBoxes(config.order());
		updatePanel(p -> {
			p.reload(config.order());
			p.refreshPreview();
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (TabWheelConfig.GROUP.equals(e.getGroup()))
		{
			if (TabWheelConfig.CHAT_FOLD.equals(e.getKey()))
			{
				ChatFold fold = chatFold;
				boolean enabled = config.chatFold();
				fold.setEnabled(enabled);
				if (!enabled)
				{
					clientThread.invoke(fold::restore);
				}
				return;
			}
			if (TabWheelConfig.CHAT_FOLDED.equals(e.getKey()))
			{
				chatFold.setFolded(config.chatFolded());
				return;
			}
			controller.reload();
			if ("order".equals(e.getKey()))
			{
				updatePanel(p -> p.reload(config.order()));
				if (profile == configManager.getProfile())
				{
					syncTickBoxes(config.order());
				}
			}
			else if (e.getKey().startsWith("show_") && profile == configManager.getProfile())
			{
				// During a profile switch the order takes precedence over the incoming tick box events.
				Tab t = Tab.byKey(e.getKey().substring("show_".length()));
				if (t != null && e.getNewValue() != null)
				{
					String order = config.order();
					String next = WheelOrder.withTab(order, t, Boolean.parseBoolean(e.getNewValue()));
					if (!next.equals(order))
					{
						configManager.setConfiguration(TabWheelConfig.GROUP, "order", next);
					}
				}
			}
			else if ("showPanelButton".equals(e.getKey()))
			{
				SwingUtilities.invokeLater(this::updateNavButton);
			}
			else if ("opacity".equals(e.getKey()) || "highlight".equals(e.getKey()))
			{
				updatePanel(TabWheelPanel::refreshPreview);
			}
			else if ("mouseButton".equals(e.getKey()))
			{
				input.cancel();
				controller.cancel();
				hintShown = false;
				clientThread.invoke(this::sideButtonHint);
			}
			else if ("shortcutKey".equals(e.getKey()))
			{
				input.cancel();
				controller.cancel();
			}
		}
		else if (RuneLiteConfig.GROUP_NAME.equals(e.getGroup()) && "blockExtraMouseButtons".equals(e.getKey()))
		{
			// switched on mid-hold, the side button's release never reaches us: drop the hold
			input.cancel();
			controller.cancel();
			hintShown = false;
			clientThread.invoke(this::sideButtonHint);
		}
	}

	/** Once per login: a side button is the shortcut but RuneLite blocks side buttons before plugins see them. */
	private void sideButtonHint()
	{
		if (hintShown || !running || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		MouseButton b = config.mouseButton();
		if ((b == MouseButton.BACK || b == MouseButton.FORWARD) && runeLiteConfig.blockExtraMouseButtons())
		{
			hintShown = true;
			chatMessageManager.queue(QueuedMessage.builder()
				.type(ChatMessageType.CONSOLE)
				.runeLiteFormattedMessage(SIDE_BUTTON_HINT)
				.build());
			log.debug("Tab Wheel: side-button hint shown");
			controller.reportHistory().record(ReportHistory.Event.SIDE_BUTTONS_BLOCKED);
		}
	}

	/** The current widget's icon, or the standard tab sprite when the widget is unavailable. Client thread. */
	private BufferedImage icon(Tab t)
	{
		Widget w = GameTabs.inGame(client.getGameState()) ? gameTabs.icon(t) : null; // no tab widgets out of the game
		int id = w == null ? -1 : w.getSpriteId();
		BufferedImage live = id > 0 ? sprite(id) : null;
		return live != null || id == t.defaultSprite() ? live : sprite(t.defaultSprite());
	}

	private BufferedImage sprite(int id)
	{
		BufferedImage b = sprites.get(id);
		if (b == null)
		{
			BufferedImage raw = spriteManager.getSprite(id, 0);
			if (raw == null)
			{
				return null; // not loaded yet: try again next frame
			}
			b = WheelPainter.trim(raw);
			sprites.put(id, b);
		}
		return b;
	}

	@Provides
	TabWheelConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TabWheelConfig.class);
	}
}
