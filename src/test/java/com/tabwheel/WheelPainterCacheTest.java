package com.tabwheel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.Test;

/** The drawn wheel is kept and reused while nothing that changes its pixels changed. */
public class WheelPainterCacheTest
{
	private static final Color PURPLE = new Color(0x8049cf);
	private static final Font FONT = new Font(Font.SANS_SERIF, Font.BOLD, 12);

	private static BufferedImage iconImage(Color c)
	{
		BufferedImage b = new BufferedImage(25, 25, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = b.createGraphics();
		g.setColor(c);
		g.fillOval(3, 3, 19, 19);
		g.dispose();
		return b;
	}

	/** Everything paint() reads, mutable so one field can be changed per check. */
	private static final class In
	{
		int cx = 160;
		int cy = 160;
		List<Tab> slices = new ArrayList<>(Arrays.asList(Tab.values()).subList(0, 8));
		boolean[] usable = {true, true, true, false, true, true, true, true};
		int hover = 2;
		Tab open = Tab.values()[4];
		double scale = 1.0;
		float opacity = 0.9f;
		Color highlight = PURPLE;
		Map<Tab, BufferedImage> icons = new EnumMap<>(Tab.class);
		Font font = FONT;
		Tab moved;
		float fade;

		In()
		{
			for (Tab t : Tab.values())
			{
				icons.put(t, iconImage(Color.ORANGE));
			}
		}

		WheelView view()
		{
			return new WheelView(cx, cy, (int) Math.round(78 * scale), slices, usable, hover, open);
		}
	}

	private static BufferedImage draw(WheelPainter p, In in)
	{
		BufferedImage img = new BufferedImage(320, 320, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		Map<Tab, BufferedImage> icons = in.icons;
		Function<Tab, BufferedImage> f = icons::get;
		p.paint(g, in.view(), in.scale, in.opacity, in.highlight, f, in.font, in.moved, in.fade);
		g.dispose();
		return img;
	}

	private static void assertSamePixels(String what, BufferedImage a, BufferedImage b)
	{
		for (int y = 0; y < a.getHeight(); y++)
		{
			for (int x = 0; x < a.getWidth(); x++)
			{
				if (a.getRGB(x, y) != b.getRGB(x, y))
				{
					fail(what + ": pixel " + x + "," + y + " " + Integer.toHexString(a.getRGB(x, y)) + " vs "
						+ Integer.toHexString(b.getRGB(x, y)));
				}
			}
		}
	}

	@Test
	public void identicalInputsReuseTheImage()
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		BufferedImage first = draw(p, in);
		BufferedImage cached = p.cachedImage();
		assertEquals(1, p.renders());
		BufferedImage second = draw(p, in);
		assertEquals("same inputs: no new render", 1, p.renders());
		assertSame(cached, p.cachedImage());
		assertSamePixels("cached frame", first, second);
		// equal values in new objects (a new view every frame, a new usable array, an equal colour) still hit
		in.usable = in.usable.clone();
		in.slices = new ArrayList<>(in.slices);
		in.highlight = new Color(PURPLE.getRGB());
		in.font = new Font(Font.SANS_SERIF, Font.BOLD, 12);
		draw(p, in);
		assertEquals(1, p.renders());
	}

	@Test
	public void cachedOutputMatchesAFreshPainter()
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		draw(p, in);
		assertSamePixels("hit", draw(new WheelPainter(), in), draw(p, in));
	}

	@Test
	public void positionAndOpacityDoNotRedraw()
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		draw(p, in);
		in.cx = 150;
		in.cy = 170;
		in.opacity = 0.4f;
		BufferedImage moved = draw(p, in);
		assertEquals("moved / faded wheel reuses the image", 1, p.renders());
		assertSamePixels("moved wheel", draw(new WheelPainter(), in), moved);
	}

	private interface Change
	{
		void apply(In in);
	}

	private static void checkInvalidates(String what, Change change)
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		draw(p, in);
		assertEquals(1, p.renders());
		change.apply(in);
		BufferedImage after = draw(p, in);
		assertEquals(what + " must redraw", 2, p.renders());
		assertSamePixels(what, draw(new WheelPainter(), in), after);
	}

	@Test
	public void everyPixelInputInvalidates()
	{
		checkInvalidates("slice order", in -> java.util.Collections.swap(in.slices, 0, 1));
		checkInvalidates("slice count", in -> {
			in.slices.remove(7);
			in.usable = Arrays.copyOf(in.usable, 7);
		});
		checkInvalidates("greyed tab", in -> in.usable[0] = false);
		checkInvalidates("hover", in -> in.hover = 5);
		checkInvalidates("hover middle", in -> in.hover = -1);
		checkInvalidates("open tab", in -> in.open = Tab.values()[6]);
		checkInvalidates("no open tab", in -> in.open = null);
		checkInvalidates("size", in -> in.scale = 1.3);
		checkInvalidates("highlight colour", in -> in.highlight = new Color(0xc2001f));
		checkInvalidates("font", in -> in.font = new Font(Font.SERIF, Font.PLAIN, 14));
		checkInvalidates("no font", in -> in.font = null);
		checkInvalidates("icon changed", in -> in.icons.put(in.slices.get(3), iconImage(Color.CYAN)));
		checkInvalidates("icon loaded late", in -> in.icons.remove(in.slices.get(3)));
		checkInvalidates("preview highlight", in -> {
			in.hover = -1;
			in.moved = in.slices.get(1);
			in.fade = 1f;
		});
	}

	@Test
	public void previewFadeInvalidates()
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		in.hover = -1;
		in.moved = in.slices.get(1);
		in.fade = 0.8f;
		draw(p, in);
		in.fade = 0.5f;
		BufferedImage after = draw(p, in);
		assertEquals(2, p.renders());
		assertSamePixels("fade step", draw(new WheelPainter(), in), after);
	}

	@Test
	public void nothingToDrawKeepsNoImage()
	{
		WheelPainter p = new WheelPainter();
		In in = new In();
		in.scale = 0;
		draw(p, in);
		assertEquals(0, p.renders());
	}
}
