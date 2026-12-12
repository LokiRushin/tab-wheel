package com.tabwheel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetPositionMode;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseListener;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Folds the native chat controls and draws a button in their row. Widget changes run on the client thread. */
final class ChatFold extends Overlay
{
	private static final int EDGE = 2;
	private static final int[] FILTERS = {
		InterfaceID.Chatbox.CHAT_ALL,
		InterfaceID.Chatbox.CHAT_GAME,
		InterfaceID.Chatbox.CHAT_PUBLIC,
		InterfaceID.Chatbox.CHAT_PRIVATE,
		InterfaceID.Chatbox.CHAT_FRIENDSCHAT,
		InterfaceID.Chatbox.CHAT_CLAN,
		InterfaceID.Chatbox.CHAT_TRADE
	};

	private final Client client;
	private final GameTabs gameTabs;
	private final Consumer<Boolean> rememberFolded;
	private final Map<Integer, Shift> shifts = new HashMap<>();
	private Widget hiddenRow;
	private volatile boolean enabled;
	private volatile boolean folded;
	private volatile Rectangle button;
	private static final int ART_PAD = 2;
	private final BufferedImage[] arts = new BufferedImage[4]; // by folded/hover, client thread
	private int artWidth = -1;
	private int artHeight = -1;
	private int artBuilds;

	private final MouseListener mouse = new MouseAdapter()
	{
		private boolean pressed;

		@Override
		public MouseEvent mousePressed(MouseEvent e)
		{
			if (e.getButton() == MouseEvent.BUTTON1)
			{
				// an open right-click menu drawn over the button gets the click
				pressed = !client.isMenuOpen() && inside(e);
				if (pressed)
				{
					e.consume();
					folded = !folded;
					rememberFolded.accept(folded);
				}
			}
			return e;
		}

		@Override
		public MouseEvent mouseReleased(MouseEvent e)
		{
			consumeFollowup(e);
			return e;
		}

		@Override
		public MouseEvent mouseClicked(MouseEvent e)
		{
			if (e.getButton() == MouseEvent.BUTTON1)
			{
				consumeFollowup(e);
				pressed = false;
			}
			return e;
		}

		private void consumeFollowup(MouseEvent e)
		{
			if (pressed && e.getButton() == MouseEvent.BUTTON1 && inside(e))
			{
				e.consume();
			}
		}
	};

	ChatFold(Client client, GameTabs gameTabs, Consumer<Boolean> rememberFolded)
	{
		this.client = client;
		this.gameTabs = gameTabs;
		this.rememberFolded = rememberFolded;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setPriority(0.9f);
	}

	MouseListener mouseListener()
	{
		return mouse;
	}

	void setEnabled(boolean enabled)
	{
		this.enabled = enabled;
		if (!enabled)
		{
			button = null;
		}
	}

	void setFolded(boolean folded)
	{
		this.folded = folded;
	}

	/** Effective UI state on the client thread. The preference is kept separately in config. */
	String reportState()
	{
		if (!enabled)
		{
			return "disabled";
		}
		if (button == null)
		{
			return "unavailable";
		}
		return hiddenRow != null && hiddenRow == client.getWidget(InterfaceID.Chatbox.CONTROLS) && hiddenRow.isSelfHidden()
			? "folded" : "expanded";
	}

	private boolean inside(MouseEvent e)
	{
		Rectangle bounds = button;
		return enabled && bounds != null && bounds.contains(e.getX(), e.getY());
	}

	void apply()
	{
		if (!enabled || !GameTabs.inGame(client.getGameState()) || !gameTabs.hideableLayout())
		{
			restore();
			return;
		}

		Widget row = client.getWidget(InterfaceID.Chatbox.CONTROLS);
		if (hiddenRow != row)
		{
			hiddenRow = null;
		}
		Widget parent = row == null ? null : row.getParent();
		if (parent == null || parent.isHidden() || (row.isSelfHidden() && hiddenRow == null) || row.getHeight() < 14)
		{
			restore();
			return;
		}

		Rectangle area = parent.getBounds();
		int height = row.getHeight();
		int size = Math.max(14, Math.min(22, height - 2));
		Rectangle bounds = new Rectangle(area.x + EDGE, area.y + row.getRelativeY() + (height - size) / 2, size, size);
		if (!area.contains(bounds))
		{
			restore();
			return;
		}

		if (folded)
		{
			restoreShifts();
			if (!row.isSelfHidden())
			{
				row.setHidden(true);
				hiddenRow = row;
			}
		}
		else
		{
			showRow();
			makeSpace(Math.max(0, size + 2 * EDGE - row.getRelativeX()));
		}
		button = bounds;
	}

	/** Give All the full offset, then take it out of the gaps so Report stays at the right edge. */
	private void makeSpace(int space)
	{
		if (space == 0)
		{
			restoreShifts();
			return;
		}
		for (int i = 0; i < FILTERS.length; i++)
		{
			int id = FILTERS[i];
			Widget widget = client.getWidget(id);
			Shift previous = shifts.get(id);
			if (widget == null)
			{
				shifts.remove(id);
				continue;
			}
			int mode = widget.getXPositionMode();
			if (mode != WidgetPositionMode.ABSOLUTE_LEFT && mode != WidgetPositionMode.ABSOLUTE_RIGHT)
			{
				if (previous != null)
				{
					previous.restore(widget);
					shifts.remove(id);
				}
				continue;
			}
			int x = widget.getOriginalX();
			int original = previous != null && previous.matches(widget, x) ? previous.original : x;
			int offset = space - i * space / FILTERS.length;
			int shifted = original + (mode == WidgetPositionMode.ABSOLUTE_LEFT ? offset : -offset);
			if (x != shifted)
			{
				widget.setOriginalX(shifted);
				widget.revalidate();
				shifts.put(id, new Shift(widget, original, shifted));
			}
		}
	}

	private void restoreShifts()
	{
		for (Map.Entry<Integer, Shift> entry : shifts.entrySet())
		{
			entry.getValue().restore(client.getWidget(entry.getKey()));
		}
		shifts.clear();
	}

	private void showRow()
	{
		if (hiddenRow != null && hiddenRow == client.getWidget(InterfaceID.Chatbox.CONTROLS) && hiddenRow.isSelfHidden())
		{
			hiddenRow.setHidden(false);
		}
		hiddenRow = null;
	}

	void restore()
	{
		button = null;
		restoreShifts();
		showRow();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Rectangle bounds = button;
		if (enabled && bounds != null)
		{
			Point mousePosition = client.getMouseCanvasPosition();
			boolean hover = mousePosition != null && bounds.contains(mousePosition.getX(), mousePosition.getY());
			graphics.drawImage(art(bounds.width, bounds.height, folded, hover), bounds.x - ART_PAD, bounds.y - ART_PAD, null);
		}
		return null;
	}

	/** The button drawn once per size and state (client thread); the outline reaches a pixel past the bounds. */
	private BufferedImage art(int width, int height, boolean folded, boolean hover)
	{
		if (width != artWidth || height != artHeight)
		{
			Arrays.fill(arts, null);
			artWidth = width;
			artHeight = height;
		}
		int slot = (folded ? 2 : 0) + (hover ? 1 : 0);
		BufferedImage img = arts[slot];
		if (img == null)
		{
			img = new BufferedImage(width + 2 * ART_PAD, height + 2 * ART_PAD, BufferedImage.TYPE_INT_ARGB_PRE);
			Graphics2D g = img.createGraphics();
			try
			{
				drawButton(g, new Rectangle(ART_PAD, ART_PAD, width, height), hover, folded);
			}
			finally
			{
				g.dispose();
			}
			arts[slot] = img;
			artBuilds++;
		}
		return img;
	}

	/** How many button images were drawn (tests). */
	int artBuilds()
	{
		return artBuilds;
	}

	static void drawButton(Graphics2D g, Rectangle b, boolean hover, boolean folded)
	{
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		RoundRectangle2D background = new RoundRectangle2D.Float(b.x, b.y, b.width, b.height, 6, 6);
		g.setColor(new Color(10, 8, 16, hover ? 210 : 150));
		g.fill(background);
		g.setColor(hover ? new Color(168, 110, 255) : new Color(200, 190, 220, 200));
		g.setStroke(new BasicStroke(1f));
		g.draw(background);

		g.setColor(hover ? Color.WHITE : new Color(225, 215, 245));
		g.setStroke(new BasicStroke(Math.max(1.5f, b.height / 10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		float cx = b.x + b.width / 2f;
		float cy = b.y + b.height / 2f;
		float size = b.width * 0.26f;
		if (folded)
		{
			for (int i = -1; i <= 1; i++)
			{
				float y = cy + i * size * 0.8f;
				g.draw(new Line2D.Float(cx - size, y, cx + size, y));
			}
		}
		else
		{
			Path2D arrow = new Path2D.Float();
			arrow.moveTo(cx + size * 0.45f, cy - size);
			arrow.lineTo(cx - size * 0.55f, cy);
			arrow.lineTo(cx + size * 0.45f, cy + size);
			g.draw(arrow);
		}
	}

	private static final class Shift
	{
		final Widget widget;
		final int original;
		final int shifted;

		Shift(Widget widget, int original, int shifted)
		{
			this.widget = widget;
			this.original = original;
			this.shifted = shifted;
		}

		boolean matches(Widget current, int x)
		{
			return widget == current && shifted == x;
		}

		void restore(Widget current)
		{
			if (widget == current && current.getOriginalX() == shifted)
			{
				current.setOriginalX(original);
				current.revalidate();
			}
		}
	}
}
