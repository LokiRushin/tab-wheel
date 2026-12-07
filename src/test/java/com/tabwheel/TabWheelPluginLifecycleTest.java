package com.tabwheel;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;

public class TabWheelPluginLifecycleTest
{
	private static MouseEvent mouse(int button, int x, int y)
	{
		MouseEvent e = mock(MouseEvent.class);
		when(e.getButton()).thenReturn(button);
		when(e.getX()).thenReturn(x);
		when(e.getY()).thenReturn(y);
		return e;
	}

	@Test
	public void shutDownWhileHeldClearsState()
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getCanvasWidth()).thenReturn(765);
		when(client.getCanvasHeight()).thenReturn(503);
		when(client.getVarcIntValue(171)).thenReturn(-1);
		Widget stone = mock(Widget.class);
		boolean[] hidden = new boolean[1];
		when(stone.isSelfHidden()).thenAnswer(i -> hidden[0]);
		when(stone.setHidden(anyBoolean())).thenAnswer(i -> {
			hidden[0] = i.getArgument(0);
			return stone;
		});
		when(stone.getOnOpListener()).thenReturn(new Object[]{1});
		when(client.getWidget(InterfaceID.ToplevelPreEoc.STONE1)).thenReturn(stone);
		ClientThread ct = mock(ClientThread.class);
		doAnswer(inv -> {
			((Runnable) inv.getArgument(0)).run();
			return null;
		}).when(ct).invoke(any(Runnable.class));

		long[] now = {0};
		GameTabs tabs = new GameTabs(client);
		TabWheelPlugin p = new TabWheelPlugin();
		p.controller = new WheelController(client, ct, new TabWheelConfig()
		{
		}, tabs, new TabHistory(), () -> now[0]);
		p.input = new WheelInput(p.controller);
		p.hider = new TabHider(tabs);
		p.chatFold = new ChatFold(client, tabs, folded -> {});
		p.controller.onClientTick();
		p.hider.apply(true);
		assertTrue(hidden[0]);

		p.input.mousePressed(mouse(4, 100, 100));
		now[0] = 150;
		assertNotNull(p.controller.view());

		p.teardown();

		assertNull(p.controller.view());
		assertFalse("hider restored", hidden[0]);
		MouseEvent release = mouse(4, 160, 100);
		p.input.mouseReleased(release);
		verify(release).consume(); // the held button's release still never reaches the game
		verify(client, never()).createScriptEventBuilder(any(Object[].class));
	}

	private static void set(Object o, String field, Object v) throws Exception
	{
		java.lang.reflect.Field f = o.getClass().getDeclaredField(field);
		f.setAccessible(true);
		f.set(o, v);
	}

	/**
	 * Switched off and on again before the client thread got to the queued teardown (a busy client thread, a profile
	 * switch): the teardown must restore the buttons the OLD hider hid, not act on the new instances.
	 */
	@Test
	public void queuedTeardownRestoresTheInstancesItStopped() throws Exception
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getCanvasWidth()).thenReturn(765);
		when(client.getCanvasHeight()).thenReturn(503);
		when(client.getVarcIntValue(171)).thenReturn(-1);
		Widget stone = mock(Widget.class);
		boolean[] hidden = new boolean[1];
		when(stone.isSelfHidden()).thenAnswer(i -> hidden[0]);
		when(stone.setHidden(anyBoolean())).thenAnswer(i -> {
			hidden[0] = i.getArgument(0);
			return stone;
		});
		when(stone.getOnOpListener()).thenReturn(new Object[]{1});
		when(client.getWidget(InterfaceID.ToplevelPreEoc.STONE1)).thenReturn(stone);
		java.util.List<Runnable> queue = new java.util.ArrayList<>();
		ClientThread ct = mock(ClientThread.class);
		doAnswer(inv -> {
			queue.add(inv.getArgument(0)); // the client thread is busy: runs later
			return null;
		}).when(ct).invoke(any(Runnable.class));

		long[] now = {0};
		GameTabs tabs = new GameTabs(client);
		TabWheelPlugin p = new TabWheelPlugin();
		set(p, "clientThread", ct);
		set(p, "mouseManager", mock(MouseManager.class));
		set(p, "keyManager", mock(KeyManager.class));
		set(p, "overlayManager", mock(OverlayManager.class));
		p.controller = new WheelController(client, ct, new TabWheelConfig()
		{
		}, tabs, new TabHistory(), () -> now[0]);
		p.input = new WheelInput(p.controller);
		TabHider old = new TabHider(tabs);
		p.hider = old;
		Widget row = chatRow(client);
		ChatFold oldFold = new ChatFold(client, tabs, folded -> {});
		p.chatFold = oldFold;
		oldFold.setEnabled(true);
		oldFold.setFolded(true);
		oldFold.apply();
		p.controller.onClientTick();
		old.apply(true);
		assertTrue(hidden[0]);
		assertTrue(row.isSelfHidden());

		p.shutDown();
		MouseEvent press = mouse(MouseEvent.BUTTON1, 10, 490);
		oldFold.mouseListener().mousePressed(press);
		verify(press, never()).consume();
		// Started again before the queue ran: the wheel instances are new and the fold keeps its widget ownership.
		p.controller = new WheelController(client, ct, new TabWheelConfig()
		{
		}, tabs, new TabHistory(), () -> now[0]);
		p.input = new WheelInput(p.controller);
		p.hider = new TabHider(tabs);
		p.chatFold.setEnabled(true);
		p.chatFold.apply();
		queue.forEach(Runnable::run);

		assertFalse("the old hider's buttons are shown again", hidden[0]);
		assertFalse("the old fold's row is shown again", row.isSelfHidden());
	}

	@Test
	public void chatFoldStartsWithStoredStateAndRespondsToSettings() throws Exception
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
		Widget row = chatRow(client);
		ClientThread clientThread = mock(ClientThread.class);
		doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		TabWheelConfig config = mock(TabWheelConfig.class);
		when(config.order()).thenReturn(WheelOrder.DEFAULT);
		when(config.chatFold()).thenReturn(true);
		when(config.chatFolded()).thenReturn(true);
		ConfigManager configManager = mock(ConfigManager.class);
		MouseManager mouseManager = mock(MouseManager.class);
		OverlayManager overlayManager = mock(OverlayManager.class);
		TabWheelPlugin plugin = new TabWheelPlugin();
		set(plugin, "client", client);
		set(plugin, "clientThread", clientThread);
		set(plugin, "config", config);
		set(plugin, "configManager", configManager);
		set(plugin, "mouseManager", mouseManager);
		set(plugin, "keyManager", mock(KeyManager.class));
		set(plugin, "overlayManager", overlayManager);

		plugin.startUp();
		verify(mouseManager).registerMouseListener(plugin.chatFold.mouseListener());
		verify(overlayManager).add(plugin.chatFold);
		plugin.onBeforeRender(new BeforeRender());
		assertTrue(row.isSelfHidden());

		plugin.chatFold.mouseListener().mousePressed(mouse(MouseEvent.BUTTON1, 10, 490));
		verify(configManager).setConfiguration(TabWheelConfig.GROUP, TabWheelConfig.CHAT_FOLDED, false);
		plugin.onBeforeRender(new BeforeRender());
		assertFalse(row.isSelfHidden());

		plugin.onConfigChanged(chatSetting(TabWheelConfig.CHAT_FOLDED));
		plugin.onBeforeRender(new BeforeRender());
		assertTrue(row.isSelfHidden());

		when(config.chatFold()).thenReturn(false);
		plugin.onConfigChanged(chatSetting(TabWheelConfig.CHAT_FOLD));
		assertFalse(row.isSelfHidden());
		plugin.shutDown();
		verify(mouseManager).unregisterMouseListener(plugin.chatFold.mouseListener());
		verify(overlayManager).remove(plugin.chatFold);
	}

	private static ConfigChanged chatSetting(String key)
	{
		ConfigChanged event = new ConfigChanged();
		event.setGroup(TabWheelConfig.GROUP);
		event.setKey(key);
		return event;
	}

	private static Widget chatRow(Client client)
	{
		Widget parent = mock(Widget.class);
		when(parent.getBounds()).thenReturn(new Rectangle(0, 338, 519, 165));
		Widget row = mock(Widget.class);
		when(row.getParent()).thenReturn(parent);
		when(row.getRelativeY()).thenReturn(142);
		when(row.getHeight()).thenReturn(23);
		boolean[] hidden = new boolean[1];
		when(row.isSelfHidden()).thenAnswer(i -> hidden[0]);
		when(row.setHidden(anyBoolean())).thenAnswer(i ->
		{
			hidden[0] = i.getArgument(0);
			return row;
		});
		when(client.getWidget(InterfaceID.Chatbox.CONTROLS)).thenReturn(row);
		return row;
	}
}
