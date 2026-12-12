package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.awt.Canvas;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import net.runelite.client.config.Keybind;
import org.junit.Before;
import org.junit.Test;

public class WheelInputTest
{
	/** Records what the input tells the controller. */
	static final class FakeController implements WheelInput.Controller
	{
		boolean enabled = true;
		MouseButton button = MouseButton.BACK;
		Keybind keybind = Keybind.NOT_SET;
		boolean block = true;
		boolean typing;
		final List<String> calls = new ArrayList<>();
		/** Set by a test: end() notes whether that input's lock was held when it was called. */
		Object input;
		Boolean endUnderInputLock;

		@Override
		public boolean enabled()
		{
			return enabled;
		}

		@Override
		public MouseButton mouseButton()
		{
			return button;
		}

		@Override
		public Keybind keybind()
		{
			return keybind;
		}

		@Override
		public boolean blockUnusedSideButtons()
		{
			return block;
		}

		@Override
		public boolean typingTarget()
		{
			return typing;
		}

		@Override
		public void begin(int x, int y)
		{
			calls.add("begin " + x + "," + y);
		}

		@Override
		public void moved(int x, int y)
		{
			calls.add("moved " + x + "," + y);
		}

		@Override
		public void end(int x, int y)
		{
			if (input != null)
			{
				endUnderInputLock = Thread.holdsLock(input);
			}
			calls.add("end " + x + "," + y);
		}

		@Override
		public void lost()
		{
			calls.add("lost");
		}
	}

	private final Canvas canvas = new Canvas();
	private FakeController c;
	private WheelInput in;

	@Before
	public void setUp()
	{
		c = new FakeController();
		in = new WheelInput(c, false); // Windows / macOS numbering unless a test picks X11
	}

	/** Headless AWT refuses real MouseEvents for buttons 4+, so events are mocks; consume() is verified. */
	private static MouseEvent mouse(int button, int x, int y, long when, int modsEx)
	{
		MouseEvent e = mock(MouseEvent.class);
		when(e.getButton()).thenReturn(button);
		when(e.getX()).thenReturn(x);
		when(e.getY()).thenReturn(y);
		when(e.getWhen()).thenReturn(when);
		when(e.getModifiersEx()).thenReturn(modsEx);
		return e;
	}

	private static MouseEvent mouse(int button, int x, int y)
	{
		return mouse(button, x, y, 0, 0);
	}

	/** Real AWT fills the extended key code natively; Keybind matches on it, so the test events report it too. */
	private KeyEvent key(int id, int code, char ch, int mods)
	{
		return key(id, code, ch, mods, 0);
	}

	private KeyEvent key(int id, int code, char ch, int mods, long when)
	{
		return new KeyEvent(canvas, id, when, mods, code, ch)
		{
			@Override
			public int getExtendedKeyCode()
			{
				return code;
			}
		};
	}

	@Test
	public void chosenButtonConsumedAndDrives()
	{
		MouseEvent p = mouse(4, 100, 110);
		in.mousePressed(p);
		verify(p).consume();
		MouseEvent r = mouse(4, 150, 110);
		in.mouseReleased(r);
		verify(r).consume();
		MouseEvent k = mouse(4, 150, 110);
		in.mouseClicked(k);
		verify(k).consume();
		assertEquals(List.of("begin 100,110", "end 150,110"), c.calls);
	}

	@Test
	public void linuxSideButtonNumbersWork()
	{
		// Linux (X11 / Xwayland): the back side button arrives as AWT button 6, forward as 7
		in = new WheelInput(c, true);
		MouseEvent p = mouse(6, 100, 110);
		in.mousePressed(p);
		verify(p).consume();
		MouseEvent r = mouse(6, 150, 110);
		in.mouseReleased(r);
		verify(r).consume();
		MouseEvent k = mouse(6, 150, 110);
		in.mouseClicked(k);
		verify(k).consume();
		assertEquals(List.of("begin 100,110", "end 150,110"), c.calls);
		MouseEvent f = mouse(7, 1, 1);
		in.mousePressed(f);
		verify(f).consume(); // the unused side button (forward) is blocked the same way
		assertEquals(2, c.calls.size());
	}

	/** One horizontal scroll notch on X11: press + release of AWT 4 (left) or 5 (right) at the same point. */
	private void scrollNotch(int button, boolean expectConsumed)
	{
		MouseEvent p = mouse(button, 100, 100, 1000, 0), r = mouse(button, 100, 100, 1003, 0), k = mouse(button, 100, 100, 1003, 0);
		in.mousePressed(p);
		in.mouseReleased(r);
		in.mouseClicked(k);
		if (expectConsumed)
		{
			verify(p).consume();
			verify(r).consume();
			verify(k).consume();
		}
		else
		{
			verify(p, never()).consume();
			verify(r, never()).consume();
			verify(k, never()).consume();
		}
	}

	@Test
	public void linuxHorizontalScrollIsNotTheSideButton()
	{
		in = new WheelInput(c, true);
		c.block = false; // side buttons need RuneLite's blocking off, so this is the real setup
		c.button = MouseButton.BACK;
		scrollNotch(4, true); // swallowed (the game would take it for a left click) but starts nothing
		assertTrue(c.calls.isEmpty());
		c.button = MouseButton.FORWARD;
		scrollNotch(5, true);
		assertTrue(c.calls.isEmpty());
		// the real side button still works
		in.mousePressed(mouse(7, 10, 10));
		in.mouseReleased(mouse(7, 10, 10));
		assertEquals(List.of("begin 10,10", "end 10,10"), c.calls);
	}

	@Test
	public void linuxOtherScrollDirectionUntouchedWithoutBlocking()
	{
		// unchanged from before: with blocking off, the other direction is not ours to swallow
		in = new WheelInput(c, true);
		c.block = false;
		c.button = MouseButton.BACK;
		scrollNotch(5, false);
		assertTrue(c.calls.isEmpty());
	}

	@Test
	public void windowsButtonsSixAndSevenStartNothing()
	{
		c.block = false;
		c.button = MouseButton.BACK;
		scrollNotch(6, true); // the X11 number of the chosen button: swallowed, no wheel
		assertTrue(c.calls.isEmpty());
		in.mousePressed(mouse(4, 1, 1));
		assertEquals(List.of("begin 1,1"), c.calls);
	}

	@Test
	public void buttonNumbersPerPlatform()
	{
		assertTrue(MouseButton.BACK.matches(4, false));
		assertFalse(MouseButton.BACK.matches(6, false));
		assertTrue(MouseButton.BACK.matches(6, true));
		assertFalse(MouseButton.BACK.matches(4, true));
		assertTrue(MouseButton.FORWARD.matches(5, false));
		assertFalse(MouseButton.FORWARD.matches(7, false));
		assertTrue(MouseButton.FORWARD.matches(7, true));
		assertFalse(MouseButton.FORWARD.matches(5, true));
		assertTrue(MouseButton.MIDDLE.matches(2, true));
		assertTrue(MouseButton.MIDDLE.matches(2, false));
		assertFalse(MouseButton.NONE.matches(0, true));
		assertTrue(MouseButton.BACK.anyPlatform(4) && MouseButton.BACK.anyPlatform(6) && !MouseButton.BACK.anyPlatform(5));
		assertTrue(MouseButton.side(4) && MouseButton.side(7) && !MouseButton.side(3) && !MouseButton.side(8));
	}

	@Test
	public void platformFromOsName()
	{
		assertTrue(MouseButton.x11("Linux"));
		assertTrue(MouseButton.x11("FreeBSD"));
		assertFalse(MouseButton.x11("Windows 11"));
		assertFalse(MouseButton.x11("Mac OS X"));
		assertFalse(MouseButton.x11(null));
	}

	@Test
	public void unusedSideButtonBlocked()
	{
		MouseEvent p = mouse(5, 1, 1), r = mouse(5, 1, 1), k = mouse(5, 1, 1);
		in.mousePressed(p);
		in.mouseReleased(r);
		in.mouseClicked(k);
		verify(p).consume();
		verify(r).consume();
		verify(k).consume();
		assertTrue(c.calls.isEmpty());

		c.block = false;
		MouseEvent p2 = mouse(5, 1, 1), r2 = mouse(5, 1, 1), k2 = mouse(5, 1, 1);
		in.mousePressed(p2);
		in.mouseReleased(r2);
		in.mouseClicked(k2);
		verify(p2, never()).consume();
		verify(r2, never()).consume();
		verify(k2, never()).consume();
	}

	@Test
	public void middleUntouchedWhenNotChosen()
	{
		MouseEvent p = mouse(2, 1, 1);
		in.mousePressed(p);
		verify(p, never()).consume();
		assertTrue(c.calls.isEmpty());
	}

	@Test
	public void middleDrivesWhenChosen()
	{
		c.button = MouseButton.MIDDLE;
		MouseEvent p = mouse(2, 5, 6);
		in.mousePressed(p);
		verify(p).consume();
		assertEquals(List.of("begin 5,6"), c.calls);
	}

	@Test
	public void movesForwardedNotConsumed()
	{
		MouseEvent m0 = mouse(0, 1, 1);
		in.mouseMoved(m0);
		assertTrue(c.calls.isEmpty());

		in.mousePressed(mouse(4, 100, 100, 1000, 0));
		// on X11 a side-button hold can arrive as plain moves; no drag seen yet = still held
		MouseEvent m = mouse(0, 120, 100, 2000, 0);
		in.mouseMoved(m);
		MouseEvent d = mouse(0, 130, 100, 2010, InputEvent.getMaskForButton(4));
		in.mouseDragged(d);
		verify(m, never()).consume();
		verify(d, never()).consume();
		assertEquals(List.of("begin 100,100", "moved 120,100", "moved 130,100"), c.calls);
	}

	@Test
	public void missedReleaseCancels()
	{
		int mask4 = InputEvent.getMaskForButton(4);
		in.mousePressed(mouse(4, 100, 100, 1000, 0));
		in.mouseDragged(mouse(0, 110, 100, 1100, mask4));
		// a bare move with the button up after a drag, 300+ ms in: the release went elsewhere
		in.mouseMoved(mouse(0, 200, 200, 1400, 0));
		in.mouseReleased(mouse(4, 200, 200, 1500, 0));
		in.mousePressed(mouse(4, 50, 50, 2000, 0));
		assertEquals(List.of("begin 100,100", "moved 110,100", "lost", "begin 50,50"), c.calls);
	}

	@Test
	public void bareMoveSoonAfterDragIsStillAMove()
	{
		int mask4 = InputEvent.getMaskForButton(4);
		in.mousePressed(mouse(4, 100, 100, 1000, 0));
		in.mouseDragged(mouse(0, 110, 100, 1100, mask4));
		in.mouseMoved(mouse(0, 120, 100, 1200, 0));
		assertEquals(List.of("begin 100,100", "moved 110,100", "moved 120,100"), c.calls);
	}

	@Test
	public void secondPressWithoutReleaseRestarts()
	{
		in.mousePressed(mouse(4, 100, 100));
		in.mousePressed(mouse(4, 50, 50));
		assertEquals(List.of("begin 100,100", "lost", "begin 50,50"), c.calls);
	}

	@Test
	public void letterKeyTypesWhenTyping()
	{
		c.keybind = new Keybind(KeyEvent.VK_A, 0);
		c.typing = true;
		KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_A, 'a', 0);
		in.keyPressed(p);
		assertFalse(p.isConsumed());
		assertTrue(c.calls.isEmpty());
	}

	@Test
	public void letterKeyWorksWhenNotTyping()
	{
		c.keybind = new Keybind(KeyEvent.VK_A, 0);
		in.mouseMoved(mouse(0, 300, 200));
		KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_A, 'a', 0);
		in.keyPressed(p);
		assertTrue(p.isConsumed());
		KeyEvent t = key(KeyEvent.KEY_TYPED, KeyEvent.VK_UNDEFINED, 'a', 0);
		in.keyTyped(t);
		assertTrue(t.isConsumed());
		in.mouseMoved(mouse(0, 300, 150));
		KeyEvent r = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_A, 'a', 0);
		in.keyReleased(r);
		assertTrue(r.isConsumed());
		in.tick(1000);
		assertEquals(List.of("begin 300,200", "moved 300,150", "end 300,150"), c.calls);
	}

	@Test
	public void fKeyAlwaysWorks()
	{
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		c.typing = true;
		KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0);
		in.keyPressed(p);
		assertTrue(p.isConsumed());
		assertEquals(List.of("begin 0,0"), c.calls);
	}

	@Test
	public void ctrlLetterWorksWhileTyping()
	{
		c.keybind = new Keybind(KeyEvent.VK_A, InputEvent.CTRL_DOWN_MASK);
		c.typing = true;
		KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_A, (char) 1, InputEvent.CTRL_DOWN_MASK);
		in.keyPressed(p);
		assertTrue(p.isConsumed());
		// Ctrl let go first: releasing A still ends the hold
		KeyEvent r = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_A, 'a', 0);
		in.keyReleased(r);
		in.tick(1000);
		assertEquals(List.of("begin 0,0", "end 0,0"), c.calls);
	}

	@Test
	public void repeatedKeyPressIgnored()
	{
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0));
		KeyEvent again = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0);
		in.keyPressed(again);
		assertTrue(again.isConsumed());
		in.keyReleased(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0));
		in.tick(1000);
		assertEquals(List.of("begin 0,0", "end 0,0"), c.calls);
	}

	@Test
	public void autoRepeatReleasePressPairsAreOneHold()
	{
		// X11 without detectable auto-repeat: release + press with the same timestamp, about every 33 ms
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1000));
		for (long t = 1500; t < 2000; t += 33)
		{
			KeyEvent r = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, t);
			in.keyReleased(r);
			assertTrue(r.isConsumed());
			KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, t);
			in.keyPressed(p);
			assertTrue(p.isConsumed());
			in.tick(t + 10);
		}
		in.keyReleased(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 2100));
		in.tick(2110);
		assertEquals(List.of("begin 0,0"), c.calls);
		in.tick(2200);
		assertEquals(List.of("begin 0,0", "end 0,0"), c.calls);
	}

	@Test
	public void keyReleaseEndsAtTheReleasePosition()
	{
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		in.mouseMoved(mouse(0, 100, 100));
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1000));
		in.mouseMoved(mouse(0, 150, 100));
		in.keyReleased(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1100));
		in.tick(1200);
		assertEquals(List.of("begin 100,100", "moved 150,100", "end 150,100"), c.calls);
	}

	@Test
	public void cancelDropsPendingKeyRelease()
	{
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1000));
		in.keyReleased(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1100));
		in.cancel();
		in.tick(1500);
		assertEquals(List.of("begin 0,0"), c.calls);
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1600));
		assertEquals(List.of("begin 0,0", "begin 0,0"), c.calls);
	}

	@Test
	public void modifierOnlyKeybindNeverConsumed()
	{
		c.keybind = Keybind.CTRL;
		KeyEvent p = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_CONTROL, KeyEvent.CHAR_UNDEFINED, InputEvent.CTRL_DOWN_MASK);
		in.keyPressed(p);
		assertFalse(p.isConsumed());
		KeyEvent r = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_CONTROL, KeyEvent.CHAR_UNDEFINED, 0);
		in.keyReleased(r);
		assertFalse(r.isConsumed());
		in.tick(1000);
		assertEquals(List.of("begin 0,0", "end 0,0"), c.calls);
	}

	@Test
	public void cancelForgetsHoldButStillSwallowsRelease()
	{
		in.mousePressed(mouse(4, 100, 100));
		in.cancel();
		MouseEvent r = mouse(4, 150, 100);
		in.mouseReleased(r);
		verify(r).consume();
		MouseEvent m = mouse(0, 160, 100);
		in.mouseMoved(m);
		in.mousePressed(mouse(4, 10, 10));
		assertEquals(List.of("begin 100,100", "begin 10,10"), c.calls);
	}

	@Test
	public void disabledStartsNothingButStillSwallowsButtons()
	{
		c.enabled = false;
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		MouseEvent p = mouse(4, 1, 1), q = mouse(5, 1, 1), r = mouse(4, 1, 1);
		in.mousePressed(p);
		in.mousePressed(q);
		in.mouseReleased(r);
		KeyEvent k = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0);
		in.keyPressed(k);
		// a side button must never reach the game as a click, even during a map load
		verify(p).consume();
		verify(q).consume();
		verify(r).consume();
		assertFalse(k.isConsumed());
		assertTrue(c.calls.isEmpty());
	}

	@Test
	public void noneButtonMeansNoMouseGesture()
	{
		c.button = MouseButton.NONE;
		MouseEvent p = mouse(1, 1, 1);
		in.mousePressed(p);
		verify(p, never()).consume();
		assertTrue(c.calls.isEmpty());
	}

	@Test
	public void keyReleaseEndsTheHoldOutsideTheInputLock()
	{
		c.input = in;
		c.keybind = new Keybind(KeyEvent.VK_F5, 0);
		in.keyPressed(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1000));
		in.keyReleased(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED, 0, 1100));
		in.tick(1200);
		assertEquals(Boolean.FALSE, c.endUnderInputLock);
		assertEquals(List.of("begin 0,0", "end 0,0"), c.calls);
	}

	@Test
	public void mouseButtonNames()
	{
		assertEquals("Back (side)", MouseButton.BACK.toString());
		assertEquals(5, MouseButton.FORWARD.code());
		assertEquals(0, MouseButton.NONE.code());
	}
}
