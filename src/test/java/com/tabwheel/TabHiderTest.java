package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;

public class TabHiderTest
{
	private static final int[] STONES_164 = {
		InterfaceID.ToplevelPreEoc.STONE0, InterfaceID.ToplevelPreEoc.STONE1, InterfaceID.ToplevelPreEoc.STONE2,
		InterfaceID.ToplevelPreEoc.STONE3, InterfaceID.ToplevelPreEoc.STONE4, InterfaceID.ToplevelPreEoc.STONE5,
		InterfaceID.ToplevelPreEoc.STONE6, InterfaceID.ToplevelPreEoc.STONE7, InterfaceID.ToplevelPreEoc.STONE8,
		InterfaceID.ToplevelPreEoc.STONE9, InterfaceID.ToplevelPreEoc.STONE10, InterfaceID.ToplevelPreEoc.STONE11,
		InterfaceID.ToplevelPreEoc.STONE12, InterfaceID.ToplevelPreEoc.STONE13};
	private static final int[] ICONS_164 = {
		InterfaceID.ToplevelPreEoc.ICON0, InterfaceID.ToplevelPreEoc.ICON1, InterfaceID.ToplevelPreEoc.ICON2,
		InterfaceID.ToplevelPreEoc.ICON3, InterfaceID.ToplevelPreEoc.ICON4, InterfaceID.ToplevelPreEoc.ICON5,
		InterfaceID.ToplevelPreEoc.ICON6, InterfaceID.ToplevelPreEoc.ICON7, InterfaceID.ToplevelPreEoc.ICON8,
		InterfaceID.ToplevelPreEoc.ICON9, InterfaceID.ToplevelPreEoc.ICON10, InterfaceID.ToplevelPreEoc.ICON11,
		InterfaceID.ToplevelPreEoc.ICON12, InterfaceID.ToplevelPreEoc.ICON13};
	private static final int[] STONES_161 = {
		InterfaceID.ToplevelOsrsStretch.STONE0, InterfaceID.ToplevelOsrsStretch.STONE1, InterfaceID.ToplevelOsrsStretch.STONE2,
		InterfaceID.ToplevelOsrsStretch.STONE3, InterfaceID.ToplevelOsrsStretch.STONE4, InterfaceID.ToplevelOsrsStretch.STONE5,
		InterfaceID.ToplevelOsrsStretch.STONE6, InterfaceID.ToplevelOsrsStretch.STONE7, InterfaceID.ToplevelOsrsStretch.STONE8,
		InterfaceID.ToplevelOsrsStretch.STONE9, InterfaceID.ToplevelOsrsStretch.STONE10, InterfaceID.ToplevelOsrsStretch.STONE11,
		InterfaceID.ToplevelOsrsStretch.STONE12, InterfaceID.ToplevelOsrsStretch.STONE13};
	private static final int[] ICONS_161 = {
		InterfaceID.ToplevelOsrsStretch.ICON0, InterfaceID.ToplevelOsrsStretch.ICON1, InterfaceID.ToplevelOsrsStretch.ICON2,
		InterfaceID.ToplevelOsrsStretch.ICON3, InterfaceID.ToplevelOsrsStretch.ICON4, InterfaceID.ToplevelOsrsStretch.ICON5,
		InterfaceID.ToplevelOsrsStretch.ICON6, InterfaceID.ToplevelOsrsStretch.ICON7, InterfaceID.ToplevelOsrsStretch.ICON8,
		InterfaceID.ToplevelOsrsStretch.ICON9, InterfaceID.ToplevelOsrsStretch.ICON10, InterfaceID.ToplevelOsrsStretch.ICON11,
		InterfaceID.ToplevelOsrsStretch.ICON12, InterfaceID.ToplevelOsrsStretch.ICON13};
	private static final int[] STONES_548 = {
		InterfaceID.Toplevel.STONE0, InterfaceID.Toplevel.STONE1, InterfaceID.Toplevel.STONE2,
		InterfaceID.Toplevel.STONE3, InterfaceID.Toplevel.STONE4, InterfaceID.Toplevel.STONE5,
		InterfaceID.Toplevel.STONE6, InterfaceID.Toplevel.STONE7, InterfaceID.Toplevel.STONE8,
		InterfaceID.Toplevel.STONE9, InterfaceID.Toplevel.STONE10, InterfaceID.Toplevel.STONE11,
		InterfaceID.Toplevel.STONE12, InterfaceID.Toplevel.STONE13};
	private static final int[] ICONS_548 = {
		InterfaceID.Toplevel.ICON0, InterfaceID.Toplevel.ICON1, InterfaceID.Toplevel.ICON2,
		InterfaceID.Toplevel.ICON3, InterfaceID.Toplevel.ICON4, InterfaceID.Toplevel.ICON5,
		InterfaceID.Toplevel.ICON6, InterfaceID.Toplevel.ICON7, InterfaceID.Toplevel.ICON8,
		InterfaceID.Toplevel.ICON9, InterfaceID.Toplevel.ICON10, InterfaceID.Toplevel.ICON11,
		InterfaceID.Toplevel.ICON12, InterfaceID.Toplevel.ICON13};

	private Client client;
	private final Map<Integer, Widget> widgets = new HashMap<>();
	private final Map<Widget, boolean[]> hiddenState = new HashMap<>();
	private TabHider hider;

	/** A widget mock whose isSelfHidden/isHidden follow setHidden. */
	private Widget widget(int id)
	{
		Widget w = mock(Widget.class);
		boolean[] h = new boolean[1];
		hiddenState.put(w, h);
		when(w.isSelfHidden()).thenAnswer(i -> h[0]);
		when(w.isHidden()).thenAnswer(i -> h[0]);
		when(w.setHidden(anyBoolean())).thenAnswer(i -> {
			h[0] = i.getArgument(0);
			return w;
		});
		widgets.put(id, w);
		when(client.getWidget(id)).thenReturn(w);
		return w;
	}

	private void layout(int[] stones, int[] icons)
	{
		for (int i = 0; i < 14; i++)
		{
			widget(stones[i]);
			widget(icons[i]);
		}
	}

	private boolean hidden(int id)
	{
		return hiddenState.get(widgets.get(id))[0];
	}

	@Before
	public void setUp()
	{
		client = mock(Client.class);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		layout(STONES_164, ICONS_164);
		layout(STONES_161, ICONS_161);
		layout(STONES_548, ICONS_548);
		hider = new TabHider(new GameTabs(client));
	}

	@Test
	public void hidesVisibleStonesAndIcons()
	{
		hider.apply(true);
		for (int i = 0; i < 14; i++)
		{
			assertTrue(hidden(STONES_164[i]));
			assertTrue(hidden(ICONS_164[i]));
			assertFalse(hidden(STONES_161[i]));
		}
		assertEquals(EnumSet.allOf(Tab.class), hider.hidden());
	}

	@Test
	public void fixedHidesIconsOnly()
	{
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
		hider.apply(true);
		for (int i = 0; i < 14; i++)
		{
			assertTrue(hidden(ICONS_548[i]));
			assertFalse(hidden(STONES_548[i]));
			verify(widgets.get(STONES_548[i]), never()).setHidden(anyBoolean());
		}
	}

	@Test
	public void skipsGameHidden()
	{
		Widget s = widgets.get(STONES_164[3]);
		hiddenState.get(s)[0] = true;
		hider.apply(true);
		assertFalse(hider.hidden().contains(Tab.INVENTORY) && !hidden(ICONS_164[3]));
		verify(s, never()).setHidden(anyBoolean());
		hider.restore();
		assertTrue(hidden(STONES_164[3]));
		assertFalse(hidden(ICONS_164[3]));
	}

	@Test
	public void gameHiddenStoneIsNotReportedAsOurs()
	{
		hiddenState.get(widgets.get(STONES_164[3]))[0] = true;
		hider.apply(true);
		assertFalse(hider.hidden().contains(Tab.INVENTORY));
	}

	@Test
	public void restoreUnhidesOnlyOurs()
	{
		hiddenState.get(widgets.get(STONES_164[5]))[0] = true;
		hider.apply(true);
		hider.restore();
		for (int i = 0; i < 14; i++)
		{
			assertEquals(i == 5, hidden(STONES_164[i]));
			assertFalse(hidden(ICONS_164[i]));
		}
		assertTrue(hider.hidden().isEmpty());
	}

	@Test
	public void rebuiltWidgetIsHiddenAgainAndOldOneLeftAlone()
	{
		hider.apply(true);
		Widget old = widgets.get(STONES_164[0]);
		Widget fresh = widget(STONES_164[0]); // the game rebuilt it, shown
		hider.apply(true);
		assertTrue(hidden(STONES_164[0]));
		hider.restore();
		assertFalse(hiddenState.get(fresh)[0]);
		assertTrue(hiddenState.get(old)[0]); // not the game's widget any more: untouched
	}

	@Test
	public void layoutChangeForgetsHiddenSet()
	{
		hider.apply(true);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		// the 164 widgets are gone after the switch; only 161 ones matter now
		hiddenState.get(widgets.get(STONES_161[2]))[0] = true; // game hides one on the new layout
		hider.apply(true);
		assertEquals(EnumSet.complementOf(EnumSet.of(Tab.QUESTS)), hider.hidden());
		hider.restore();
		for (int i = 0; i < 14; i++)
		{
			assertEquals(i == 2, hidden(STONES_161[i]));
			assertFalse(hidden(ICONS_161[i]));
		}
	}

	@Test
	public void layoutChangeShowsTheOldLayoutsButtonsAgain()
	{
		hider.apply(true);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		hider.apply(true);
		// if the game reuses the old widgets when switching back, they must not stay hidden (and greyed) for good
		for (int i = 0; i < 14; i++)
		{
			assertFalse(hidden(STONES_164[i]));
			assertFalse(hidden(ICONS_164[i]));
		}
	}

	@Test
	public void rebuiltStoneTheGameHidIsNoLongerOurs()
	{
		hider.apply(true);
		Widget fresh = widget(STONES_164[0]); // rebuilt (relog/hop, same top-level), and the game hides it
		hiddenState.get(fresh)[0] = true;
		hider.apply(true);
		assertFalse(hider.hidden().contains(Tab.COMBAT));
		assertFalse(new GameTabs(client).usable(Tab.COMBAT, hider.hidden()));
	}

	@Test
	public void hiddenSetIsReusedUntilItChanges()
	{
		hider.apply(true);
		java.util.Set<Tab> first = hider.hidden();
		assertEquals(EnumSet.allOf(Tab.class), first);
		hider.apply(true);
		hider.apply(true);
		assertTrue("nothing changed: the same set", first == hider.hidden());

		// the game rebuilds one stone and hides it itself: no longer ours
		Widget fresh = widget(STONES_164[0]);
		hiddenState.get(fresh)[0] = true;
		hider.apply(true);
		java.util.Set<Tab> second = hider.hidden();
		assertFalse(second.contains(Tab.COMBAT));
		assertEquals(13, second.size());

		// shown again by the game: hidden by us again
		hiddenState.get(fresh)[0] = false;
		hider.apply(true);
		assertTrue(hider.hidden().contains(Tab.COMBAT));

		// layout switch with one stone the game hides on the new layout
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		hiddenState.get(widgets.get(STONES_161[2]))[0] = true;
		hider.apply(true);
		assertEquals(EnumSet.complementOf(EnumSet.of(Tab.QUESTS)), hider.hidden());

		hider.restore();
		assertTrue(hider.hidden().isEmpty());
		hider.apply(true);
		assertEquals(13, hider.hidden().size());
		hider.apply(false);
		assertTrue(hider.hidden().isEmpty());
	}

	@Test(expected = UnsupportedOperationException.class)
	public void hiddenSetIsReadOnly()
	{
		hider.apply(true);
		hider.hidden().clear();
	}

	@Test
	public void wantFalseRestores()
	{
		hider.apply(true);
		hider.apply(false);
		for (int i = 0; i < 14; i++)
		{
			assertFalse(hidden(STONES_164[i]));
			assertFalse(hidden(ICONS_164[i]));
		}
		assertTrue(hider.hidden().isEmpty());
	}

	@Test
	public void otherTopLevelLeftAlone()
	{
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSM);
		hider.apply(true);
		assertTrue(hider.hidden().isEmpty());
	}

	/** A stone-row picture (a plain graphic showing a tab-row sprite) at component {@code i} of top-level {@code top}. */
	private Widget row(int top, int i, int sprite)
	{
		Widget w = widget(top << 16 | i);
		when(w.getType()).thenReturn(net.runelite.api.widgets.WidgetType.GRAPHIC);
		when(w.getSpriteId()).thenReturn(sprite);
		when(w.getStaticChildren()).thenReturn(new Widget[0]);
		return w;
	}

	@Test
	public void hidesStoneRowsInResizable()
	{
		// as seen live in the modern layout: both rows tile the single stone sprite
		Widget top = row(InterfaceID.TOPLEVEL_PRE_EOC, 36, GameTabs.ROW_STONE);
		Widget bottom = row(InterfaceID.TOPLEVEL_PRE_EOC, 50, GameTabs.ROW_STONE);
		Widget other = row(InterfaceID.TOPLEVEL_PRE_EOC, 5, 897); // the side panel's own background: stays
		hider.apply(true);
		assertTrue(hiddenState.get(top)[0]);
		assertTrue(hiddenState.get(bottom)[0]);
		assertFalse(hiddenState.get(other)[0]);
		assertEquals(EnumSet.allOf(Tab.class), hider.hidden()); // rows are not tabs
		hider.apply(false);
		assertFalse(hiddenState.get(top)[0]);
		assertFalse(hiddenState.get(bottom)[0]);
	}

	@Test
	public void stoneRowWithChildrenOrInFixedStays()
	{
		Widget parent = row(InterfaceID.TOPLEVEL_OSRS_STRETCH, 39, GameTabs.ROW_TOP);
		when(parent.getStaticChildren()).thenReturn(new Widget[]{mock(Widget.class)});
		Widget plain = row(InterfaceID.TOPLEVEL_OSRS_STRETCH, 57, GameTabs.ROW_BOTTOM);
		Widget fixedRow = row(InterfaceID.TOPLEVEL, 30, GameTabs.ROW_TOP);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_OSRS_STRETCH);
		hider.apply(true);
		assertFalse(hiddenState.get(parent)[0]);
		assertTrue(hiddenState.get(plain)[0]);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
		hider.apply(true);
		assertFalse(hiddenState.get(fixedRow)[0]);
		assertFalse(hiddenState.get(plain)[0]); // layout switch showed it again
	}

	@Test
	public void stoneRowStaysOursWhenTheGameChangesItsSprite()
	{
		Widget top = row(InterfaceID.TOPLEVEL_PRE_EOC, 36, GameTabs.ROW_TOP);
		hider.apply(true);
		when(top.getSpriteId()).thenReturn(-1);
		hider.apply(true);
		hider.apply(false);
		assertFalse(hiddenState.get(top)[0]);
	}
}
