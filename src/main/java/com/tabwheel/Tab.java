package com.tabwheel;

import java.util.Locale;
import net.runelite.api.SpriteID;

/**
 * The 14 side-panel tabs, in the game's own order. The ordinal is the value the game keeps in
 * varc 171 while that tab's panel is open (-1 = closed).
 */
public enum Tab
{
	COMBAT("Combat", SpriteID.TAB_COMBAT),
	SKILLS("Skills", SpriteID.TAB_STATS),
	QUESTS("Quests", SpriteID.TAB_QUESTS),
	INVENTORY("Inventory", SpriteID.TAB_INVENTORY),
	EQUIPMENT("Equipment", SpriteID.TAB_EQUIPMENT),
	PRAYER("Prayer", SpriteID.TAB_PRAYER),
	MAGIC("Magic", SpriteID.TAB_MAGIC),
	CLAN("Clan", SpriteID.TAB_CLAN_CHAT),
	ACCOUNT("Account", SpriteID.TAB_QUESTS_BROWN_CHARACTER_SUMMARY),
	FRIENDS("Friends", SpriteID.TAB_FRIENDS),
	LOGOUT("Logout", SpriteID.TAB_LOGOUT),
	SETTINGS("Settings", SpriteID.TAB_OPTIONS),
	EMOTES("Emotes", SpriteID.TAB_EMOTES),
	MUSIC("Music", SpriteID.TAB_MUSIC);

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
