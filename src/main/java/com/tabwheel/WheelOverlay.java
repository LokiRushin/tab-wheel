package com.tabwheel;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.function.Function;
import java.util.function.Supplier;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Paints the controller's current view above the game's widgets (client thread). */
final class WheelOverlay extends Overlay
{
	private final WheelController controller;
	private final TabWheelConfig config;
	private final Function<Tab, BufferedImage> icons;
	private final Supplier<Font> font;
	private final WheelPainter painter = new WheelPainter();

	WheelOverlay(WheelController controller, TabWheelConfig config, Function<Tab, BufferedImage> icons, Supplier<Font> font)
	{
		this.controller = controller;
		this.config = config;
		this.icons = icons;
		this.font = font;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setPriority(PRIORITY_HIGH);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		WheelView v = controller.view();
		if (v != null)
		{
			painter.paint(g, v, v.radius / WheelPainter.OUTER, config.opacity() / 100f, config.highlight(), icons, font.get());
		}
		return null;
	}
}
