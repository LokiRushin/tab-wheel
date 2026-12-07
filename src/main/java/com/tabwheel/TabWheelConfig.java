package com.tabwheel;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(TabWheelConfig.GROUP)
public interface TabWheelConfig extends Config
{
	String GROUP = "tabwheel";
	String CHAT_FOLD = "chatFold";
	String CHAT_FOLDED = "chatFolded";

	/** Key of the tick box for one tab ("show_combat"); kept in step with {@link #order()} by the plugin. */
	static String showKey(Tab t)
	{
		return "show_" + t.key();
	}

	@ConfigSection(
		name = "Tabs on the wheel",
		description = "Tick the tabs you want on the wheel. Their order (clockwise from the top) is set in the Tab Wheel side panel: the ring icon in RuneLite's side bar.",
		position = 20
	)
	String tabsSection = "tabs";

	@ConfigSection(
		name = "Chat buttons",
		description = "Show or hide the filter buttons below the chatbox.",
		position = 40
	)
	String chatSection = "chatButtons";

	@ConfigItem(
		keyName = "shortcutKey",
		name = "Shortcut key",
		description = "Hold to show the wheel. Plain letter keys only work when chat isn't taking your typing (Key Remapping on).",
		position = 1
	)
	default Keybind shortcutKey()
	{
		return Keybind.NOT_SET;
	}

	@ConfigItem(
		keyName = "mouseButton",
		name = "Mouse button",
		description = "Hold to show the wheel. Side buttons need RuneLite > Block extra mouse buttons switched off.",
		position = 2
	)
	default MouseButton mouseButton()
	{
		return MouseButton.BACK;
	}

	@ConfigItem(
		keyName = "blockSideButtons",
		name = "Block unused side buttons",
		description = "Swallow the side mouse button that is not the shortcut, so it never reaches the game as a click.",
		position = 3
	)
	default boolean blockSideButtons()
	{
		return true;
	}

	@ConfigItem(
		keyName = "placement",
		name = "Placement",
		description = "Draw the wheel at the pointer or over the minimap (you still flick from the pointer).",
		position = 4
	)
	default Placement placement()
	{
		return Placement.POINTER;
	}

	@ConfigItem(
		keyName = "hideTabButtons",
		name = "Hide tab buttons",
		description = "Hide the game's tab buttons, with the row of stones behind them. Fixed layout: only the icons can be hidden.",
		position = 5
	)
	default boolean hideTabButtons()
	{
		return false;
	}

	@Range(min = 60, max = 160)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "size",
		name = "Wheel size",
		description = "Size of the wheel at the pointer.",
		position = 6
	)
	default int size()
	{
		return 100;
	}

	@Range(min = 30, max = 100)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "opacity",
		name = "Opacity",
		description = "How solid the wheel is drawn.",
		position = 7
	)
	default int opacity()
	{
		return 90;
	}

	@ConfigItem(
		keyName = "highlight",
		name = "Highlight colour",
		description = "Colour of the slice under the pointer.",
		position = 8
	)
	default Color highlight()
	{
		return new Color(0x8049cf);
	}

	@ConfigItem(
		keyName = "showPanelButton",
		name = "Show side-panel button",
		description = "Show the Tab Wheel button in RuneLite's side bar, where you choose and order the tabs.",
		position = 9
	)
	default boolean showPanelButton()
	{
		return true;
	}

	@ConfigItem(
		keyName = CHAT_FOLD,
		name = "Fold chat buttons",
		description = "Add a small button at the bottom left to hide or bring back the chat filter buttons.",
		section = chatSection,
		position = 1
	)
	default boolean chatFold()
	{
		return false;
	}

	@ConfigItem(
		keyName = CHAT_FOLDED,
		name = "",
		description = "",
		section = chatSection,
		hidden = true
	)
	default boolean chatFolded()
	{
		return false;
	}

	@ConfigItem(
		keyName = "order",
		name = "Tabs and order",
		description = "Edited in the Tab Wheel side panel.",
		hidden = true
	)
	default String order()
	{
		return WheelOrder.DEFAULT;
	}

	@ConfigItem(
		keyName = "show_combat",
		name = "Combat",
		description = "Put the Combat tab on the wheel.",
		section = tabsSection,
		position = 21
	)
	default boolean showCombat()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_skills",
		name = "Skills",
		description = "Put the Skills tab on the wheel.",
		section = tabsSection,
		position = 22
	)
	default boolean showSkills()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_quests",
		name = "Quests",
		description = "Put the Quests tab on the wheel.",
		section = tabsSection,
		position = 23
	)
	default boolean showQuests()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_inventory",
		name = "Inventory",
		description = "Put the Inventory tab on the wheel.",
		section = tabsSection,
		position = 24
	)
	default boolean showInventory()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_equipment",
		name = "Equipment",
		description = "Put the Equipment tab on the wheel.",
		section = tabsSection,
		position = 25
	)
	default boolean showEquipment()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_prayer",
		name = "Prayer",
		description = "Put the Prayer tab on the wheel.",
		section = tabsSection,
		position = 26
	)
	default boolean showPrayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_magic",
		name = "Magic",
		description = "Put the Magic tab on the wheel.",
		section = tabsSection,
		position = 27
	)
	default boolean showMagic()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_clan",
		name = "Clan",
		description = "Put the Clan tab on the wheel.",
		section = tabsSection,
		position = 28
	)
	default boolean showClan()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_account",
		name = "Account",
		description = "Put the Account tab on the wheel.",
		section = tabsSection,
		position = 29
	)
	default boolean showAccount()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_friends",
		name = "Friends",
		description = "Put the Friends tab on the wheel.",
		section = tabsSection,
		position = 30
	)
	default boolean showFriends()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_logout",
		name = "Logout",
		description = "Put the Logout tab on the wheel.",
		section = tabsSection,
		position = 31
	)
	default boolean showLogout()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_settings",
		name = "Settings",
		description = "Put the Settings tab on the wheel.",
		section = tabsSection,
		position = 32
	)
	default boolean showSettings()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_emotes",
		name = "Emotes",
		description = "Put the Emotes tab on the wheel.",
		section = tabsSection,
		position = 33
	)
	default boolean showEmotes()
	{
		return true;
	}

	@ConfigItem(
		keyName = "show_music",
		name = "Music",
		description = "Put the Music tab on the wheel.",
		section = tabsSection,
		position = 34
	)
	default boolean showMusic()
	{
		return true;
	}
}
