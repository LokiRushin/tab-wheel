package com.tabwheel;

import java.util.Locale;

/**
 * The 14 side-panel tabs, in the game's own order. The ordinal is the value the game keeps in
 * varc 171 while that tab's panel is open (-1 = closed).
 */
public enum Tab
{
	COMBAT("Combat"),
	SKILLS("Skills"),
	QUESTS("Quests"),
	INVENTORY("Inventory"),
	EQUIPMENT("Equipment"),
	PRAYER("Prayer"),
	MAGIC("Magic"),
	CLAN("Clan"),
	ACCOUNT("Account"),
	FRIENDS("Friends"),
	LOGOUT("Logout"),
	SETTINGS("Settings"),
	EMOTES("Emotes"),
	MUSIC("Music");

	private static final Tab[] ALL = values();

	private final String label;

	Tab(String label)
	{
		this.label = label;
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
