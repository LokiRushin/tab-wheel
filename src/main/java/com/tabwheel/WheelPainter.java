package com.tabwheel;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Draws a {@link WheelView}: dark satin sectors on a black metal disc, the slice under the pointer lit in the
 * highlight colour with a glowing outer lip, the game's own tab icons, and the lit tab's name in the middle.
 * Geometry is the RM Crisp UI art (drawn at 3x there) at 1x, times {@code scale}.
 *
 * The drawn wheel is kept and drawn again as is while nothing that changes its pixels changed (slices and their order,
 * greyed tabs, the hovered slice, the open tab, size, colour, font, the icon images, the preview's fade). Position and
 * opacity are applied when the kept image is drawn. One instance per thread: the overlay and the preview each own one.
 */
public final class WheelPainter
{
	/** Outer radius at scale 1 (canvas pixels); the controller's 100 % pointer radius. */
	static final double OUTER = 78;
	private static final double FACE_OUT = 77;
	private static final double FACE_IN = 46 / 3.0;
	private static final double DEAD = 15;
	private static final double ICON_AT = 55;
	private static final double LIP_IN = 227 / 3.0;
	private static final double HOVER_GROW = 1.06;
	private static final int PAD = 4;

	// the last drawn wheel and what it was drawn from
	private BufferedImage cached;
	private List<Tab> cachedSlices;
	private boolean[] cachedUsable;
	private int cachedHover;
	private Tab cachedOpen;
	private double cachedScale;
	private Color cachedHighlight;
	private Font cachedFont;
	private BufferedImage[] cachedIcons;
	private Tab cachedMoved;
	private float cachedFade;
	private int renders;

	public void paint(Graphics2D g, WheelView v, double scale, float opacity, Color highlight,
		Function<Tab, BufferedImage> icons, Font font)
	{
		paint(g, v, scale, opacity, highlight, icons, font, null, 0f);
	}

	void paint(Graphics2D g, WheelView v, double scale, float opacity, Color highlight,
		Function<Tab, BufferedImage> icons, Font font, Tab moved, float fade)
	{
		int n = v.slices.size();
		if (n == 0 || !(scale > 0))
		{
			return; // nothing to draw (a zero or negative radius would also ask for an image of no size, an error every frame)
		}
		int half = (int) Math.ceil(OUTER * scale) + PAD;
		BufferedImage[] iconImages = new BufferedImage[n];
		for (int i = 0; i < n; i++)
		{
			iconImages[i] = icons == null ? null : icons.apply(v.slices.get(i));
		}
		if (cached == null || !sameInputs(v, scale, highlight, font, iconImages, moved, fade))
		{
			render(v, half, scale, highlight, iconImages, font, moved, fade);
		}
		BufferedImage img = cached;
		java.awt.Composite old = g.getComposite();
		g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, opacity))));
		g.drawImage(img, v.cx - half, v.cy - half, null);
		g.setComposite(old);
	}

	private boolean sameInputs(WheelView v, double scale, Color highlight, Font font, BufferedImage[] iconImages, Tab moved,
		float fade)
	{
		if (v.hover != cachedHover || v.open != cachedOpen || scale != cachedScale || moved != cachedMoved
			|| Float.compare(fade, cachedFade) != 0 || !v.slices.equals(cachedSlices) || !Arrays.equals(v.usable, cachedUsable)
			|| !Objects.equals(highlight, cachedHighlight) || !Objects.equals(font, cachedFont))
		{
			return false;
		}
		for (int i = 0; i < iconImages.length; i++)
		{
			if (iconImages[i] != cachedIcons[i])
			{
				return false; // a new sprite (or one that finished loading)
			}
		}
		return true;
	}

	private void render(WheelView v, int half, double scale, Color highlight, BufferedImage[] iconImages, Font font,
		Tab moved, float fade)
	{
		int size = 2 * half;
		BufferedImage img = cached;
		cached = null; // until this drawing completes: an error part-way must not leave a half-drawn image as a hit
		boolean reused = img != null && img.getWidth() == size;
		if (!reused)
		{
			img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		}
		Graphics2D a = img.createGraphics();
		try
		{
			if (reused)
			{
				a.setComposite(AlphaComposite.Clear); // start from a fully transparent image, as a new one is
				a.fillRect(0, 0, size, size);
				a.setComposite(AlphaComposite.SrcOver);
			}
			a.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			a.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			a.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			a.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			a.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			drawWheel(a, half, scale, v, highlight, iconImages, font, moved, fade);
		}
		finally
		{
			a.dispose();
		}
		cached = img;
		cachedSlices = new ArrayList<>(v.slices);
		cachedUsable = v.usable.clone();
		cachedHover = v.hover;
		cachedOpen = v.open;
		cachedScale = scale;
		cachedHighlight = highlight;
		cachedFont = font;
		cachedIcons = iconImages;
		cachedMoved = moved;
		cachedFade = fade;
		renders++;
	}

	/** How many times the wheel was drawn from scratch (tests). */
	int renders()
	{
		return renders;
	}

	/** The kept image (tests). */
	BufferedImage cachedImage()
	{
		return cached;
	}

	private static void drawWheel(Graphics2D g, double c, double s, WheelView v, Color highlight,
		BufferedImage[] iconImages, Font font, Tab moved, float fade)
	{
		int n = v.slices.size();
		double step = 360.0 / n;
		double span = n == 1 ? 360 : step - 1;
		// black metal: rim, seams, inner border
		g.setComposite(AlphaComposite.Src);
		g.setColor(new Color(0x0c, 0x0d, 0x10, 0xf8));
		g.fill(disc(c, OUTER * s));
		// satin faces
		g.setPaint(new GradientPaint(0, (float) (c - OUTER * s), new Color(0xe2373840, true),
			0, (float) (c + OUTER * s), new Color(0xe21d1e23, true)));
		for (int i = 0; i < n; i++)
		{
			if (v.usable[i])
			{
				g.fill(sector(c, i * step, span, FACE_IN * s, FACE_OUT * s));
			}
		}
		g.setColor(new Color(0xe0101114, true)); // greyed, darker (the game does not offer this tab now)
		for (int i = 0; i < n; i++)
		{
			if (!v.usable[i])
			{
				g.fill(sector(c, i * step, span, FACE_IN * s, FACE_OUT * s));
			}
		}
		g.setColor(new Color(0xc022232a, true));
		g.fill(disc(c, DEAD * s));
		g.setComposite(AlphaComposite.SrcOver);

		float[] hsb = Color.RGBtoHSB(highlight.getRed(), highlight.getGreen(), highlight.getBlue(), null);
		Color lip = Color.getHSBColor(hsb[0], hsb[1] * 0.61f, 1f);       // #8049cf -> about #cc9aff
		Color glow = Color.getHSBColor(hsb[0], hsb[1] * 0.85f, 1f);      // #8049cf -> about #b272ff

		int open = v.open == null ? -1 : v.slices.indexOf(v.open);
		if (open >= 0 && open != v.hover)
		{
			// the open tab: a faint lip (picking it closes the panel)
			g.setColor(new Color(lip.getRed(), lip.getGreen(), lip.getBlue(), 0x50));
			g.fill(sector(c, open * step, span, LIP_IN * s, FACE_OUT * s));
		}
		int lit = v.hover;
		if (lit < 0 && moved != null)
		{
			lit = v.slices.indexOf(moved);
		}
		float strength = v.hover >= 0 ? 1f : fade;
		if (lit >= 0 && lit < n && strength > 0)
		{
			g.setColor(withAlpha(highlight, 0x88, strength));
			g.fill(sector(c, lit * step, span, FACE_IN * s, FACE_OUT * s));
			for (int k = 3; k >= 1; k--)
			{
				g.setColor(withAlpha(glow, 0x30, strength));
				g.fill(sector(c, lit * step, Math.min(span + k, 360), (LIP_IN - k) * s, Math.min(FACE_OUT + k, OUTER + 2) * s));
			}
			g.setColor(withAlpha(lip, 0xff, strength));
			g.fill(sector(c, lit * step, span, LIP_IN * s, FACE_OUT * s));
		}

		// icons: shrink when the slices get narrow (13-14 tabs)
		double room = 2 * Math.PI * ICON_AT * s / n * 0.86;
		for (int i = 0; i < n; i++)
		{
			BufferedImage ic = iconImages[i];
			if (ic == null)
			{
				continue;
			}
			double fit = Math.min(1.0, room / Math.max(ic.getWidth() * s, ic.getHeight() * s));
			double sc = s * fit * (i == v.hover ? HOVER_GROW : 1.0);
			double iw = ic.getWidth() * sc;
			double ih = ic.getHeight() * sc;
			double ang = Math.toRadians(i * step);
			double x = c + ICON_AT * s * Math.sin(ang);
			double y = c - ICON_AT * s * Math.cos(ang);
			java.awt.Composite before = g.getComposite();
			if (!v.usable[i])
			{
				g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
			}
			g.drawImage(ic, (int) Math.round(x - iw / 2), (int) Math.round(y - ih / 2),
				(int) Math.round(iw), (int) Math.round(ih), null);
			g.setComposite(before);
		}

		// the lit tab's name in the middle
		if (font != null && v.hover >= 0 && v.hover < n)
		{
			String label = v.slices.get(v.hover).label();
			g.setFont(font);
			FontMetrics fm = g.getFontMetrics();
			int tx = (int) Math.round(c - fm.stringWidth(label) / 2.0);
			int ty = (int) Math.round(c + (fm.getAscent() - fm.getDescent()) / 2.0);
			g.setColor(Color.BLACK);
			g.drawString(label, tx + 1, ty + 1);
			g.setColor(Color.WHITE);
			g.drawString(label, tx, ty);
		}
	}

	private static Color withAlpha(Color color, int alpha, float strength)
	{
		return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(alpha * strength));
	}

	/** Clockwise-from-up degrees to Java2D's counter-clockwise-from-east. */
	private static double java2d(double th)
	{
		return 90 - th;
	}

	private static Area sector(double c, double th, double span, double rin, double rout)
	{
		Area a = new Area(new Arc2D.Double(c - rout, c - rout, 2 * rout, 2 * rout, java2d(th) - span / 2, span, Arc2D.PIE));
		a.subtract(new Area(disc(c, rin)));
		return a;
	}

	private static Ellipse2D disc(double c, double r)
	{
		return new Ellipse2D.Double(c - r, c - r, 2 * r, 2 * r);
	}

	/** The image cut down to its non-transparent pixels (icons are centred by what is drawn). */
	static BufferedImage trim(BufferedImage b)
	{
		int w = b.getWidth();
		int h = b.getHeight();
		int x0 = w;
		int y0 = h;
		int x1 = -1;
		int y1 = -1;
		for (int y = 0; y < h; y++)
		{
			for (int x = 0; x < w; x++)
			{
				if ((b.getRGB(x, y) >>> 24) > 8)
				{
					x0 = Math.min(x0, x);
					x1 = Math.max(x1, x);
					y0 = Math.min(y0, y);
					y1 = Math.max(y1, y);
				}
			}
		}
		return x1 < 0 ? b : b.getSubimage(x0, y0, x1 - x0 + 1, y1 - y0 + 1);
	}
}
