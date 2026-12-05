package com.tabwheel;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;

/**
 * Side panel to choose which tabs are on the wheel and in what order: one row per tab (tick box, game icon,
 * name, up/down). Ticked rows are on the wheel, clockwise from the top in list order. Every change writes the one
 * config string ({@link WheelOrder}). Swing thread.
 */
public final class TabWheelPanel extends PluginPanel
{
	private final ConfigManager configManager;
	private final Function<Tab, BufferedImage> icons;
	private final List<WheelOrder.Entry> entries = new ArrayList<>();
	private final JPanel rows = new JPanel(new GridLayout(0, 1, 0, 2));

	public TabWheelPanel(ConfigManager configManager, Function<Tab, BufferedImage> icons)
	{
		this.configManager = configManager;
		this.icons = icons;
		setLayout(new BorderLayout(0, 6));
		setBorder(new EmptyBorder(8, 8, 8, 8));

		JLabel title = new JLabel("<html><b>Tab Wheel</b><br>Ticked tabs are on the wheel, clockwise from the top.</html>");
		title.setForeground(Color.WHITE);
		add(title, BorderLayout.NORTH);
		add(rows, BorderLayout.CENTER);

		JButton reset = new JButton("Reset to all tabs");
		reset.addActionListener(e -> reset());
		add(reset, BorderLayout.SOUTH);

		reload(WheelOrder.DEFAULT);
	}

	/** Shows this order string (config changed elsewhere); writes nothing. */
	public void reload(String order)
	{
		entries.clear();
		entries.addAll(WheelOrder.parse(order));
		rebuild();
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
		if (i > 0)
		{
			swap(i, i - 1);
		}
	}

	public void moveDown(Tab t)
	{
		int i = indexOf(t);
		if (i < entries.size() - 1)
		{
			swap(i, i + 1);
		}
	}

	public void reset()
	{
		entries.clear();
		entries.addAll(WheelOrder.parse(null));
		save();
	}

	private void swap(int a, int b)
	{
		WheelOrder.Entry x = entries.get(a);
		entries.set(a, entries.get(b));
		entries.set(b, x);
		save();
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
		rows.removeAll();
		for (int i = 0; i < entries.size(); i++)
		{
			rows.add(row(entries.get(i), i == 0, i == entries.size() - 1));
		}
		rows.revalidate();
		rows.repaint();
	}

	private JPanel row(WheelOrder.Entry e, boolean first, boolean last)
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
		BufferedImage img = icons.apply(e.tab);
		if (img != null)
		{
			int h = 18;
			int w = Math.max(1, img.getWidth() * h / Math.max(1, img.getHeight()));
			name.setIcon(new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH)));
		}

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
		left.setOpaque(false);
		left.add(box);
		left.add(name);

		JButton up = arrow("▲", "Move up", !first);
		up.addActionListener(a -> moveUp(e.tab));
		JButton down = arrow("▼", "Move down", !last);
		down.addActionListener(a -> moveDown(e.tab));
		JPanel arrows = new JPanel(new GridLayout(1, 2, 2, 0));
		arrows.setOpaque(false);
		arrows.add(up);
		arrows.add(down);

		row.add(left, BorderLayout.CENTER);
		row.add(arrows, BorderLayout.EAST);
		return row;
	}

	private static JButton arrow(String text, String tip, boolean enabled)
	{
		JButton b = new JButton(text);
		b.setToolTipText(tip);
		b.setEnabled(enabled);
		b.setFocusable(false);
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
