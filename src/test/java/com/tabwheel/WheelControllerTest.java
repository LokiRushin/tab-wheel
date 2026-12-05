package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptEventBuilder;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import org.junit.Before;
import org.junit.Test;

public class WheelControllerTest
{
	private static final int[] STONES_164 = {
		InterfaceID.ToplevelPreEoc.STONE0, InterfaceID.ToplevelPreEoc.STONE1, InterfaceID.ToplevelPreEoc.STONE2,
		InterfaceID.ToplevelPreEoc.STONE3, InterfaceID.ToplevelPreEoc.STONE4, InterfaceID.ToplevelPreEoc.STONE5,
		InterfaceID.ToplevelPreEoc.STONE6, InterfaceID.ToplevelPreEoc.STONE7, InterfaceID.ToplevelPreEoc.STONE8,
		InterfaceID.ToplevelPreEoc.STONE9, InterfaceID.ToplevelPreEoc.STONE10, InterfaceID.ToplevelPreEoc.STONE11,
		InterfaceID.ToplevelPreEoc.STONE12, InterfaceID.ToplevelPreEoc.STONE13};

	private Client client;
	private final Map<Tab, Widget> stones = new EnumMap<>(Tab.class);
	private final Map<Widget, Tab> byStone = new java.util.HashMap<>();
	private final List<Tab> pressed = new ArrayList<>();
	private long now;
	private String order = "combat,skills,quests,clan";
	private Placement placement = Placement.POINTER;
	private int size = 100;
	private int panel = -1;
	private TabHistory history;
	private WheelController wc;

	@Before
	public void setUp()
	{
		client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getCanvasWidth()).thenReturn(765);
		when(client.getCanvasHeight()).thenReturn(503);
		when(client.getVarcIntValue(171)).thenAnswer(i -> panel);
		for (Tab t : Tab.values())
		{
			Widget s = mock(Widget.class);
			when(s.getOnOpListener()).thenReturn(new Object[]{t.ordinal()});
			when(client.getWidget(STONES_164[t.ordinal()])).thenReturn(s);
			stones.put(t, s);
			byStone.put(s, t);
		}
		when(client.createScriptEventBuilder(any(Object[].class))).thenAnswer(inv -> {
			ScriptEventBuilder b = mock(ScriptEventBuilder.class, RETURNS_SELF);
			Widget[] src = new Widget[1];
			when(b.setSource(any())).thenAnswer(a -> {
				src[0] = a.getArgument(0);
				return b;
			});
			ScriptEvent ev = mock(ScriptEvent.class);
			doAnswer(a -> pressed.add(byStone.get(src[0]))).when(ev).run();
			when(b.build()).thenReturn(ev);
			return b;
		});
		ClientThread ct = mock(ClientThread.class);
		doAnswer(inv -> {
			((Runnable) inv.getArgument(0)).run();
			return null;
		}).when(ct).invoke(any(Runnable.class));

		TabWheelConfig cfg = new TabWheelConfig()
		{
			@Override
			public String order()
			{
				return order;
			}

			@Override
			public Placement placement()
			{
				return placement;
			}

			@Override
			public int size()
			{
				return size;
			}
		};
		history = new TabHistory();
		wc = new WheelController(client, ct, cfg, new GameTabs(client), history, () -> now);
		wc.onClientTick();
	}

	@Test
	public void flickOpensChosenTab()
	{
		now = 0;
		wc.begin(100, 100);
		now = 50;
		wc.end(150, 100);
		assertEquals(List.of(Tab.SKILLS), pressed);
	}

	@Test
	public void greyedSliceDoesNothing()
	{
		when(stones.get(Tab.SKILLS).isHidden()).thenReturn(true);
		when(stones.get(Tab.SKILLS).isSelfHidden()).thenReturn(true);
		wc.onClientTick();
		wc.begin(100, 100);
		now = 50;
		wc.end(150, 100);
		assertTrue(pressed.isEmpty());
	}

	@Test
	public void ourHiddenSliceStillWorks()
	{
		when(stones.get(Tab.SKILLS).isHidden()).thenReturn(true);
		when(stones.get(Tab.SKILLS).isSelfHidden()).thenReturn(true);
		wc.setHiddenByUs(java.util.EnumSet.of(Tab.SKILLS));
		wc.begin(100, 100);
		now = 50;
		wc.end(150, 100);
		assertEquals(List.of(Tab.SKILLS), pressed);
	}

	@Test
	public void tapUsesHistory()
	{
		panel = Tab.INVENTORY.panel();
		wc.onClientTick();
		panel = Tab.COMBAT.panel();
		wc.onClientTick();
		wc.begin(100, 100);
		now = 120;
		wc.end(102, 101);
		assertEquals(List.of(Tab.INVENTORY), pressed);
	}

	@Test
	public void tapWithNoHistoryDoesNothing()
	{
		wc.begin(100, 100);
		now = 120;
		wc.end(100, 100);
		assertTrue(pressed.isEmpty());
	}

	@Test
	public void minimapPlacementCentresOnMinimap()
	{
		placement = Placement.MINIMAP;
		Widget map = mock(Widget.class);
		when(map.getBounds()).thenReturn(new Rectangle(500, 20, 150, 150));
		when(client.getWidget(InterfaceID.ToplevelPreEoc.MINIMAP)).thenReturn(map);
		wc.onClientTick();
		wc.begin(300, 300);
		now = 120;
		WheelView v = wc.view();
		assertEquals(575, v.cx);
		assertEquals(95, v.cy);
		assertEquals(79, v.radius);
		// the pick is still the flick from the press point
		wc.end(300, 250);
		assertEquals(List.of(Tab.COMBAT), pressed);
	}

	@Test
	public void minimapMissingFallsBackToPointer()
	{
		placement = Placement.MINIMAP;
		wc.onClientTick();
		wc.begin(300, 300);
		now = 120;
		WheelView v = wc.view();
		assertEquals(300, v.cx);
		assertEquals(300, v.cy);
		assertEquals(78, v.radius);
	}

	@Test
	public void centreUsesEventCoordinates()
	{
		wc.begin(30, 30);
		now = 100;
		WheelView v = wc.view();
		assertEquals(78, v.cx);
		assertEquals(78, v.cy);
		// moving right of the press point (not of the drawn centre) lights slice 1
		wc.moved(80, 30);
		assertEquals(1, wc.view().hover);
		wc.end(80, 30);
		assertEquals(List.of(Tab.SKILLS), pressed);
	}

	@Test
	public void sizeScalesPointerRadius()
	{
		size = 150;
		wc.begin(400, 250);
		now = 100;
		assertEquals(117, wc.view().radius);
	}

	@Test
	public void sizeOutsideItsRangeIsClamped()
	{
		// a hand-edited or damaged profile value: the settings panel only allows 60..160
		size = -500;
		wc.begin(400, 250);
		now = 100;
		assertEquals(47, wc.view().radius); // as size 60
		wc.cancel();
		size = 100000;
		wc.begin(400, 250);
		now = 200;
		assertEquals(125, wc.view().radius); // as size 160
	}

	@Test
	public void wheelOfAnyRadiusPaintsWithoutError()
	{
		List<Tab> slices = List.of(Tab.COMBAT, Tab.SKILLS, Tab.QUESTS);
		boolean[] usable = {true, true, true};
		java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics2D g = img.createGraphics();
		for (int r : new int[]{-400, -4, 0, 1})
		{
			WheelView v = new WheelView(32, 32, r, slices, usable, 0, null);
			new WheelPainter().paint(g, v, v.radius / WheelPainter.OUTER, 0.9f, java.awt.Color.RED, t -> null, null);
		}
		g.dispose();
	}

	@Test
	public void keyRepeatDoesNotRestart()
	{
		wc.begin(100, 100);
		now = 20;
		wc.begin(300, 300);
		now = 60;
		wc.end(100, 40);
		assertEquals(List.of(Tab.COMBAT), pressed);
	}

	@Test
	public void viewNullBeforeDelay()
	{
		wc.begin(100, 100);
		now = 50;
		assertNull(wc.view());
		now = 100;
		WheelView v = wc.view();
		assertNotNull(v);
		assertEquals(List.of(Tab.COMBAT, Tab.SKILLS, Tab.QUESTS, Tab.CLAN), v.slices);
		assertEquals(4, v.usable.length);
		assertTrue(v.usable[0]);
	}

	@Test
	public void viewShowsOpenTab()
	{
		panel = Tab.QUESTS.panel();
		wc.onClientTick();
		wc.begin(100, 100);
		now = 100;
		assertEquals(Tab.QUESTS, wc.view().open);
	}

	@Test
	public void cancelDropsTheHold()
	{
		wc.begin(100, 100);
		now = 150;
		wc.cancel();
		assertNull(wc.view());
		wc.end(150, 100);
		assertTrue(pressed.isEmpty());
		wc.begin(100, 100);
		now = 200;
		wc.end(150, 100);
		assertEquals(List.of(Tab.SKILLS), pressed);
	}

	@Test
	public void lostCancels()
	{
		wc.begin(100, 100);
		wc.lost();
		now = 50;
		wc.end(150, 100);
		assertTrue(pressed.isEmpty());
	}

	@Test
	public void notLoggedInDisables()
	{
		assertTrue(wc.enabled());
		when(client.getGameState()).thenReturn(GameState.LOADING);
		wc.onClientTick();
		assertTrue("a map load is still in game", wc.enabled());
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		wc.onClientTick();
		assertFalse(wc.enabled());
	}

	@Test
	public void typingTargetFromChatbox()
	{
		assertFalse(wc.typingTarget());
		Widget chat = mock(Widget.class);
		when(chat.getOnKeyListener()).thenReturn(new Object[]{1});
		when(client.getWidget(InterfaceID.Chatbox.UNIVERSE)).thenReturn(chat);
		wc.onClientTick();
		assertTrue(wc.typingTarget());
		Widget input = mock(Widget.class);
		when(input.getText()).thenReturn("<col=0000ff>Press Enter to Chat...");
		when(client.getWidget(InterfaceID.Chatbox.INPUT)).thenReturn(input);
		wc.onClientTick();
		assertFalse(wc.typingTarget());
		when(client.getVarcIntValue(5)).thenReturn(11); // MESLAYERMODE: a search box is open
		wc.onClientTick();
		assertTrue(wc.typingTarget());
	}

	@Test
	public void emptyWheelStillTaps()
	{
		order = "-combat";
		wc.reload();
		panel = 3;
		wc.onClientTick();
		panel = 0;
		wc.onClientTick();
		wc.begin(100, 100);
		now = 100;
		assertNull(wc.view());
		wc.end(150, 100);
		assertEquals(List.of(Tab.INVENTORY), pressed);
	}
}
