package com.tabwheel;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class TabHistoryTest
{
	@Test
	public void freshHistoryHasNoTarget()
	{
		assertEquals(-1, new TabHistory().jumpTarget());
	}

	@Test
	public void openTabJumpsToPreviousThenClosedReopensLast()
	{
		TabHistory h = new TabHistory();
		h.onPanel(3);
		h.onPanel(0);
		assertEquals(3, h.jumpTarget());
		h.onPanel(-1);
		assertEquals(0, h.jumpTarget());
	}

	@Test
	public void sameTabTwiceHasNoPrevious()
	{
		TabHistory h = new TabHistory();
		h.onPanel(3);
		h.onPanel(3);
		assertEquals(-1, h.jumpTarget());
	}

	@Test
	public void closeAndReopenSameTabHasNoPrevious()
	{
		TabHistory h = new TabHistory();
		h.onPanel(3);
		h.onPanel(-1);
		h.onPanel(3);
		assertEquals(-1, h.jumpTarget());
	}
}
