package com.tabwheel;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class TabWheelPanelTest
{
	private ConfigManager cm;
	private TabWheelPanel panel;
	private WheelController wheel;
	private String order = WheelOrder.DEFAULT;
	private long now;
	private int wheelSize = 100;
	private final TabWheelConfig config = new TabWheelConfig()
	{
		@Override
		public String order()
		{
			return order;
		}

		@Override
		public int size()
		{
			return wheelSize;
		}
	};

	@Before
	public void setUp() throws Exception
	{
		cm = mock(ConfigManager.class);
		Client client = mock(Client.class);
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getTopLevelInterfaceId()).thenReturn(InterfaceID.TOPLEVEL);
		when(client.getCanvasWidth()).thenReturn(765);
		when(client.getCanvasHeight()).thenReturn(503);
		when(client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL)).thenReturn(-1);
		Widget widget = mock(Widget.class);
		when(client.getWidget(anyInt())).thenReturn(widget);
		wheel = new WheelController(client, mock(ClientThread.class), config, new GameTabs(client), new TabHistory(), () -> now);
		SwingUtilities.invokeAndWait(() -> panel = new TabWheelPanel(cm, config, wheel, TabWheelPanelTest::icon, () -> { }));
	}

	@After
	public void tearDown() throws Exception
	{
		if (panel != null)
		{
			SwingUtilities.invokeAndWait(panel::onDeactivate);
		}
	}

	@Test
	public void showingThePanelTellsTheController() throws Exception
	{
		assertFalse(wheel.panelShowing());
		SwingUtilities.invokeAndWait(panel::onActivate);
		assertTrue(wheel.panelShowing());
		SwingUtilities.invokeAndWait(panel::onDeactivate);
		assertFalse(wheel.panelShowing());
	}

	@Test
	public void toggleWritesOrderAndUpdatesThePreview() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			Container row = (Container) layoutRows().getComponent(3);
			JCheckBox box = (JCheckBox) ((Container) row.getComponent(0)).getComponent(0);
			box.doClick(0);
			assertEquals(new WheelOrder.Entry(Tab.INVENTORY, false), panel.entries().get(3));
			assertFalse(preview().view().slices.contains(Tab.INVENTORY));
			row = (Container) layoutRows().getComponent(3);
			((JCheckBox) ((Container) row.getComponent(0)).getComponent(0)).doClick(0);
			assertEquals(Tab.INVENTORY, preview().view().slices.get(3));
		});
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.replace("inventory", "-inventory"));
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT);
	}

	@Test
	public void moveUpAtTopIsNoop() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel.moveUp(Tab.COMBAT);
			assertEquals(Tab.COMBAT, panel.entries().get(0).tab);
		});
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}

	@Test
	public void moveDownAtBottomIsNoop() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> panel.moveDown(Tab.MUSIC));
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}

	@Test
	public void moveDownSwapsAndHighlightsTheMovedTab() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel.reload("combat,skills,quests,inventory");
			JPanel rows = layoutRows();
			((JButton) arrows(rows, 0).getComponent(1)).doClick(0);
			assertEquals(List.of(Tab.SKILLS, Tab.COMBAT, Tab.QUESTS, Tab.INVENTORY), preview().view().slices);
			panel.reload(WheelOrder.format(panel.entries())); // The panel receives its own config change too.
			assertHighlightedOnRight();
		});
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.format(WheelOrder.parse("skills,combat,quests,inventory")));
	}

	@Test
	public void moveUpSwapsAndUpdatesThePreview() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			JPanel rows = layoutRows();
			((JButton) arrows(rows, 13).getComponent(0)).doClick(0);
			assertEquals(Tab.MUSIC, preview().view().slices.get(12));
			assertEquals(Tab.EMOTES, preview().view().slices.get(13));
		});
	}

	@Test
	public void resetRestoresDefaultInRowsAndPreview() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel.reload("music,-combat");
			((JButton) actions().getComponent(0)).doClick(0);
			assertEquals(WheelOrder.parse(null), panel.entries());
			assertEquals(Arrays.asList(Tab.values()), preview().view().slices);
		});
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT);
	}

	@Test
	public void reloadReflectsExternalChange() throws Exception
	{
		String s = "combat,skills,quests,clan,account,friends,logout,settings,emotes,music,-inventory,-equipment,-prayer,-magic";
		SwingUtilities.invokeAndWait(() -> {
			panel.reload(s);
			assertEquals(WheelOrder.parse(s), panel.entries());
			assertEquals(List.of(Tab.COMBAT, Tab.SKILLS, Tab.QUESTS, Tab.CLAN, Tab.ACCOUNT, Tab.FRIENDS,
				Tab.LOGOUT, Tab.SETTINGS, Tab.EMOTES, Tab.MUSIC), preview().view().slices);
		});
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}

	@Test
	public void draggingAnUntickedRowShowsMarkerAndSavesOnce() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			panel.reload(WheelOrder.DEFAULT.replace("inventory", "-inventory"));
			JPanel rows = layoutRows();
			Container row = (Container) rows.getComponent(3);
			Container left = (Container) row.getComponent(0);
			Component name = left.getComponent(1);
			Point destination = new Point(rows.getWidth() / 2, rows.getComponent(1).getY() - 1);

			dragTo(rows, name, destination);
			assertEquals(Cursor.MOVE_CURSOR, name.getCursor().getType());
			assertEquals(ColorScheme.BRAND_ORANGE.getRGB(), pixelAt(rows, destination));
			assertFalse(preview().view().slices.contains(Tab.INVENTORY));
			verifyNoMoreInteractions(cm);

			releaseAt(rows, name, destination);
			assertEquals(Cursor.DEFAULT_CURSOR, rows.getCursor().getType());
			assertEquals(new WheelOrder.Entry(Tab.INVENTORY, false), panel.entries().get(1));
		});
		verify(cm).setConfiguration("tabwheel", "order",
			WheelOrder.DEFAULT.replace("combat,skills,quests,inventory", "combat,-inventory,skills,quests"));
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void draggingToTheBottomMovesTheRowToLast() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel rows = layoutRows();
			Component row = rows.getComponent(0);
			Point destination = new Point(rows.getWidth() / 2, rows.getHeight() - 1);
			dragTo(rows, row, destination);
			assertEquals(ColorScheme.BRAND_ORANGE.getRGB(), pixelAt(rows, destination));
			assertEquals(Tab.COMBAT, panel.entries().get(0).tab);
			assertEquals(Tab.COMBAT, preview().view().slices.get(Tab.values().length - 1));
			verifyNoMoreInteractions(cm);
			releaseAt(rows, row, destination);
			assertEquals(Tab.COMBAT, panel.entries().get(Tab.values().length - 1).tab);
			assertEquals(Tab.COMBAT, preview().view().slices.get(Tab.values().length - 1));
		});
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.substring("combat,".length()) + ",combat");
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void dragHoverFollowsEachSlotAndHighlightsTheDroppedTab() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			panel.reload("combat,skills,quests,inventory");
			JPanel rows = layoutRows();
			Component row = rows.getComponent(3);
			Point top = new Point(rows.getWidth() / 2, 0);
			dragTo(rows, row, top);
			assertEquals(Tab.INVENTORY, preview().view().slices.get(0));
			hoverAt(rows, row, new Point(-1, 0));
			assertEquals(Tab.INVENTORY, preview().view().slices.get(3));
			Point second = new Point(rows.getWidth() / 2, rows.getComponent(1).getY());
			hoverAt(rows, row, second);
			assertEquals(Tab.INVENTORY, preview().view().slices.get(1));
			verifyNoMoreInteractions(cm);
			releaseAt(rows, row, second);
			assertEquals(Tab.INVENTORY, preview().view().slices.get(1));
			assertHighlightedOnRight();
		});
	}

	@Test
	public void checkboxAndArrowButtonsDoNotStartADrag() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel rows = layoutRows();
			Container row = (Container) rows.getComponent(3);
			Component checkbox = ((Container) row.getComponent(0)).getComponent(0);
			Container arrows = (Container) row.getComponent(1);
			JButton up = (JButton) arrows.getComponent(0);
			JButton down = (JButton) arrows.getComponent(1);
			assertTrue(up.isFocusable());
			assertTrue(down.isFocusable());

			Point destination = new Point(rows.getWidth() / 2, 0);
			for (Component control : new Component[]{checkbox, up, down})
			{
				dragTo(rows, control, destination);
				assertEquals(Cursor.DEFAULT_CURSOR, rows.getCursor().getType());
				control.dispatchEvent(new MouseEvent(control, MouseEvent.MOUSE_EXITED, 0, InputEvent.BUTTON1_DOWN_MASK,
					-1, -1, 0, false, MouseEvent.NOBUTTON));
				releaseAt(rows, control, destination);
			}
			assertEquals(WheelOrder.parse(null), panel.entries());
			assertEquals(Arrays.asList(Tab.values()), preview().view().slices);
		});
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void draggingInPlaceDoesNotWrite() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel rows = layoutRows();
			Component row = rows.getComponent(3);
			Point destination = new Point(rows.getWidth() / 2, row.getY() + row.getHeight() - 1);
			dragTo(rows, row, destination);
			releaseAt(rows, row, destination);
			assertEquals(WheelOrder.parse(null), panel.entries());
		});
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void releasingOutsideTheListCancels() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel rows = layoutRows();
			Component row = rows.getComponent(3);
			Point destination = new Point(rows.getWidth() / 2, 0);
			dragTo(rows, row, destination);
			releaseAt(rows, row, new Point(-1, 0));
			assertEquals(Cursor.DEFAULT_CURSOR, rows.getCursor().getType());
			assertNotEquals(ColorScheme.BRAND_ORANGE.getRGB(), pixelAt(rows, destination));
			assertEquals(WheelOrder.parse(null), panel.entries());
		});
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void escapeClearsTheDragAndIgnoresTheRelease() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			JPanel rows = layoutRows();
			Component row = rows.getComponent(3);
			Point destination = new Point(rows.getWidth() / 2, rows.getHeight() - 1);
			dragTo(rows, row, destination);
			KeyEvent escape = new KeyEvent(panel, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ESCAPE, '\u001b');
			assertTrue(panel.cancelOnEscape(escape));
			assertTrue(escape.isConsumed());
			assertEquals(Cursor.DEFAULT_CURSOR, rows.getCursor().getType());
			assertNotEquals(ColorScheme.BRAND_ORANGE.getRGB(), pixelAt(rows, destination));
			releaseAt(rows, row, destination);
			assertEquals(WheelOrder.parse(null), panel.entries());
			assertEquals(Arrays.asList(Tab.values()), preview().view().slices);
		});
		verifyNoMoreInteractions(cm);
	}

	@Test
	public void escapeWithoutADragIsLeftForTheGame() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			KeyEvent escape = new KeyEvent(panel, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ESCAPE, '\u001b');
			assertFalse(panel.cancelOnEscape(escape));
			assertFalse(escape.isConsumed());
		});
	}

	@Test
	public void previewHasTheControllersOrderAcrossProfiles() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			wheel.onClientTick();
			assertOrderMatches(WheelOrder.DEFAULT, Arrays.asList(Tab.values()));
			assertOrderMatches("music,-skills,inventory,combat,inventory", List.of(Tab.MUSIC, Tab.INVENTORY, Tab.COMBAT));
			assertOrderMatches("quests,-music", List.of(Tab.QUESTS));
			assertOrderMatches("-music,-skills", List.of());
		});
	}

	private void assertOrderMatches(String nextOrder, List<Tab> expected)
	{
		order = nextOrder;
		panel.reload(order);
		wheel.reload();
		wheel.begin(100, 100);
		now += 150;
		assertEquals(expected, preview().view().slices);
		WheelView view = wheel.view();
		assertEquals(expected, view == null ? List.of() : view.slices);
		wheel.cancel();
	}

	@Test
	public void overlayAndPreviewPaintIdenticalPixelsAtTheSameScale() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			wheel.onClientTick();
			order = "magic,clan,-combat,inventory,settings,skills";
			wheel.reload();
			panel.reload(order);
			layoutRows();
			WheelPreview preview = preview();
			assertEquals(0, preview.getMouseListeners().length);
			assertEquals(0, preview.getMouseMotionListeners().length);
			assertFalse(preview.isFocusable());
			assertTrue(preview.getHeight() > 0);
			assertTrue(preview.getY() >= actions().getHeight());
			for (int size : new int[]{100, 120})
			{
				wheelSize = size;
				int radius = (int) Math.round(WheelController.POINTER_RADIUS * size / 100.0);
				int width = 2 * (radius + 4);
				preview.setSize(width, width);
				wheel.begin(width / 2, width / 2);
				now += 150;
				WheelOverlay overlay = new WheelOverlay(wheel, config, TabWheelPanelTest::icon, () -> null);
				BufferedImage overlayImage = new BufferedImage(width, width, BufferedImage.TYPE_INT_ARGB);
				Graphics2D graphics = overlayImage.createGraphics();
				overlay.render(graphics);
				graphics.dispose();
				int[] pixels = overlayImage.getRGB(0, 0, width, width, null, 0, width);
				assertTrue(Arrays.stream(pixels).anyMatch(pixel -> pixel != 0));
				assertArrayEquals(pixels, paint(preview).getRGB(0, 0, width, width, null, 0, width));
				wheel.cancel();
			}
		});
	}

	@Test
	public void movedTabHighlightFadesOverOneSecond() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> {
			long[] nanos = {0};
			WheelPreview preview = new WheelPreview(wheel, config, TabWheelPanelTest::icon, () -> nanos[0]);
			preview.setSize(164, 164);
			preview.showOrder(WheelOrder.parse("skills,combat,quests,inventory"));
			Point right = new Point(121, 82);
			int normal = pixelAt(preview, right);
			preview.highlight(Tab.COMBAT);
			try
			{
				int fullBlue = pixelAt(preview, right) & 0xff;
				nanos[0] = 500_000_000L;
				int halfBlue = pixelAt(preview, right) & 0xff;
				assertTrue(fullBlue > halfBlue && halfBlue > (normal & 0xff));
				nanos[0] = 1_000_000_000L;
				assertEquals(normal, pixelAt(preview, right));
			}
			finally
			{
				preview.clearHighlight();
			}
		});
	}

	private void assertHighlightedOnRight()
	{
		WheelPreview preview = preview();
		BufferedImage image = paint(preview);
		int x = image.getWidth() / 2;
		int y = image.getHeight() / 2;
		int offset = preview.view().radius / 2;
		assertTrue((image.getRGB(x + offset, y) & 0xff) > (image.getRGB(x - offset, y) & 0xff) + 15);
	}

	private static BufferedImage icon(Tab tab)
	{
		BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setColor(Color.getHSBColor(tab.ordinal() / (float) Tab.values().length, 1f, 1f));
		graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
		graphics.dispose();
		return image;
	}

	private Container footer()
	{
		return (Container) ((BorderLayout) panel.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
	}

	private WheelPreview preview()
	{
		return (WheelPreview) ((BorderLayout) footer().getLayout()).getLayoutComponent(BorderLayout.CENTER);
	}

	private Container actions()
	{
		return (Container) ((BorderLayout) footer().getLayout()).getLayoutComponent(BorderLayout.NORTH);
	}

	private static Container arrows(JPanel rows, int index)
	{
		return (Container) ((Container) rows.getComponent(index)).getComponent(1);
	}

	private JPanel layoutRows()
	{
		JPanel wrapper = panel.getWrappedPanel();
		Dimension size = panel.getPreferredSize();
		wrapper.setSize(size.width + 24, size.height + 20);
		layout(wrapper);
		return (JPanel) ((BorderLayout) panel.getLayout()).getLayoutComponent(BorderLayout.CENTER);
	}

	private static void layout(Container container)
	{
		container.doLayout();
		for (Component child : container.getComponents())
		{
			if (child instanceof Container)
			{
				layout((Container) child);
			}
		}
	}

	private static void dragTo(JPanel rows, Component source, Point destination)
	{
		source.dispatchEvent(new MouseEvent(source, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK,
			source.getWidth() / 2, source.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
		hoverAt(rows, source, destination);
	}

	private static void hoverAt(JPanel rows, Component source, Point destination)
	{
		Point relative = SwingUtilities.convertPoint(rows, destination, source);
		source.dispatchEvent(new MouseEvent(source, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK,
			relative.x, relative.y, 0, false, MouseEvent.NOBUTTON));
	}

	private static void releaseAt(JPanel rows, Component source, Point destination)
	{
		Point relative = SwingUtilities.convertPoint(rows, destination, source);
		source.dispatchEvent(new MouseEvent(source, MouseEvent.MOUSE_RELEASED, 0, 0,
			relative.x, relative.y, 1, false, MouseEvent.BUTTON1));
	}

	private static int pixelAt(Component component, Point point)
	{
		return paint(component).getRGB(point.x, point.y);
	}

	private static BufferedImage paint(Component component)
	{
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		component.paint(g);
		g.dispose();
		return image;
	}
}
