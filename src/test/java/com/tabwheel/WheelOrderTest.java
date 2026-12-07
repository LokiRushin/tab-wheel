package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class WheelOrderTest
{
	private final List<WheelOrder.Entry> order = WheelOrder.parse("combat,skills,-quests,inventory").subList(0, 4);

	@Test
	public void moveUp()
	{
		assertEquals("combat,-quests,skills,inventory", WheelOrder.format(WheelOrder.move(order, 2, 1)));
		assertEquals("combat,skills,-quests,inventory", WheelOrder.format(order));
	}

	@Test
	public void moveDown()
	{
		assertEquals("combat,-quests,skills,inventory", WheelOrder.format(WheelOrder.move(order, 1, 2)));
	}

	@Test
	public void moveToFirst()
	{
		assertEquals("inventory,combat,skills,-quests", WheelOrder.format(WheelOrder.move(order, 3, 0)));
	}

	@Test
	public void moveToLast()
	{
		assertEquals("skills,-quests,inventory,combat", WheelOrder.format(WheelOrder.move(order, 0, 3)));
	}

	@Test
	public void moveInPlaceReturnsOriginal()
	{
		assertSame(order, WheelOrder.move(order, 2, 2));
	}

	@Test
	public void moveOutOfRangeReturnsOriginal()
	{
		assertSame(order, WheelOrder.move(order, -1, 1));
		assertSame(order, WheelOrder.move(order, 1, -1));
		assertSame(order, WheelOrder.move(order, 4, 1));
		assertSame(order, WheelOrder.move(order, 1, 4));
	}

	@Test
	public void defaultHasAll14InGameOrder()
	{
		for (String s : new String[]{null, ""})
		{
			List<WheelOrder.Entry> e = WheelOrder.parse(s);
			assertEquals(14, e.size());
			for (int i = 0; i < 14; i++)
			{
				assertEquals(Tab.values()[i], e.get(i).tab);
				assertTrue(e.get(i).on);
			}
		}
		assertEquals(WheelOrder.DEFAULT, WheelOrder.format(WheelOrder.parse(null)));
	}

	@Test
	public void roundTrip()
	{
		String s = "combat,skills,quests,clan,account,friends,logout,settings,emotes,music,-inventory,-equipment,-prayer,-magic";
		assertEquals(s, WheelOrder.format(WheelOrder.parse(s)));
		assertEquals(Arrays.asList(Tab.COMBAT, Tab.SKILLS, Tab.QUESTS, Tab.CLAN, Tab.ACCOUNT, Tab.FRIENDS,
			Tab.LOGOUT, Tab.SETTINGS, Tab.EMOTES, Tab.MUSIC), WheelOrder.enabled(WheelOrder.parse(s)));
	}

	@Test
	public void withTabKeepsPlace()
	{
		String s = "combat,skills,-inventory,-prayer";
		String on = WheelOrder.withTab(s, Tab.PRAYER, true);
		assertEquals(Tab.PRAYER, WheelOrder.parse(on).get(3).tab);
		assertTrue(WheelOrder.parse(on).get(3).on);
		String off = WheelOrder.withTab(on, Tab.SKILLS, false);
		assertEquals(Arrays.asList(Tab.COMBAT, Tab.PRAYER), WheelOrder.enabled(WheelOrder.parse(off)).subList(0, 2));
		assertTrue(s == WheelOrder.withTab(s, Tab.COMBAT, true));   // already on: same string, no write
		// a tab the string did not list (added at the end, off) can be switched on
		assertTrue(WheelOrder.enabled(WheelOrder.parse(WheelOrder.withTab(s, Tab.MUSIC, true))).contains(Tab.MUSIC));
	}

	@Test
	public void garbageDropped()
	{
		List<WheelOrder.Entry> e = WheelOrder.parse("music,bogus,music,-combat");
		assertEquals(14, e.size());
		assertEquals(Tab.MUSIC, e.get(0).tab);
		assertTrue(e.get(0).on);
		assertEquals(Tab.COMBAT, e.get(1).tab);
		assertFalse(e.get(1).on);
		int j = 2;
		for (Tab t : Tab.values())
		{
			if (t == Tab.MUSIC || t == Tab.COMBAT)
			{
				continue;
			}
			assertEquals(t, e.get(j).tab);
			assertFalse(e.get(j).on);
			j++;
		}
	}

	@Test
	public void allGarbageFallsBackToDefault()
	{
		assertEquals(WheelOrder.parse(null), WheelOrder.parse("x,y"));
	}

	@Test
	public void tokensTrimmedAndCaseInsensitive()
	{
		List<WheelOrder.Entry> e = WheelOrder.parse(" Skills , -COMBAT ");
		assertEquals(Tab.SKILLS, e.get(0).tab);
		assertTrue(e.get(0).on);
		assertEquals(Tab.COMBAT, e.get(1).tab);
		assertFalse(e.get(1).on);
	}

	@Test
	public void tabLookups()
	{
		assertEquals(Tab.INVENTORY, Tab.byPanel(3));
		assertEquals(null, Tab.byPanel(-1));
		assertEquals(null, Tab.byPanel(14));
		assertEquals(Tab.MUSIC, Tab.byKey("music"));
		assertEquals(null, Tab.byKey("nope"));
		assertEquals("Equipment", Tab.EQUIPMENT.label());
		assertEquals("clan", Tab.CLAN.key());
		assertEquals(13, Tab.MUSIC.panel());
	}
}
