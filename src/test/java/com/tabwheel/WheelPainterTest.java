package com.tabwheel;

import static org.junit.Assert.assertTrue;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class WheelPainterTest
{
	private static final Color PURPLE = new Color(0x8049cf);
	private final WheelPainter painter = new WheelPainter();

	private static BufferedImage icon(Tab t)
	{
		BufferedImage b = new BufferedImage(25, 25, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = b.createGraphics();
		g.setColor(Color.ORANGE);
		g.fillOval(3, 3, 19, 19);
		g.dispose();
		return b;
	}

	private BufferedImage paint(int n, int hover, boolean[] usable, boolean icons)
	{
		List<Tab> slices = new ArrayList<>(Arrays.asList(Tab.values()).subList(0, n));
		if (usable == null)
		{
			usable = new boolean[n];
			Arrays.fill(usable, true);
		}
		WheelView v = new WheelView(150, 150, 78, slices, usable, hover, null);
		BufferedImage img = new BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		painter.paint(g, v, 1.0, 1f, PURPLE, icons ? WheelPainterTest::icon : t -> null, new Font(Font.SANS_SERIF, Font.BOLD, 12));
		g.dispose();
		return img;
	}

	private static int alpha(int argb)
	{
		return argb >>> 24;
	}

	private static double luminance(int argb)
	{
		int r = argb >> 16 & 0xff, g = argb >> 8 & 0xff, b = argb & 0xff;
		return (0.2126 * r + 0.7152 * g + 0.0722 * b) * alpha(argb) / 255.0;
	}

	@Test
	public void paintsAllSliceCounts()
	{
		for (int n = 1; n <= 14; n++)
		{
			for (int hover = -1; hover < n; hover++)
			{
				BufferedImage img = paint(n, hover, null, true);
				assertTrue("n=" + n, alpha(img.getRGB(150, 150)) > 0);
			}
		}
	}

	@Test
	public void highlightSliceUsesHighlightColour()
	{
		int p = paint(4, 1, null, false).getRGB(210, 150);
		int r = p >> 16 & 0xff, g = p >> 8 & 0xff, b = p & 0xff;
		assertTrue(Integer.toHexString(p), b > g && r > g);
		// an unlit slice is grey, not purple
		int q = paint(4, -1, null, false).getRGB(210, 150);
		assertTrue(Integer.toHexString(q), (q & 0xff) - (q >> 8 & 0xff) < 30);
	}

	@Test
	public void greyedSliceIsDimmer()
	{
		int lit = paint(4, -1, null, false).getRGB(210, 150);
		boolean[] usable = {true, false, true, true};
		int grey = paint(4, -1, usable, false).getRGB(210, 150);
		assertTrue(Integer.toHexString(lit) + " vs " + Integer.toHexString(grey),
			alpha(grey) < alpha(lit) || luminance(grey) < luminance(lit));
	}

	@Test
	public void opacityScalesAlpha()
	{
		List<Tab> slices = Arrays.asList(Tab.values()).subList(0, 4);
		boolean[] usable = {true, true, true, true};
		WheelView v = new WheelView(150, 150, 78, slices, usable, -1, null);
		BufferedImage full = new BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB);
		BufferedImage half = new BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = full.createGraphics();
		painter.paint(g, v, 1.0, 1f, PURPLE, t -> null, null);
		g.dispose();
		g = half.createGraphics();
		painter.paint(g, v, 1.0, 0.5f, PURPLE, t -> null, null);
		g.dispose();
		assertTrue(alpha(half.getRGB(210, 150)) < alpha(full.getRGB(210, 150)));
	}

	@Test
	public void trimCutsTransparentBorder()
	{
		BufferedImage b = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
		b.setRGB(3, 4, 0xffffffff);
		b.setRGB(5, 6, 0xffffffff);
		BufferedImage t = WheelPainter.trim(b);
		assertTrue(t.getWidth() == 3 && t.getHeight() == 3);
	}
}
