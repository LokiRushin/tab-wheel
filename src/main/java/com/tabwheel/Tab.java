package com.tabwheel;

import java.util.Locale;
import net.runelite.api.gameval.SpriteID;

/**
 * The 14 side-panel tabs, in the game's own order. The ordinal is the value the game keeps in
 * varc 171 while that tab's panel is open (-1 = closed).
 */
public enum Tab
{
	COMBAT("Combat", SpriteID.SideIcons.COMBAT),
	SKILLS("Skills", SpriteID.SideIcons.STATS),
	QUESTS("Quests", SpriteID.SideiconsInterface.QUESTS),
	INVENTORY("Inventory", SpriteID.SideIcons.INVENTORY),
	EQUIPMENT("Equipment", SpriteID.SideIcons.EQUIPMENT),
	PRAYER("Prayer", SpriteID.SideiconsInterface.PRAYER),
	MAGIC("Magic", SpriteID.SideiconsInterface.MAGIC),
	CLAN("Clan", SpriteID.SideiconsInterface.CLAN),
	ACCOUNT("Account", SpriteID.SideiconsInterface.CHARACTER_SUMMARY),
	FRIENDS("Friends", SpriteID.SideiconsInterface.FRIENDS),
	LOGOUT("Logout", SpriteID.SideIcons.LOGOUT),
	SETTINGS("Settings", SpriteID.SideIcons.OPTIONS),
	EMOTES("Emotes", SpriteID.SideIcons.EMOTES),
	MUSIC("Music", SpriteID.SideIcons.MUSIC);

	/** values() once; shared, never modify. */
	static final Tab[] ALL = values();

	private final String label;
	private final int defaultSprite;

	Tab(String label, int defaultSprite)
	{
		this.label = label;
		this.defaultSprite = defaultSprite;
	}

	int defaultSprite()
	{
		return defaultSprite;
	}

	public int panel()
	{
		return ordinal();
	}

	public String label()
	{
		return label;
	}

	public String key()
	{
		return name().toLowerCase(Locale.ROOT);
	}

	public static Tab byPanel(int panel)
	{
		return panel >= 0 && panel < ALL.length ? ALL[panel] : null;
	}

	public static Tab byKey(String key)
	{
		if (key == null)
		{
			return null;
		}
		String k = key.trim().toLowerCase(Locale.ROOT);
		for (Tab t : ALL)
		{
			if (t.key().equals(k))
			{
				return t;
			}
		}
		return null;
	}
}
