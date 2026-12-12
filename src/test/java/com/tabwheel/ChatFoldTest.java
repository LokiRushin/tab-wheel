package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.awt.Canvas;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import org.junit.Before;
import org.junit.Test;

public class ChatFoldTest
{
	private static final int WIDTH = 519;
	private static final int BUTTON_Y = 490;
	private final Client client = mock(Client.class);
	private final Widget parent = mock(Widget.class);
	private final List<Boolean> remembered = new ArrayList<>();
	private final ChatFold fold = new ChatFold(client, new GameTabs(client), remembered::add);
	private final Canvas canvas = new Canvas();
	private Widget row;

	@Before
	public void setup()
	{
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
		when(parent.getBounds()).thenReturn(new Rectangle(0, 338, WIDTH, 165));
		row = row(false);
	}

	private Widget row(boolean hidden)
	{
		Widget widget = mock(Widget.class);
		boolean[] state = {hidden};
		when(widget.isSelfHidden()).thenAnswer(i -> state[0]);
		when(widget.setHidden(anyBoolean())).thenAnswer(i ->
		{
			state[0] = i.getArgument(0);
			return widget;
		});
		when(widget.getParent()).thenReturn(parent);
		when(widget.getRelativeY()).thenReturn(142);
		when(widget.getHeight()).thenReturn(23);
		when(client.getWidget(InterfaceID.Chatbox.CONTROLS)).thenReturn(widget);
		return widget;
	}

	private Widget filter(int id, int left, int width)
	{
		Widget widget = mock(Widget.class);
		int[] originalX = {WIDTH - left - width};
		when(widget.getXPositionMode()).thenReturn(WidgetPositionMode.ABSOLUTE_RIGHT);
		when(widget.getOriginalX()).thenAnswer(i -> originalX[0]);
		when(widget.setOriginalX(anyInt())).thenAnswer(i ->
		{
			originalX[0] = i.getArgument(0);
			return widget;
		});
		when(client.getWidget(id)).thenReturn(widget);
		return widget;
	}

	private MouseEvent mouse(int id, int x, int y, int button)
	{
		return new MouseEvent(canvas, id, 0, 0, x, y, 1, false, button);
	}

	private MouseEvent press(int x, int y)
	{
		return fold.mouseListener().mousePressed(mouse(MouseEvent.MOUSE_PRESSED, x, y, MouseEvent.BUTTON1));
	}

	@Test
	public void disabledByDefaultEvenWhenFoldedStateWasSaved()
	{
		TabWheelConfig config = new TabWheelConfig() {};
		assertFalse(config.chatFold());
		assertFalse(config.chatFolded());
		fold.setFolded(true);
		fold.apply();

		assertFalse(press(10, BUTTON_Y).isConsumed());
		assertTrue(remembered.isEmpty());
		verifyNoInteractions(row);
	}

	@Test
	public void togglesAndRemembersTheStateOnPress()
	{
		fold.setEnabled(true);
		fold.apply();

		assertFalse(press(50, BUTTON_Y).isConsumed());
		assertTrue(press(10, BUTTON_Y).isConsumed());
		assertTrue(fold.mouseListener().mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, 10, BUTTON_Y, MouseEvent.BUTTON1)).isConsumed());
		assertTrue(fold.mouseListener().mouseClicked(mouse(MouseEvent.MOUSE_CLICKED, 10, BUTTON_Y, MouseEvent.BUTTON1)).isConsumed());
		fold.apply();
		assertTrue(row.isSelfHidden());

		assertTrue(press(10, BUTTON_Y).isConsumed());
		fold.apply();
		assertFalse(row.isSelfHidden());
		assertEquals(List.of(true, false), remembered);
	}

	@Test
	public void openRightClickMenuOverTheButtonGetsTheClick()
	{
		fold.setEnabled(true);
		fold.apply();
		when(client.isMenuOpen()).thenReturn(true);
		assertFalse(press(10, BUTTON_Y).isConsumed());
		assertFalse(fold.mouseListener().mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, 10, BUTTON_Y, MouseEvent.BUTTON1)).isConsumed());
		assertFalse(fold.mouseListener().mouseClicked(mouse(MouseEvent.MOUSE_CLICKED, 10, BUTTON_Y, MouseEvent.BUTTON1)).isConsumed());
		assertTrue(remembered.isEmpty());
		fold.apply();
		assertFalse(row.isSelfHidden());
		when(client.isMenuOpen()).thenReturn(false);
		assertTrue(press(10, BUTTON_Y).isConsumed());
		assertEquals(List.of(true), remembered);
	}

	@Test
	public void leavesOtherMouseButtonsAndGameDragsAlone()
	{
		fold.setEnabled(true);
		fold.apply();

		assertFalse(fold.mouseListener().mousePressed(mouse(MouseEvent.MOUSE_PRESSED, 10, BUTTON_Y, MouseEvent.BUTTON2)).isConsumed());
		assertFalse(press(50, BUTTON_Y).isConsumed());
		assertFalse(fold.mouseListener().mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, 10, BUTTON_Y, MouseEvent.NOBUTTON)).isConsumed());
		assertFalse(fold.mouseListener().mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, 10, BUTTON_Y, MouseEvent.BUTTON1)).isConsumed());
		assertTrue(remembered.isEmpty());
	}

	@Test
	public void openRowKeepsAllAndReportClearOfOtherButtonsInEveryLayout()
	{
		Widget all = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		Widget game = filter(InterfaceID.Chatbox.CHAT_GAME, 67, 56);
		Widget trade = filter(InterfaceID.Chatbox.CHAT_TRADE, 377, 56);
		Widget report = filter(InterfaceID.Chatbox.REPORTABUSE, 437, 79);
		fold.setEnabled(true);
		for (int layout : new int[]{InterfaceID.TOPLEVEL, InterfaceID.TOPLEVEL_OSRS_STRETCH, InterfaceID.TOPLEVEL_PRE_EOC})
		{
			when(client.getTopLevelInterfaceId()).thenReturn(layout);
			fold.apply();
			fold.apply();
			int allLeft = WIDTH - 56 - all.getOriginalX();
			int gameLeft = WIDTH - 56 - game.getOriginalX();
			assertEquals(30, allLeft);
			assertTrue(allLeft + 56 <= gameLeft);
			assertTrue(WIDTH - trade.getOriginalX() <= WIDTH - 79 - report.getOriginalX());
			verify(report, never()).setOriginalX(anyInt());
		}
		fold.setEnabled(false);
		fold.apply();
		assertEquals(458, all.getOriginalX());
		assertEquals(396, game.getOriginalX());
		assertEquals(86, trade.getOriginalX());
	}

	@Test
	public void narrowRowAlreadyHasRoomForTheFoldButton()
	{
		Widget all = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		fold.setEnabled(true);
		fold.apply();
		assertEquals(433, all.getOriginalX());

		when(row.getRelativeX()).thenReturn(58);
		when(row.getRelativeY()).thenReturn(2);
		when(row.getHeight()).thenReturn(28);
		fold.apply();
		assertEquals(458, all.getOriginalX());
		assertFalse(press(10, BUTTON_Y).isConsumed());
		assertTrue(press(10, 350).isConsumed());
	}

	@Test
	public void reappliesPositionAfterGameLayoutAndKeepsLatestPositionOnRestore()
	{
		Widget all = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		fold.setEnabled(true);
		fold.apply();
		all.setOriginalX(460);
		fold.apply();
		assertEquals(435, all.getOriginalX());
		fold.restore();
		assertEquals(460, all.getOriginalX());

		fold.apply();
		all.setOriginalX(462);
		fold.restore();
		assertEquals(462, all.getOriginalX());
	}

	@Test
	public void restoresOnlyTheCurrentRowItHid()
	{
		fold.setEnabled(true);
		fold.setFolded(true);
		fold.apply();
		assertTrue(row.isSelfHidden());

		Widget gameHidden = row(true);
		fold.apply();
		assertFalse(press(10, BUTTON_Y).isConsumed());
		fold.restore();
		assertTrue(row.isSelfHidden());
		verify(gameHidden, never()).setHidden(anyBoolean());

		Widget visible = row(false);
		fold.apply();
		assertTrue(visible.isSelfHidden());
		fold.setEnabled(false);
		assertFalse(press(10, BUTTON_Y).isConsumed());
		fold.apply();
		assertFalse(visible.isSelfHidden());
	}

	@Test
	public void discardsShiftedWidgetsAfterRebuild()
	{
		Widget old = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		fold.setEnabled(true);
		fold.apply();
		Widget fresh = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		fold.apply();
		assertEquals(433, fresh.getOriginalX());
		fold.restore();
		assertEquals(458, fresh.getOriginalX());
		assertEquals(433, old.getOriginalX());
	}

	@Test
	public void followsVisibilityAndRelogWithoutLosingFoldedState()
	{
		fold.setEnabled(true);
		fold.setFolded(true);
		fold.apply();
		assertTrue(row.isSelfHidden());

		when(parent.isHidden()).thenReturn(true);
		fold.apply();
		assertFalse(row.isSelfHidden());
		assertFalse(press(10, BUTTON_Y).isConsumed());

		when(parent.isHidden()).thenReturn(false);
		fold.apply();
		assertTrue(row.isSelfHidden());
		when(client.getGameState()).thenReturn(GameState.LOGIN_SCREEN);
		fold.apply();
		assertFalse(row.isSelfHidden());
		assertFalse(press(10, BUTTON_Y).isConsumed());

		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		Widget fresh = row(false);
		fold.apply();
		assertTrue(fresh.isSelfHidden());
	}

	@Test
	public void mapLoadKeepsTheChatFolded()
	{
		Widget all = filter(InterfaceID.Chatbox.CHAT_ALL, 5, 56);
		fold.setEnabled(true);
		fold.setFolded(true);
		fold.apply();
		assertTrue(row.isSelfHidden());
		when(client.getGameState()).thenReturn(GameState.LOADING);
		fold.apply();
		assertTrue("a map load is still in game: the row stays folded", row.isSelfHidden());
		verify(row).setHidden(true);
		verify(row, never()).setHidden(false);

		// unfolded: the filter buttons keep their shifted place through the load, no back-and-forth
		fold.setFolded(false);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		fold.apply();
		assertEquals(433, all.getOriginalX());
		when(client.getGameState()).thenReturn(GameState.LOADING);
		fold.apply();
		assertEquals(433, all.getOriginalX());
		verify(all).setOriginalX(anyInt());
	}

	@Test
	public void inGameMeansLoggedInOrLoading()
	{
		assertTrue(GameTabs.inGame(GameState.LOGGED_IN));
		assertTrue(GameTabs.inGame(GameState.LOADING));
		assertFalse(GameTabs.inGame(GameState.LOGIN_SCREEN));
		assertFalse(GameTabs.inGame(GameState.HOPPING));
		assertFalse(GameTabs.inGame(GameState.CONNECTION_LOST));
		assertFalse(GameTabs.inGame(null));
	}

	private BufferedImage renderAt(int mx, int my)
	{
		when(client.getMouseCanvasPosition()).thenReturn(new net.runelite.api.Point(mx, my));
		BufferedImage image = new BufferedImage(40, 520, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(0x3a2e22)); // chatbox-ish brown under the button
		graphics.fillRect(0, 0, 40, 520);
		fold.render(graphics);
		graphics.dispose();
		return image;
	}

	private static BufferedImage drawnDirectly(Rectangle b, boolean hover, boolean folded)
	{
		BufferedImage image = new BufferedImage(40, 520, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(new Color(0x3a2e22));
		graphics.fillRect(0, 0, 40, 520);
		ChatFold.drawButton(graphics, b, hover, folded);
		graphics.dispose();
		return image;
	}

	private static void assertClose(String what, BufferedImage want, BufferedImage got)
	{
		int worst = 0;
		for (int y = 0; y < want.getHeight(); y++)
		{
			for (int x = 0; x < want.getWidth(); x++)
			{
				int a = want.getRGB(x, y), b = got.getRGB(x, y);
				for (int shift = 0; shift < 32; shift += 8)
				{
					worst = Math.max(worst, Math.abs((a >>> shift & 0xff) - (b >>> shift & 0xff)));
				}
			}
		}
		assertTrue(what + ": channel off by " + worst, worst <= 1); // through an image: 8-bit rounding, at most 1 per channel
	}

	@Test
	public void buttonArtIsDrawnOncePerSizeAndLooksTheSame()
	{
		fold.setEnabled(true);
		fold.apply();
		Rectangle b = new Rectangle(2, 481, 21, 21); // 23-high row at y 480: a 21 px button
		for (boolean folded : new boolean[]{false, true})
		{
			fold.setFolded(folded);
			fold.apply();
			assertClose("folded=" + folded + " normal", drawnDirectly(b, false, folded), renderAt(300, 10));
			assertClose("folded=" + folded + " hover", drawnDirectly(b, true, folded), renderAt(10, BUTTON_Y));
		}
		assertEquals(4, fold.artBuilds());
		for (int i = 0; i < 5; i++)
		{
			renderAt(10, BUTTON_Y);
			renderAt(300, 10);
		}
		assertEquals("every frame after the first reuses the art", 4, fold.artBuilds());

		when(row.getHeight()).thenReturn(19); // a new button size draws again
		fold.apply();
		renderAt(300, 10);
		assertEquals(5, fold.artBuilds());
		assertClose("new size", drawnDirectly(new Rectangle(2, 481, 17, 17), false, true), renderAt(300, 10));
	}

	@Test
	public void paintsTheButtonOnlyWhileTheRowIsAvailable()
	{
		BufferedImage image = new BufferedImage(32, 503, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try
		{
			fold.render(graphics);
			assertEquals(0, image.getRGB(10, BUTTON_Y));
			fold.setEnabled(true);
			fold.apply();
			fold.render(graphics);
			assertTrue((image.getRGB(10, BUTTON_Y) >>> 24) > 0);
		}
		finally
		{
			graphics.dispose();
		}
	}
}
