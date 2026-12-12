package com.tabwheel;

import static org.junit.Assert.assertArrayEquals;
import org.junit.Test;

public class TabTest
{
	@Test
	public void defaultSpritesAreTheGamesTabIcons()
	{
		// the ids the deprecated net.runelite.api.SpriteID TAB_* constants had (client 1.13.9)
		int[] want = {168, 898, 776, 900, 901, 779, 780, 2307, 2309, 782, 907, 908, 909, 910};
		int[] got = new int[Tab.ALL.length];
		for (Tab t : Tab.ALL)
		{
			got[t.ordinal()] = t.defaultSprite();
		}
		assertArrayEquals(want, got);
	}
}
