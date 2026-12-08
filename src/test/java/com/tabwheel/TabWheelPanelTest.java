package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import java.awt.BorderLayout;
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
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class TabWheelPanelTest
{
	private ConfigManager cm;
	private TabWheelPanel panel;

	@Before
	public void setUp() throws Exception
	{
		cm = mock(ConfigManager.class);
		SwingUtilities.invokeAndWait(() -> panel = new TabWheelPanel(cm, t -> null, () -> { }));
	}

	@After
	public void tearDown() throws Exception
	{
		SwingUtilities.invokeAndWait(panel::onDeactivate);
	}

	@Test
	public void toggleWritesOrder()
	{
		panel.toggle(Tab.INVENTORY);
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.replace("inventory", "-inventory"));
		assertEquals(new WheelOrder.Entry(Tab.INVENTORY, false), panel.entries().get(3));
	}

	@Test
	public void moveUpAtTopIsNoop()
	{
		panel.moveUp(Tab.COMBAT);
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
		assertEquals(Tab.COMBAT, panel.entries().get(0).tab);
	}

	@Test
	public void moveDownAtBottomIsNoop()
	{
		panel.moveDown(Tab.MUSIC);
		verify(cm, never()).setConfiguration(anyString(), anyString(), anyString());
	}

	@Test
	public void moveDownSwaps()
	{
		panel.moveDown(Tab.COMBAT);
		assertEquals(Tab.SKILLS, panel.entries().get(0).tab);
		assertEquals(Tab.COMBAT, panel.entries().get(1).tab);
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.replace("combat,skills", "skills,combat"));
	}

	@Test
	public void moveUpSwaps()
	{
		panel.moveUp(Tab.MUSIC);
		assertEquals(Tab.MUSIC, panel.entries().get(12).tab);
		assertEquals(Tab.EMOTES, panel.entries().get(13).tab);
	}

	@Test
	public void resetRestoresDefault()
	{
		panel.reload("music,-combat");
		panel.reset();
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT);
		assertEquals(WheelOrder.parse(null), panel.entries());
	}

	@Test
	public void reloadReflectsExternalChange()
	{
		String s = "combat,skills,quests,clan,account,friends,logout,settings,emotes,music,-inventory,-equipment,-prayer,-magic";
		panel.reload(s);
		assertEquals(WheelOrder.parse(s), panel.entries());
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
			releaseAt(rows, row, destination);
			assertEquals(Tab.COMBAT, panel.entries().get(Tab.values().length - 1).tab);
		});
		verify(cm).setConfiguration("tabwheel", "order", WheelOrder.DEFAULT.substring("combat,".length()) + ",combat");
		verifyNoMoreInteractions(cm);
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

	private static int pixelAt(JPanel rows, Point point)
	{
		BufferedImage image = new BufferedImage(rows.getWidth(), rows.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		rows.paint(g);
		g.dispose();
		return image.getRGB(point.x, point.y);
	}
}
