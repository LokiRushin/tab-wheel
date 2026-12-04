package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GestureTest
{
	private final Gesture g = new Gesture();

	@Test
	public void flickBeforeShowPicks()
	{
		assertTrue(g.press(0, 100, 100, 4));
		assertFalse(g.visible(40));
		Gesture.Outcome o = g.release(40, 100, 40);
		assertEquals(Gesture.Kind.PICK, o.kind);
		assertEquals(0, o.index);
		assertFalse(g.active());
	}

	@Test
	public void tapJumpsBack()
	{
		g.press(0, 100, 100, 4);
		assertEquals(Gesture.Kind.JUMP_BACK, g.release(200, 103, 102).kind);
	}

	@Test
	public void longHoldInCentreDoesNothing()
	{
		g.press(0, 100, 100, 4);
		assertEquals(Gesture.Kind.NONE, g.release(600, 101, 100).kind);
	}

	@Test
	public void visibleAfterDelay()
	{
		g.press(0, 100, 100, 4);
		assertFalse(g.visible(99));
		assertTrue(g.visible(100));
	}

	@Test
	public void repeatedPressWhileActiveIsIgnored()
	{
		g.press(0, 100, 100, 4);
		assertFalse(g.press(50, 300, 300, 4));
		assertEquals(100, g.pressX());
		assertEquals(100, g.pressY());
		assertFalse(g.visible(99));
	}

	@Test
	public void cancelThenPressWorks()
	{
		g.press(0, 100, 100, 4);
		g.cancel();
		assertFalse(g.active());
		assertFalse(g.visible(500));
		assertEquals(Gesture.Kind.NONE, g.release(10, 100, 40).kind);
		assertTrue(g.press(1000, 50, 50, 4));
		assertEquals(Gesture.Kind.PICK, g.release(1040, 100, 50).kind);
	}

	@Test
	public void hoverFollowsMove()
	{
		g.press(0, 100, 100, 4);
		assertEquals(-1, g.hover());
		g.move(150, 100);
		assertEquals(1, g.hover());
	}

	@Test
	public void releaseWithoutPressIsNone()
	{
		assertEquals(Gesture.Kind.NONE, g.release(0, 0, 0).kind);
	}
}
