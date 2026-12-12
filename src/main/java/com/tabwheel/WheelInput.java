package com.tabwheel;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import net.runelite.client.config.Keybind;
import net.runelite.client.input.KeyListener;
import net.runelite.client.input.MouseAdapter;

/**
 * Turns the shortcut (a mouse button or a key) into begin / moved / end calls. Registered with RuneLite's
 * MouseManager and KeyManager; runs on the AWT thread. Coordinates are the events' own, which are game (canvas)
 * pixels: Stretched Mode translates events in a listener that sits before every plugin's.
 *
 * The chosen mouse button's press, release and click are always consumed, even while no hold can start (map load) (unconsumed, the game would take a side
 * button for a left click). With "block unused side buttons" the other side button is swallowed too.
 * A key is consumed only when it starts the wheel, so a letter shortcut still types while chat is taking typing.
 */
public final class WheelInput extends MouseAdapter implements KeyListener
{
	/** What the input drives; implemented by the controller. */
	public interface Controller
	{
		boolean enabled();

		MouseButton mouseButton();

		Keybind keybind();

		boolean blockUnusedSideButtons();

		/** A character key would type into chat or a search box right now. */
		boolean typingTarget();

		void begin(int x, int y);

		void moved(int x, int y);

		void end(int x, int y);

		/** The release was never seen (it went to another window): close, do nothing. */
		void lost();
	}

	/** A bare move this long after the press, after a drag was seen, means the release was lost. */
	static final long LOST_AFTER_MS = 300;
	/** A key release this old with no press after it is a real release (auto-repeat pairs come back to back). */
	static final long REPEAT_GAP_MS = 30;
	/** Client ticks (20 ms) after which a pending key release counts as real whatever the event clock says. */
	static final int MAX_PENDING_TICKS = 3;
	static final int SIDE_BUTTON_HISTORY_SIZE = 8;

	private final Controller c;
	private final boolean x11;
	private final int[] sideButtonHistory = new int[SIDE_BUTTON_HISTORY_SIZE];
	private int nextSideButton;
	private int sideButtonCount;

	private boolean mouseHeld;
	private int heldButton;
	private boolean dragged;
	private long pressWhen;
	private boolean keyHeld;
	private Keybind heldKey;
	private boolean swallowTyped;
	private boolean pendingRelease;
	private long pendingWhen;
	private int pendingTicks;
	private int pendingX;
	private int pendingY;
	private int lastX;
	private int lastY;

	public WheelInput(Controller c)
	{
		this(c, MouseButton.X11);
	}

	/** {@code x11}: the platform's side-button numbering (see {@link MouseButton#X11}); tests pick one. */
	WheelInput(Controller c, boolean x11)
	{
		this.c = c;
		this.x11 = x11;
	}

	/** Forget any hold in progress (focus lost, logout, plugin off). A chosen button's later release is still swallowed. */
	public synchronized void cancel()
	{
		mouseHeld = false;
		keyHeld = false;
		heldKey = null;
		swallowTyped = false;
		pendingRelease = false;
	}

	/**
	 * Client tick: settles a key release that no auto-repeat press followed. Some systems (X11 without detectable
	 * auto-repeat) send release + press pairs while a key is held, so a key release only ends the hold once no
	 * press of the same key came right after it.
	 *
	 * The controller is called after this input's lock is released: on the client thread {@code end} runs the tab's
	 * game script inline, and mouse moves on the AWT thread must not wait for that.
	 */
	public void tick(long nowMs)
	{
		int x;
		int y;
		synchronized (this)
		{
			if (!pendingRelease)
			{
				return;
			}
			pendingTicks++;
			if (nowMs - pendingWhen < REPEAT_GAP_MS && pendingTicks < MAX_PENDING_TICKS)
			{
				return;
			}
			pendingRelease = false;
			keyHeld = false;
			heldKey = null;
			swallowTyped = false;
			x = pendingX;
			y = pendingY;
		}
		c.end(x, y);
	}

	// ------------------------------------------------------------------ mouse

	private boolean chosen(int button)
	{
		MouseButton b = c.mouseButton();
		return b != null && b.matches(button, x11);
	}

	/**
	 * Swallowed without starting anything: the chosen button's number on the other platform (on X11 that is
	 * horizontal scroll), or with "block unused side buttons" any other side button.
	 */
	private boolean blocked(int button)
	{
		MouseButton b = c.mouseButton();
		return (b != null && b.anyPlatform(button)) || (MouseButton.side(button) && c.blockUnusedSideButtons());
	}

	/** Extra buttons that reached this listener, before Tab Wheel maps or consumes them. */
	synchronized int[] seenSideButtons()
	{
		int[] recent = new int[sideButtonCount];
		int first = (nextSideButton + SIDE_BUTTON_HISTORY_SIZE - sideButtonCount) % SIDE_BUTTON_HISTORY_SIZE;
		for (int i = 0; i < recent.length; i++)
		{
			recent[i] = sideButtonHistory[(first + i) % SIDE_BUTTON_HISTORY_SIZE];
		}
		return recent;
	}

	@Override
	public synchronized MouseEvent mousePressed(MouseEvent e)
	{
		int b = e.getButton();
		if (b > MouseEvent.BUTTON3)
		{
			sideButtonHistory[nextSideButton] = b;
			nextSideButton = (nextSideButton + 1) % SIDE_BUTTON_HISTORY_SIZE;
			sideButtonCount = Math.min(sideButtonCount + 1, SIDE_BUTTON_HISTORY_SIZE);
		}
		if (chosen(b))
		{
			e.consume();
			if (keyHeld || !c.enabled())
			{
				return e;
			}
			if (mouseHeld)
			{
				// a button cannot go down twice: its release went elsewhere
				c.lost();
			}
			mouseHeld = true;
			heldButton = b;
			dragged = false;
			pressWhen = e.getWhen();
			lastX = e.getX();
			lastY = e.getY();
			c.begin(e.getX(), e.getY());
		}
		else if (blocked(b))
		{
			e.consume();
		}
		return e;
	}

	@Override
	public synchronized MouseEvent mouseReleased(MouseEvent e)
	{
		int b = e.getButton();
		if (chosen(b))
		{
			e.consume();
			if (mouseHeld)
			{
				mouseHeld = false;
				lastX = e.getX();
				lastY = e.getY();
				c.end(e.getX(), e.getY());
			}
		}
		else if (blocked(b))
		{
			e.consume();
		}
		return e;
	}

	@Override
	public synchronized MouseEvent mouseClicked(MouseEvent e)
	{
		int b = e.getButton();
		if (chosen(b) || blocked(b))
		{
			e.consume();
		}
		return e;
	}

	@Override
	public synchronized MouseEvent mouseDragged(MouseEvent e)
	{
		lastX = e.getX();
		lastY = e.getY();
		if (mouseHeld)
		{
			dragged = true;
		}
		if (mouseHeld || keyHeld)
		{
			c.moved(e.getX(), e.getY());
		}
		return e;
	}

	@Override
	public synchronized MouseEvent mouseMoved(MouseEvent e)
	{
		lastX = e.getX();
		lastY = e.getY();
		if (mouseHeld)
		{
			// AWT sends "moved" (not "dragged") only with no button down. Some X11 setups report a side-button hold
			// as plain moves, so only call the release lost once a drag was seen and the hold is not brand new.
			boolean down = (e.getModifiersEx() & InputEvent.getMaskForButton(heldButton)) != 0;
			if (!down && dragged && e.getWhen() - pressWhen > LOST_AFTER_MS)
			{
				mouseHeld = false;
				c.lost();
				return e;
			}
			c.moved(e.getX(), e.getY());
		}
		else if (keyHeld)
		{
			c.moved(e.getX(), e.getY());
		}
		return e;
	}

	// ------------------------------------------------------------------ keys

	/** Would this key press type a character (no Ctrl/Alt/Meta, and the key has a character)? */
	private static boolean typesCharacter(KeyEvent e)
	{
		int mods = InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK | InputEvent.META_DOWN_MASK;
		return (e.getModifiersEx() & mods) == 0 && e.getKeyChar() != KeyEvent.CHAR_UNDEFINED;
	}

	private static boolean isModifierKey(int keyCode)
	{
		return Keybind.getModifierForKeyCode(keyCode) != null;
	}

	@Override
	public synchronized void keyTyped(KeyEvent e)
	{
		if (swallowTyped)
		{
			e.consume();
		}
	}

	@Override
	public synchronized void keyPressed(KeyEvent e)
	{
		if (!c.enabled())
		{
			return;
		}
		Keybind kb = c.keybind();
		if (keyHeld)
		{
			// auto-repeat of the held key (alone, or after a release): one hold is one gesture
			if (releases(heldKey, e))
			{
				pendingRelease = false;
				if (!isModifierKey(e.getExtendedKeyCode()))
				{
					e.consume();
				}
			}
			return;
		}
		if (kb == null || Keybind.NOT_SET.equals(kb) || !kb.matches(e))
		{
			return;
		}
		if (mouseHeld || (typesCharacter(e) && c.typingTarget()))
		{
			return;
		}
		keyHeld = true;
		heldKey = kb;
		if (!isModifierKey(e.getExtendedKeyCode()))
		{
			e.consume();
			swallowTyped = true;
		}
		c.begin(lastX, lastY);
	}

	/** Keybind keeps extended key codes, so these compare extended codes too. Does this key event belong to the held keybind's main key (or, for a modifier-only bind, its modifier)? */
	private static boolean releases(Keybind kb, KeyEvent e)
	{
		if (kb == null)
		{
			return false;
		}
		if (kb.getKeyCode() != KeyEvent.VK_UNDEFINED)
		{
			return e.getExtendedKeyCode() == kb.getKeyCode();
		}
		Integer mod = Keybind.getModifierForKeyCode(e.getExtendedKeyCode());
		return mod != null && (kb.getModifiers() & mod) != 0;
	}

	@Override
	public synchronized void keyReleased(KeyEvent e)
	{
		if (!keyHeld || !releases(heldKey, e))
		{
			return;
		}
		if (!isModifierKey(e.getExtendedKeyCode()))
		{
			e.consume();
		}
		if (!pendingRelease)
		{
			// settled by tick() unless an auto-repeat press follows
			pendingRelease = true;
			pendingWhen = e.getWhen();
			pendingTicks = 0;
			pendingX = lastX;
			pendingY = lastY;
		}
	}
}
