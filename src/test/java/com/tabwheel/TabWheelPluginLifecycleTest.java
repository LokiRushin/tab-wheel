package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.events.BeforeRender;
import net.runelite.api.events.ClientTick;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.ConfigProfile;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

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
		p.input = new WheelInput(p.controller, false);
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

	@Test
	public void blockingSideButtonsMidHoldDropsTheHold() throws Exception
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL_PRE_EOC);
		when(client.getCanvasWidth()).thenReturn(765);
		when(client.getCanvasHeight()).thenReturn(503);
		when(client.getVarcIntValue(171)).thenReturn(-1);
		long[] now = {0};
		GameTabs tabs = new GameTabs(client);
		TabWheelPlugin p = new TabWheelPlugin();
		set(p, "clientThread", mock(ClientThread.class));
		p.controller = new WheelController(client, mock(ClientThread.class), new TabWheelConfig()
		{
		}, tabs, new TabHistory(), () -> now[0]);
		p.input = new WheelInput(p.controller, false);
		p.controller.onClientTick();
		p.input.mousePressed(mouse(4, 100, 100));
		now[0] = 150;
		assertNotNull(p.controller.view());

		ConfigChanged block = new ConfigChanged();
		block.setGroup(net.runelite.client.config.RuneLiteConfig.GROUP_NAME);
		block.setKey("blockExtraMouseButtons");
		p.onConfigChanged(block);
		assertNull("the wheel does not stay stuck open", p.controller.view());
	}

	private static net.runelite.api.events.GameStateChanged gameState(GameState s)
	{
		net.runelite.api.events.GameStateChanged e = new net.runelite.api.events.GameStateChanged();
		e.setGameState(s);
		return e;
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
		p.input = new WheelInput(p.controller, false);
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

		SwingUtilities.invokeAndWait(p::shutDown);
		MouseEvent press = mouse(MouseEvent.BUTTON1, 10, 490);
		oldFold.mouseListener().mousePressed(press);
		verify(press, never()).consume();
		// Started again before the queue ran: the wheel instances are new and the fold keeps its widget ownership.
		p.controller = new WheelController(client, ct, new TabWheelConfig()
		{
		}, tabs, new TabHistory(), () -> now[0]);
		p.input = new WheelInput(p.controller, false);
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

		SwingUtilities.invokeAndWait(plugin::startUp);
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

		// a map load keeps it folded; leaving the game shows the row again
		plugin.onGameStateChanged(gameState(GameState.LOADING));
		assertTrue(row.isSelfHidden());
		plugin.onGameStateChanged(gameState(GameState.LOGIN_SCREEN));
		assertFalse(row.isSelfHidden());
		plugin.onBeforeRender(new BeforeRender());
		assertTrue(row.isSelfHidden()); // the client mock still says LOGGED_IN: folded again

		when(config.chatFold()).thenReturn(false);
		plugin.onConfigChanged(chatSetting(TabWheelConfig.CHAT_FOLD));
		assertFalse(row.isSelfHidden());
		SwingUtilities.invokeAndWait(plugin::shutDown);
		verify(mouseManager).unregisterMouseListener(plugin.chatFold.mouseListener());
		verify(overlayManager).remove(plugin.chatFold);
	}

	@Test
	public void outOfGameFramesNeverAskForTheTopLevel() throws Exception
	{
		// RuneMod's client threw from getTopLevelInterfaceId() while it was still starting (seen 2026-12-09)
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.STARTING);
		when(client.getTopLevelInterfaceId()).thenThrow(new NullPointerException("interface not loaded yet"));
		ClientThread clientThread = mock(ClientThread.class);
		TabWheelConfig config = mock(TabWheelConfig.class);
		when(config.order()).thenReturn(WheelOrder.DEFAULT);
		when(config.hideTabButtons()).thenReturn(true);
		when(config.chatFold()).thenReturn(true);
		TabWheelPlugin plugin = new TabWheelPlugin();
		set(plugin, "client", client);
		set(plugin, "clientThread", clientThread);
		set(plugin, "config", config);
		set(plugin, "configManager", mock(ConfigManager.class));
		set(plugin, "mouseManager", mock(MouseManager.class));
		set(plugin, "keyManager", mock(KeyManager.class));
		set(plugin, "overlayManager", mock(OverlayManager.class));
		set(plugin, "spriteManager", mock(SpriteManager.class));
		SwingUtilities.invokeAndWait(plugin::startUp);
		for (GameState s : new GameState[]{GameState.STARTING, GameState.LOGIN_SCREEN, GameState.HOPPING, GameState.CONNECTION_LOST})
		{
			when(client.getGameState()).thenReturn(s);
			plugin.onBeforeRender(new BeforeRender());
			plugin.controller.setPanelShowing(true); // the side panel's preview is open at the login screen
			plugin.onClientTick(new ClientTick());
		}
		verify(client, never()).getTopLevelInterfaceId();
		SwingUtilities.invokeAndWait(plugin::shutDown);
	}

	@Test
	public void previewRespondsToSettingsAndProfileEventsWithNoGameLoggedIn() throws Exception
	{
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		ConfigManager manager = mock(ConfigManager.class);
		when(manager.getProfile()).thenReturn(mock(ConfigProfile.class));
		AtomicReference<String> order = new AtomicReference<>("inventory,magic");
		TabWheelConfig config = new TabWheelConfig()
		{
			@Override
			public String order()
			{
				return order.get();
			}

			@Override
			public int opacity()
			{
				return 100;
			}
		};
		BufferedImage inventoryIcon = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = inventoryIcon.createGraphics();
		graphics.setColor(Color.ORANGE);
		graphics.fillRect(0, 0, 10, 10);
		graphics.dispose();
		SpriteManager sprites = mock(SpriteManager.class);
		when(sprites.getSprite(Tab.INVENTORY.defaultSprite(), 0)).thenReturn(inventoryIcon);
		ClientToolbar toolbar = mock(ClientToolbar.class);
		TabWheelPlugin plugin = new TabWheelPlugin();
		set(plugin, "client", client);
		set(plugin, "clientThread", mock(ClientThread.class));
		set(plugin, "config", config);
		set(plugin, "configManager", manager);
		set(plugin, "mouseManager", mock(MouseManager.class));
		set(plugin, "keyManager", mock(KeyManager.class));
		set(plugin, "overlayManager", mock(OverlayManager.class));
		set(plugin, "clientToolbar", toolbar);
		set(plugin, "spriteManager", sprites);
		doAnswer(change -> {
			order.set(change.getArgument(2));
			plugin.onConfigChanged(chatSetting("order"));
			return null;
		}).when(manager).setConfiguration(eq(TabWheelConfig.GROUP), eq("order"), anyString());

		SwingUtilities.invokeAndWait(plugin::startUp);
		try
		{
			ArgumentCaptor<NavigationButton> button = ArgumentCaptor.forClass(NavigationButton.class);
			verify(toolbar).addNavigation(button.capture());
			TabWheelPanel panel = (TabWheelPanel) button.getValue().getPanel();
			plugin.onClientTick(new ClientTick());
			// side panel not open: its icons are not collected
			verify(sprites, never()).getSprite(Tab.INVENTORY.defaultSprite(), 0);
			SwingUtilities.invokeAndWait(panel::onActivate); // RuneLite calls this when the panel is shown
			plugin.onClientTick(new ClientTick());
			SwingUtilities.invokeAndWait(() -> {
				WheelPreview preview = preview(panel);
				preview.setSize(164, 164);
				BufferedImage frame = new BufferedImage(164, 164, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = frame.createGraphics();
				preview.paint(g);
				g.dispose();
				assertEquals(List.of(Tab.INVENTORY, Tab.MAGIC), preview.view().slices);
				assertEquals(Color.ORANGE.getRGB(), frame.getRGB(82, 27));
			});

			ConfigChanged uncheck = chatSetting("show_inventory");
			uncheck.setNewValue("false");
			plugin.onConfigChanged(uncheck);
			SwingUtilities.invokeAndWait(() -> assertEquals(List.of(Tab.MAGIC), preview(panel).view().slices));

			when(manager.getProfile()).thenReturn(mock(ConfigProfile.class));
			order.set("music,quests");
			ConfigChanged staleTickBox = chatSetting("show_inventory");
			staleTickBox.setNewValue("true");
			plugin.onConfigChanged(staleTickBox);
			plugin.onProfileChanged(new ProfileChanged());
			SwingUtilities.invokeAndWait(() -> assertEquals(List.of(Tab.MUSIC, Tab.QUESTS), preview(panel).view().slices));
			assertEquals("music,quests", order.get());
		}
		finally
		{
			SwingUtilities.invokeAndWait(plugin::shutDown);
		}
	}

	private static WheelPreview preview(TabWheelPanel panel)
	{
		Container footer = (Container) ((BorderLayout) panel.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
		return (WheelPreview) ((BorderLayout) footer.getLayout()).getLayoutComponent(BorderLayout.CENTER);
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
