package com.tabwheel;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongSupplier;
import javax.swing.JComponent;
import javax.swing.Timer;

/** Read-only wheel for the side panel. All state and painting stay on the EDT. */
final class WheelPreview extends JComponent
{
	private static final int MARGIN = 4;
	private static final long FADE_NANOS = 1_000_000_000L;

	private final WheelPainter painter = new WheelPainter();
	private final WheelController controller;
	private final TabWheelConfig config;
	private final Function<Tab, BufferedImage> icons;
	private final LongSupplier clock;
	private final Timer fadeTimer;
	private List<Tab> tabs = Collections.emptyList();
	private Tab moved;
	private long movedAt;

	WheelPreview(WheelController controller, TabWheelConfig config, Function<Tab, BufferedImage> icons, LongSupplier clock)
	{
		this.controller = controller;
		this.config = config;
		this.icons = icons;
		this.clock = clock;
		setFocusable(false);
		fadeTimer = new Timer(33, e -> {
			if (highlightStrength() == 0f)
			{
				clearHighlight();
			}
			else
			{
				repaint();
			}
		});
	}

	void showOrder(List<WheelOrder.Entry> entries)
	{
		tabs = WheelOrder.enabled(entries);
		repaint();
	}

	void highlight(Tab tab)
	{
		moved = tab;
		movedAt = clock.getAsLong();
		fadeTimer.restart();
		repaint();
	}

	void clearHighlight()
	{
		moved = null;
		fadeTimer.stop();
		repaint();
	}

	private float highlightStrength()
	{
		return moved == null ? 0f : Math.max(0f, 1f - (clock.getAsLong() - movedAt) / (float) FADE_NANOS);
	}

	WheelView view()
	{
		int radius = Math.min(getWidth(), getHeight()) / 2 - MARGIN;
		return controller.previewView(getWidth() / 2, getHeight() / 2, radius, tabs);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		super.paintComponent(graphics);
		WheelView view = view();
		painter.paint((Graphics2D) graphics, view, view.radius / WheelPainter.OUTER, config.opacity() / 100f,
			config.highlight(), icons, null, moved, highlightStrength());
	}
}
