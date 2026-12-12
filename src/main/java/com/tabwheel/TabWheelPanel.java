package com.tabwheel;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

/**
 * Side panel to choose which tabs are on the wheel and in what order: one row per tab (tick box, game icon,
 * name, up/down). Drag a row or use its arrows to change the order. Ticked rows are on the wheel, clockwise from the
 * top in list order. Every change writes the one config string ({@link WheelOrder}). Swing thread.
 */
public final class TabWheelPanel extends PluginPanel
{
	private static final int ROW_GAP = 2;
	private static final int DROP_LINE_HEIGHT = 3;
	private static final int PADDING = 8;

	private final ConfigManager configManager;
	private final Function<Tab, BufferedImage> icons;
	private final Map<Tab, BufferedImage> fallbackIcons = new EnumMap<>(Tab.class);
	private final Map<Tab, JLabel> names = new EnumMap<>(Tab.class);
	private final WheelPreview preview;
	private List<WheelOrder.Entry> entries = new ArrayList<>();
	private int dragFrom = -1;
	private int dropSlot = -1;
	/** True once a drag has moved: Escape (from the game's KeyManager or the panel's own key binding) cancels it. */
	private boolean dragging;
	private final JPanel rows = new JPanel(new GridLayout(0, 1, 0, ROW_GAP))
	{
		@Override
		protected void paintChildren(Graphics g)
		{
			super.paintChildren(g);
			if (dropSlot < 0)
			{
				return;
			}

			int y = getHeight() - DROP_LINE_HEIGHT;
			if (dropSlot < getComponentCount())
			{
				y = Math.max(0, getComponent(dropSlot).getY() - (ROW_GAP + DROP_LINE_HEIGHT) / 2);
			}
			g.setColor(ColorScheme.BRAND_ORANGE);
			g.fillRect(0, y, getWidth(), DROP_LINE_HEIGHT);
		}
	};

	private final WheelController controller;

	public TabWheelPanel(ConfigManager configManager, TabWheelConfig config, WheelController controller,
		Function<Tab, BufferedImage> icons, Runnable copyBugReport)
	{
		this.configManager = configManager;
		this.icons = icons;
		this.controller = controller;
		preview = new WheelPreview(controller, config, this::tabIcon, System::nanoTime);
		setLayout(new BorderLayout(0, 6));
		setBorder(new EmptyBorder(PADDING, PADDING, PADDING, PADDING));
		preview.setPreferredSize(new Dimension(0, PANEL_WIDTH - 2 * PADDING));

		JLabel title = new JLabel("<html><b>Tab Wheel</b><br>Ticked tabs are on the wheel, clockwise from the top.</html>");
		title.setForeground(Color.WHITE);
		add(title, BorderLayout.NORTH);
		add(rows, BorderLayout.CENTER);

		JButton reset = new JButton("Reset to all tabs");
		reset.addActionListener(e -> reset());
		JButton report = new JButton("Copy bug report");
		report.addActionListener(e -> copyBugReport.run());
		JPanel actions = new JPanel(new GridLayout(0, 1, 0, 4));
		actions.setOpaque(false);
		actions.add(reset);
		actions.add(report);
		JPanel footer = new JPanel(new BorderLayout(0, 4));
		footer.setOpaque(false);
		footer.add(actions, BorderLayout.NORTH);
		footer.add(preview, BorderLayout.CENTER);
		add(footer, BorderLayout.SOUTH);

		reload(config.order());
	}

	/** Shows this order string (config changed elsewhere); writes nothing. */
	public void reload(String order)
	{
		List<WheelOrder.Entry> loaded = WheelOrder.parse(order);
		if (!entries.equals(loaded))
		{
			entries = new ArrayList<>(loaded);
			preview.clearHighlight();
			rebuild();
		}
	}

	public List<WheelOrder.Entry> entries()
	{
		return new ArrayList<>(entries);
	}

	public void toggle(Tab t)
	{
		int i = indexOf(t);
		WheelOrder.Entry e = entries.get(i);
		entries.set(i, new WheelOrder.Entry(t, !e.on));
		save();
	}

	public void moveUp(Tab t)
	{
		int i = indexOf(t);
		moveEntry(i, i - 1);
	}

	public void moveDown(Tab t)
	{
		int i = indexOf(t);
		moveEntry(i, i + 1);
	}

	public void reset()
	{
		entries.clear();
		entries.addAll(WheelOrder.parse(null));
		preview.clearHighlight();
		save();
	}

	private void moveEntry(int from, int to)
	{
		List<WheelOrder.Entry> reordered = WheelOrder.move(entries, from, to);
		if (reordered != entries)
		{
			WheelOrder.Entry moved = entries.get(from);
			entries = reordered;
			save();
			if (moved.on)
			{
				preview.highlight(moved.tab);
			}
			else
			{
				preview.clearHighlight();
			}
		}
	}

	private int indexOf(Tab t)
	{
		for (int i = 0; i < entries.size(); i++)
		{
			if (entries.get(i).tab == t)
			{
				return i;
			}
		}
		throw new IllegalStateException("tab missing from the order: " + t);
	}

	private void save()
	{
		configManager.setConfiguration(TabWheelConfig.GROUP, "order", WheelOrder.format(entries));
		rebuild();
	}

	private void rebuild()
	{
		cancelDrag();
		rows.removeAll();
		names.clear();
		for (int i = 0; i < entries.size(); i++)
		{
			rows.add(row(entries.get(i), i));
		}
		rows.revalidate();
		rows.repaint();
		preview.showOrder(entries);
	}

	void refreshIcons()
	{
		names.forEach(this::updateRowIcon);
		refreshPreview();
	}

	void refreshPreview()
	{
		preview.repaint();
	}

	private void updateRowIcon(Tab tab, JLabel name)
	{
		BufferedImage img = tabIcon(tab);
		int h = 18;
		int w = Math.max(1, img.getWidth() * h / img.getHeight());
		name.setIcon(new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH)));
	}

	private BufferedImage tabIcon(Tab tab)
	{
		BufferedImage icon = icons.apply(tab);
		return icon != null ? icon : fallbackIcons.computeIfAbsent(tab, TabWheelPanel::placeholderIcon);
	}

	/** Used while the game's sprite archive is still loading. */
	private static BufferedImage placeholderIcon(Tab tab)
	{
		BufferedImage icon = new BufferedImage(22, 18, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icon.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
			g.setColor(Color.WHITE);
			String text = tab.label().substring(0, 2).toUpperCase(Locale.ROOT);
			FontMetrics fm = g.getFontMetrics();
			g.drawString(text, (icon.getWidth() - fm.stringWidth(text)) / 2,
				(icon.getHeight() + fm.getAscent() - fm.getDescent()) / 2);
		}
		finally
		{
			g.dispose();
		}
		return icon;
	}

	private JPanel row(WheelOrder.Entry e, int index)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 2));

		JCheckBox box = new JCheckBox();
		box.setSelected(e.on);
		box.setOpaque(false);
		box.setToolTipText(e.on ? "On the wheel" : "Not on the wheel");
		box.addActionListener(a -> toggle(e.tab));

		JLabel name = new JLabel(e.tab.label());
		name.setForeground(e.on ? Color.WHITE : Color.GRAY);
		names.put(e.tab, name);
		updateRowIcon(e.tab, name);

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		left.setOpaque(false);
		left.add(box);
		left.add(name);

		JButton up = arrow("▲", "Move up", index > 0);
		up.getAccessibleContext().setAccessibleName("Move " + e.tab.label() + " up");
		up.addActionListener(a -> moveUp(e.tab));
		JButton down = arrow("▼", "Move down", index < entries.size() - 1);
		down.getAccessibleContext().setAccessibleName("Move " + e.tab.label() + " down");
		down.addActionListener(a -> moveDown(e.tab));
		JPanel arrows = new JPanel(new GridLayout(1, 2, 2, 0));
		arrows.setOpaque(false);
		arrows.add(up);
		arrows.add(down);

		row.add(left, BorderLayout.CENTER);
		row.add(arrows, BorderLayout.EAST);
		MouseAdapter drag = rowDrag(index);
		for (Component target : new Component[]{row, left, name, arrows})
		{
			target.addMouseListener(drag);
			target.addMouseMotionListener(drag);
		}
		return row;
	}

	private MouseAdapter rowDrag(int index)
	{
		return new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				if (dragFrom < 0 && SwingUtilities.isLeftMouseButton(e))
				{
					dragFrom = index;
				}
			}

			@Override
			public void mouseDragged(MouseEvent e)
			{
				if (dragFrom != index)
				{
					return;
				}
				if (!dragging)
				{
					dragging = true;
					rows.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
				}
				int slot = dropSlotAt(e);
				if (dropSlot != slot)
				{
					dropSlot = slot;
					rows.repaint();
					preview.showOrder(WheelOrder.move(entries, index, dropIndex(index, slot)));
				}
			}

			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (dragFrom != index || !SwingUtilities.isLeftMouseButton(e))
				{
					return;
				}
				int slot = dragging ? dropSlotAt(e) : -1;
				cancelDrag();
				if (slot >= 0)
				{
					moveEntry(index, dropIndex(index, slot));
				}
			}
		};
	}

	private static int dropIndex(int from, int slot)
	{
		// Removing the source shifts each later insertion slot up by one.
		return slot > from ? slot - 1 : slot;
	}

	private int dropSlotAt(MouseEvent e)
	{
		Point point = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), rows);
		if (!rows.getVisibleRect().contains(point))
		{
			return -1;
		}

		int slot = 0;
		for (Component row : rows.getComponents())
		{
			if (point.y < row.getY() + row.getHeight() / 2)
			{
				break;
			}
			slot++;
		}
		return slot;
	}

	/**
	 * Escape during a drag cancels it. Called on the AWT thread by the plugin's KeyManager listener (the game canvas
	 * usually owns keyboard focus) and by the panel's own Escape binding.
	 */
	public boolean cancelOnEscape(KeyEvent e)
	{
		if (!dragging)
		{
			return false;
		}
		if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ESCAPE)
		{
			cancelDrag();
			e.consume();
			return true;
		}
		return false;
	}

	private void cancelDrag()
	{
		dragFrom = -1;
		dropSlot = -1;
		if (dragging)
		{
			dragging = false;
			rows.setCursor(null);
			rows.repaint();
			preview.showOrder(entries);
		}
	}

	/** Shown: the controller keeps the preview's game state and the icons current while this is up. */
	@Override
	public void onActivate()
	{
		controller.setPanelShowing(true);
	}

	@Override
	public void onDeactivate()
	{
		controller.setPanelShowing(false);
		cancelDrag();
		preview.clearHighlight();
	}

	@Override
	public void removeNotify()
	{
		onDeactivate();
		super.removeNotify();
	}

	private static JButton arrow(String text, String tip, boolean enabled)
	{
		JButton b = new JButton(text);
		b.setToolTipText(tip);
		b.setEnabled(enabled);
		b.setMargin(new java.awt.Insets(0, 2, 0, 2));
		b.setPreferredSize(new Dimension(24, 20));
		return b;
	}

	/** The side-bar button's icon: a small purple ring, drawn here (no resource files). */
	static BufferedImage ringIcon()
	{
		BufferedImage b = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = b.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setStroke(new BasicStroke(3f));
		g.setColor(new Color(0x8049cf));
		g.drawOval(2, 2, 12, 12);
		g.setColor(new Color(0xcc9aff));
		g.drawArc(2, 2, 12, 12, 60, 60);
		g.dispose();
		return b;
	}
}
