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
import java.awt.event.MouseEvent;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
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
}
