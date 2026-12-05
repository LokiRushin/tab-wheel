package com.tabwheel;

import java.awt.Color;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(TabWheelConfig.GROUP)
public interface TabWheelConfig extends Config
{
	String GROUP = "tabwheel";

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
		description = "Hide the game's tab buttons. Fixed layout: only the icons can be hidden.",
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
		keyName = "order",
		name = "Tabs and order",
		description = "Edited in the Tab Wheel side panel.",
		hidden = true
	)
	default String order()
	{
		return WheelOrder.DEFAULT;
	}
}
