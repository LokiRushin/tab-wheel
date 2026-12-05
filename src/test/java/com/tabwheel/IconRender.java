package com.tabwheel;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;

/** Renders the Plugin Hub icon (icon.png, 48x48) with the plugin's own painter. Usage: IconRender [out.png] */
public final class IconRender
{
	public static void main(String[] args) throws Exception
	{
		File out = new File(args.length > 0 ? args[0] : "icon.png");
		List<Tab> slices = Arrays.asList(Tab.COMBAT, Tab.SKILLS, Tab.QUESTS, Tab.CLAN, Tab.ACCOUNT, Tab.FRIENDS,
			Tab.LOGOUT, Tab.SETTINGS, Tab.EMOTES, Tab.MUSIC);
		boolean[] usable = new boolean[slices.size()];
		Arrays.fill(usable, true);
		int size = 48;
		WheelView v = new WheelView(size / 2, size / 2, 23, slices, usable, 1, null);
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		new WheelPainter().paint(g, v, 23 / WheelPainter.OUTER, 1f, new Color(0x8049cf), t -> null, null);
		g.dispose();
		ImageIO.write(img, "png", out);
		System.out.println("wrote " + out.getAbsolutePath());
	}
}
