package com.tabwheel;

import java.awt.Color;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;

/** Formats a report from the supplied environment, settings and diagnostics. */
final class BugReport
{
	private static final Pattern INTERFACE_PLUGIN = Pattern.compile("\\b(?:orbs?|mini[ -]?maps?|tabs?|interfaces?|chat(?:box)?)\\b");
	private static final Set<String> OTHER_RELEVANT_PLUGINS = Set.of("key remapping", "ring menu", "resource packs", "stretched mode");
	private static final Set<String> HD_PLUGIN_NAMES = Set.of("117 hd", "117hd", "hd (117)");
	private static final TabWheelConfig DEFAULT_CONFIG = new TabWheelConfig() {};

	static final class Environment
	{
		final String runeLiteVersion;
		final String os;
		final String javaVersion;
		final String clientMode;
		final boolean stretched;
		final int canvasWidth;
		final int canvasHeight;
		final GameState gameState;
		final boolean blockExtraMouseButtons;
		final boolean tabButtonsHidden;
		final boolean stoneRowsHidden;
		final String chatFoldState;

		Environment(String runeLiteVersion, String os, String javaVersion, String clientMode, boolean stretched,
			int canvasWidth, int canvasHeight, GameState gameState, boolean blockExtraMouseButtons,
			boolean tabButtonsHidden, boolean stoneRowsHidden, String chatFoldState)
		{
			this.runeLiteVersion = runeLiteVersion;
			this.os = os;
			this.javaVersion = javaVersion;
			this.clientMode = clientMode;
			this.stretched = stretched;
			this.canvasWidth = canvasWidth;
			this.canvasHeight = canvasHeight;
			this.gameState = gameState;
			this.blockExtraMouseButtons = blockExtraMouseButtons;
			this.tabButtonsHidden = tabButtonsHidden;
			this.stoneRowsHidden = stoneRowsHidden;
			this.chatFoldState = chatFoldState;
		}
	}

	private BugReport()
	{
	}

	static String clientMode(int topLevel, boolean resized)
	{
		switch (topLevel)
		{
			case InterfaceID.TOPLEVEL:
				return "fixed";
			case InterfaceID.TOPLEVEL_OSRS_STRETCH:
				return "resizable classic";
			case InterfaceID.TOPLEVEL_PRE_EOC:
				return "resizable modern";
			case InterfaceID.TOPLEVEL_OSM:
				return "mobile-style";
			default:
				return resized ? "resizable (layout unavailable)" : "fixed";
		}
	}

	static String build(Environment env, TabWheelConfig config, List<String> enabledPlugins,
		int[] sideButtons, List<ReportHistory.Event> events)
	{
		boolean gpu = false;
		boolean hd = false;
		List<String> names = enabledPlugins.stream()
			.map(BugReport::singleLine)
			.distinct()
			.sorted(String.CASE_INSENSITIVE_ORDER)
			.collect(Collectors.toList());
		StringBuilder relevant = new StringBuilder();
		for (String name : names)
		{
			String lower = name.toLowerCase(Locale.ROOT);
			gpu |= "gpu".equals(lower);
			hd |= HD_PLUGIN_NAMES.contains(lower);
			if (!TabWheelPlugin.NAME.equals(name)
				&& (INTERFACE_PLUGIN.matcher(lower).find() || OTHER_RELEVANT_PLUGINS.contains(lower)))
			{
				if (relevant.length() > 0)
				{
					relevant.append(", ");
				}
				relevant.append(name);
			}
		}

		StringBuilder report = new StringBuilder(TabWheelPlugin.NAME).append(" bug report\n")
			.append("Plugin version=").append(TabWheelPlugin.VERSION).append(" | RuneLite=").append(singleLine(env.runeLiteVersion)).append('\n')
			.append("OS=").append(singleLine(env.os)).append(" | Java=").append(singleLine(env.javaVersion)).append('\n')
			.append("Client mode=").append(env.clientMode).append(" | Stretched mode=").append(onOff(env.stretched))
			.append(" | Canvas=").append(env.canvasWidth).append('x').append(env.canvasHeight).append('\n')
			.append("Game state=").append(env.gameState).append(" | GPU=").append(onOff(gpu)).append(" | HD=").append(onOff(hd)).append('\n')
			.append("AWT side button presses seen=").append(sideButtons.length == 0 ? "none" : Arrays.toString(sideButtons)).append('\n')
			.append("RuneLite blockExtraMouseButtons=").append(env.blockExtraMouseButtons).append('\n')
			.append("Tab buttons hidden by Tab Wheel=").append(env.tabButtonsHidden)
			.append(" | Stone rows hidden by Tab Wheel=").append(env.stoneRowsHidden).append('\n')
			.append("Chat fold state=").append(env.chatFoldState).append('\n')
			.append("Relevant enabled plugins=").append(relevant.length() == 0 ? "none" : relevant).append('\n')
			.append("Tab Wheel settings (changes first)\n");

		Map<String, String> defaults = settings(DEFAULT_CONFIG);
		Map<String, String> values = settings(config);
		values.forEach((key, value) -> {
			if (!value.equals(defaults.get(key)))
			{
				appendSetting(report, key, value);
			}
		});
		values.forEach((key, value) -> {
			if (value.equals(defaults.get(key)))
			{
				appendSetting(report, key, value);
			}
		});

		report.append("Recent diagnostics (oldest first)\n");
		if (events.isEmpty())
		{
			report.append("none\n");
		}
		for (ReportHistory.Event event : events)
		{
			report.append("- ").append(event.text).append('\n');
		}
		return report.toString();
	}

	/** Only the declared, typed Tab Wheel settings are exported. */
	private static Map<String, String> settings(TabWheelConfig config)
	{
		Map<String, String> values = new LinkedHashMap<>();
		values.put("mouseButton", String.valueOf(config.mouseButton()));
		values.put("shortcutKey", String.valueOf(config.shortcutKey()));
		values.put("blockSideButtons", String.valueOf(config.blockSideButtons()));
		values.put("placement", String.valueOf(config.placement()));
		values.put("hideTabButtons", String.valueOf(config.hideTabButtons()));
		values.put("size", String.valueOf(config.size()));
		values.put("opacity", String.valueOf(config.opacity()));
		Color highlight = config.highlight();
		values.put("highlight", highlight == null ? "unavailable" : String.format(Locale.ROOT, "#%08X", highlight.getRGB()));
		values.put("showPanelButton", String.valueOf(config.showPanelButton()));
		values.put(TabWheelConfig.CHAT_FOLD, String.valueOf(config.chatFold()));
		values.put(TabWheelConfig.CHAT_FOLDED, String.valueOf(config.chatFolded()));
		// The order is saved as text. Export only recognized tab keys, in their effective order.
		values.put("order", WheelOrder.format(WheelOrder.parse(config.order())));
		values.put("show_combat", String.valueOf(config.showCombat()));
		values.put("show_skills", String.valueOf(config.showSkills()));
		values.put("show_quests", String.valueOf(config.showQuests()));
		values.put("show_inventory", String.valueOf(config.showInventory()));
		values.put("show_equipment", String.valueOf(config.showEquipment()));
		values.put("show_prayer", String.valueOf(config.showPrayer()));
		values.put("show_magic", String.valueOf(config.showMagic()));
		values.put("show_clan", String.valueOf(config.showClan()));
		values.put("show_account", String.valueOf(config.showAccount()));
		values.put("show_friends", String.valueOf(config.showFriends()));
		values.put("show_logout", String.valueOf(config.showLogout()));
		values.put("show_settings", String.valueOf(config.showSettings()));
		values.put("show_emotes", String.valueOf(config.showEmotes()));
		values.put("show_music", String.valueOf(config.showMusic()));
		return values;
	}

	private static void appendSetting(StringBuilder report, String key, String value)
	{
		report.append(key).append('=').append(singleLine(value)).append('\n');
	}

	private static String singleLine(String value)
	{
		return value == null ? "unavailable" : value.replaceAll("[\\p{Cntrl}\\p{Zl}\\p{Zp}]", " ").strip();
	}

	private static String onOff(boolean value)
	{
		return value ? "on" : "off";
	}
}
