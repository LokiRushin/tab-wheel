package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class WheelOrderTest
{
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
