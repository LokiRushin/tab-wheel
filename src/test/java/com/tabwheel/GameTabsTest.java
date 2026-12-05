package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.Collections;
import java.util.EnumSet;
import net.runelite.api.Client;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptEventBuilder;
import net.runelite.api.widgets.Widget;
import org.junit.Before;
import org.junit.Test;

public class GameTabsTest
{
	private Client client;
	private Widget stone;
	private ScriptEventBuilder builder;
	private ScriptEvent event;
	private GameTabs tabs;

	@Before
	public void setUp()
	{
		client = mock(Client.class);
		stone = mock(Widget.class);
		builder = mock(ScriptEventBuilder.class, RETURNS_SELF);
		event = mock(ScriptEvent.class);
		when(builder.build()).thenReturn(event);
		when(client.createScriptEventBuilder(any(Object[].class))).thenReturn(builder);
		when(client.getTopLevelInterfaceId()).thenReturn(164);
		when(client.getWidget(10747956)).thenReturn(stone);
		tabs = new GameTabs(client);
	}

	@Test
	public void pressRunsTheStonesOwnListener()
	{
		Object[] listener = {1};
		when(stone.getOnOpListener()).thenReturn(listener);
		assertSame(stone, tabs.stone(Tab.COMBAT));
		assertTrue(tabs.press(Tab.COMBAT));
		verify(client).createScriptEventBuilder(listener);
		verify(builder).setSource(stone);
		verify(builder).setOp(1);
		verify(event).run();
	}

	@Test
	public void stoneWithoutListenerIsNotPressed()
	{
		assertFalse(tabs.press(Tab.COMBAT));
		verify(event, never()).run();
	}

	@Test
	public void usableFollowsGameHiddenButNotOurs()
	{
		assertTrue(tabs.usable(Tab.COMBAT, Collections.emptySet()));
		when(stone.isSelfHidden()).thenReturn(true);
		when(stone.isHidden()).thenReturn(true);
		assertFalse(tabs.usable(Tab.COMBAT, Collections.emptySet()));
		assertTrue(tabs.usable(Tab.COMBAT, EnumSet.of(Tab.COMBAT)));
	}

	@Test
	public void ourHiddenTabUnderGameHiddenParentIsNotUsable()
	{
		Widget parent = mock(Widget.class);
		when(parent.isHidden()).thenReturn(true);
		when(stone.getParent()).thenReturn(parent);
		when(stone.isSelfHidden()).thenReturn(true);
		when(stone.isHidden()).thenReturn(true);
		assertFalse(tabs.usable(Tab.COMBAT, EnumSet.of(Tab.COMBAT)));
	}

	@Test
	public void unknownTopLevelHasNoStones()
	{
		when(client.getTopLevelInterfaceId()).thenReturn(165);
		when(stone.getOnOpListener()).thenReturn(new Object[]{1});
		assertNull(tabs.stone(Tab.COMBAT));
		assertFalse(tabs.press(Tab.COMBAT));
		assertFalse(tabs.usable(Tab.COMBAT, Collections.emptySet()));
	}

	@Test
	public void layoutTablesUseTheGamevalIds()
	{
		when(client.getTopLevelInterfaceId()).thenReturn(548);
		assertTrue(tabs.fixedLayout());
		Widget icon = mock(Widget.class);
		when(client.getWidget(35913789)).thenReturn(icon); // Toplevel.ICON13
		assertSame(icon, tabs.icon(Tab.MUSIC));
		when(client.getTopLevelInterfaceId()).thenReturn(161);
		assertFalse(tabs.fixedLayout());
		Widget s = mock(Widget.class);
		when(client.getWidget(10551342)).thenReturn(s); // ToplevelOsrsStretch.STONE10
		assertSame(s, tabs.stone(Tab.LOGOUT));
	}

	@Test
	public void minimapHiddenOrMissingIsNull()
	{
		assertNull(tabs.minimap());
		Widget map = mock(Widget.class);
		when(client.getWidget(10747934)).thenReturn(map); // ToplevelPreEoc.MINIMAP
		assertSame(map, tabs.minimap());
		when(map.isHidden()).thenReturn(true);
		assertNull(tabs.minimap());
	}

	@Test
	public void openPanelReadsVarc171()
	{
		when(client.getVarcIntValue(171)).thenReturn(4);
		assertEquals(4, tabs.openPanel());
	}
}
