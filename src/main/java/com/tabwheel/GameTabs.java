package com.tabwheel;

import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;

/**
 * The game's own tab buttons for the current layout. Client thread only.
 * Tabs are opened and closed the way Mouse Tab Switcher does it: the stone's own onOp listener, op 1, which is
 * exactly what a click on the tab button runs (on the already-open tab it closes the panel).
 */
public final class GameTabs
{
	private static final class Layout
	{
		final int[] stones;
		final int[] icons;
		final int minimap;

		Layout(int[] stones, int[] icons, int minimap)
		{
			this.stones = stones;
			this.icons = icons;
			this.minimap = minimap;
		}
	}

	// One per top-level interface. Rows are in {@link Tab} order (STONE0..13 / ICON0..13).
	// Resizable modern ("bottom line").
	private static final Layout PRE_EOC = new Layout(
			new int[]{InterfaceID.ToplevelPreEoc.STONE0, InterfaceID.ToplevelPreEoc.STONE1, InterfaceID.ToplevelPreEoc.STONE2,
				InterfaceID.ToplevelPreEoc.STONE3, InterfaceID.ToplevelPreEoc.STONE4, InterfaceID.ToplevelPreEoc.STONE5,
				InterfaceID.ToplevelPreEoc.STONE6, InterfaceID.ToplevelPreEoc.STONE7, InterfaceID.ToplevelPreEoc.STONE8,
				InterfaceID.ToplevelPreEoc.STONE9, InterfaceID.ToplevelPreEoc.STONE10, InterfaceID.ToplevelPreEoc.STONE11,
				InterfaceID.ToplevelPreEoc.STONE12, InterfaceID.ToplevelPreEoc.STONE13},
			new int[]{InterfaceID.ToplevelPreEoc.ICON0, InterfaceID.ToplevelPreEoc.ICON1, InterfaceID.ToplevelPreEoc.ICON2,
				InterfaceID.ToplevelPreEoc.ICON3, InterfaceID.ToplevelPreEoc.ICON4, InterfaceID.ToplevelPreEoc.ICON5,
				InterfaceID.ToplevelPreEoc.ICON6, InterfaceID.ToplevelPreEoc.ICON7, InterfaceID.ToplevelPreEoc.ICON8,
				InterfaceID.ToplevelPreEoc.ICON9, InterfaceID.ToplevelPreEoc.ICON10, InterfaceID.ToplevelPreEoc.ICON11,
				InterfaceID.ToplevelPreEoc.ICON12, InterfaceID.ToplevelPreEoc.ICON13},
			// the round map's draw area (old ComponentID RESIZABLE_VIEWPORT_BOTTOM_LINE_MINIMAP_DRAW_AREA)
			InterfaceID.ToplevelPreEoc.MINIMAP);
	// Resizable classic.
	private static final Layout OSRS_STRETCH = new Layout(
			new int[]{InterfaceID.ToplevelOsrsStretch.STONE0, InterfaceID.ToplevelOsrsStretch.STONE1, InterfaceID.ToplevelOsrsStretch.STONE2,
				InterfaceID.ToplevelOsrsStretch.STONE3, InterfaceID.ToplevelOsrsStretch.STONE4, InterfaceID.ToplevelOsrsStretch.STONE5,
				InterfaceID.ToplevelOsrsStretch.STONE6, InterfaceID.ToplevelOsrsStretch.STONE7, InterfaceID.ToplevelOsrsStretch.STONE8,
				InterfaceID.ToplevelOsrsStretch.STONE9, InterfaceID.ToplevelOsrsStretch.STONE10, InterfaceID.ToplevelOsrsStretch.STONE11,
				InterfaceID.ToplevelOsrsStretch.STONE12, InterfaceID.ToplevelOsrsStretch.STONE13},
			new int[]{InterfaceID.ToplevelOsrsStretch.ICON0, InterfaceID.ToplevelOsrsStretch.ICON1, InterfaceID.ToplevelOsrsStretch.ICON2,
				InterfaceID.ToplevelOsrsStretch.ICON3, InterfaceID.ToplevelOsrsStretch.ICON4, InterfaceID.ToplevelOsrsStretch.ICON5,
				InterfaceID.ToplevelOsrsStretch.ICON6, InterfaceID.ToplevelOsrsStretch.ICON7, InterfaceID.ToplevelOsrsStretch.ICON8,
				InterfaceID.ToplevelOsrsStretch.ICON9, InterfaceID.ToplevelOsrsStretch.ICON10, InterfaceID.ToplevelOsrsStretch.ICON11,
				InterfaceID.ToplevelOsrsStretch.ICON12, InterfaceID.ToplevelOsrsStretch.ICON13},
			// old ComponentID RESIZABLE_VIEWPORT_MINIMAP_DRAW_AREA
			InterfaceID.ToplevelOsrsStretch.MINIMAP);
	// Fixed.
	private static final Layout FIXED = new Layout(
			new int[]{InterfaceID.Toplevel.STONE0, InterfaceID.Toplevel.STONE1, InterfaceID.Toplevel.STONE2,
				InterfaceID.Toplevel.STONE3, InterfaceID.Toplevel.STONE4, InterfaceID.Toplevel.STONE5,
				InterfaceID.Toplevel.STONE6, InterfaceID.Toplevel.STONE7, InterfaceID.Toplevel.STONE8,
				InterfaceID.Toplevel.STONE9, InterfaceID.Toplevel.STONE10, InterfaceID.Toplevel.STONE11,
				InterfaceID.Toplevel.STONE12, InterfaceID.Toplevel.STONE13},
			new int[]{InterfaceID.Toplevel.ICON0, InterfaceID.Toplevel.ICON1, InterfaceID.Toplevel.ICON2,
				InterfaceID.Toplevel.ICON3, InterfaceID.Toplevel.ICON4, InterfaceID.Toplevel.ICON5,
				InterfaceID.Toplevel.ICON6, InterfaceID.Toplevel.ICON7, InterfaceID.Toplevel.ICON8,
				InterfaceID.Toplevel.ICON9, InterfaceID.Toplevel.ICON10, InterfaceID.Toplevel.ICON11,
				InterfaceID.Toplevel.ICON12, InterfaceID.Toplevel.ICON13},
			// old ComponentID FIXED_VIEWPORT_MINIMAP_DRAW_AREA
			InterfaceID.Toplevel.MINIMAP);
	// Mobile-style top-level (601): stones/icons as the RM prototype had them; never hidden by TabHider.
	private static final Layout OSM = new Layout(
			new int[]{InterfaceID.ToplevelOsm.STONE0, InterfaceID.ToplevelOsm.STONE1, InterfaceID.ToplevelOsm.STONE2,
				InterfaceID.ToplevelOsm.STONE3, InterfaceID.ToplevelOsm.STONE4, InterfaceID.ToplevelOsm.STONE5,
				InterfaceID.ToplevelOsm.STONE6, InterfaceID.ToplevelOsm.STONE7, InterfaceID.ToplevelOsm.STONE8,
				InterfaceID.ToplevelOsm.STONE9, InterfaceID.ToplevelOsm.STONE10, InterfaceID.ToplevelOsm.STONE11,
				InterfaceID.ToplevelOsm.STONE12, InterfaceID.ToplevelOsm.STONE13},
			new int[]{InterfaceID.ToplevelOsm.ICON0, InterfaceID.ToplevelOsm.ICON1, InterfaceID.ToplevelOsm.ICON2,
				InterfaceID.ToplevelOsm.ICON3, InterfaceID.ToplevelOsm.ICON4, InterfaceID.ToplevelOsm.ICON5,
				InterfaceID.ToplevelOsm.ICON6, InterfaceID.ToplevelOsm.ICON7, InterfaceID.ToplevelOsm.ICON8,
				InterfaceID.ToplevelOsm.ICON9, InterfaceID.ToplevelOsm.ICON10, InterfaceID.ToplevelOsm.ICON11,
				InterfaceID.ToplevelOsm.ICON12, InterfaceID.ToplevelOsm.ICON13},
			InterfaceID.ToplevelOsm.MINIMAP);

	private final Client client;

	/** Logged in, or a map load (region change, teleport) while logged in: still in game. */
	static boolean inGame(GameState s)
	{
		return s == GameState.LOGGED_IN || s == GameState.LOADING;
	}

	public GameTabs(Client client)
	{
		this.client = client;
	}

	/** The current top-level's tab widgets, or null for any other top-level (no boxing or hashing: runs every frame). */
	private Layout layout()
	{
		int top = client.getTopLevelInterfaceId();
		if (top == InterfaceID.TOPLEVEL_PRE_EOC)
		{
			return PRE_EOC;
		}
		if (top == InterfaceID.TOPLEVEL_OSRS_STRETCH)
		{
			return OSRS_STRETCH;
		}
		if (top == InterfaceID.TOPLEVEL)
		{
			return FIXED;
		}
		return top == InterfaceID.TOPLEVEL_OSM ? OSM : null;
	}

	/** The current top-level interface id (a change means the game rebuilt the tab widgets). */
	public int topLevel()
	{
		return client.getTopLevelInterfaceId();
	}

	public int openPanel()
	{
		return client.getVarcIntValue(VarClientID.TOPLEVEL_PANEL);
	}

	public boolean fixedLayout()
	{
		return client.getTopLevelInterfaceId() == InterfaceID.TOPLEVEL;
	}

	/** True for the layouts where the tab buttons may be hidden (fixed: icons only). */
	public boolean hideableLayout()
	{
		int top = client.getTopLevelInterfaceId();
		return top == InterfaceID.TOPLEVEL_PRE_EOC || top == InterfaceID.TOPLEVEL_OSRS_STRETCH || top == InterfaceID.TOPLEVEL;
	}

	public Widget stone(Tab t)
	{
		Layout l = layout();
		return l == null ? null : client.getWidget(l.stones[t.ordinal()]);
	}

	public Widget icon(Tab t)
	{
		Layout l = layout();
		return l == null ? null : client.getWidget(l.icons[t.ordinal()]);
	}

	/**
	 * The game's sprites for the rows of empty tab stones in the resizable layouts: the modern layout tiles the single
	 * stone (RESIZEABLE_MODE_TAB_STONE_MIDDLE, seen live 2026-12-07 on SIDE_STATIC_BACKGROUND / SIDE_MOVABLE_BACKGROUND),
	 * the classic one draws whole rows (RESIZEABLE_MODE_TABS_TOP_ROW / _BOTTOM_ROW).
	 */
	static final int ROW_TOP = 1173, ROW_BOTTOM = 1174, ROW_STONE = 1180;
	/** Components of a top-level interface that are looked at for those rows (the side menu sits well below this). */
	static final int MAX_COMPONENT = 128;

	/** Component {@code i} of the current top-level, whatever it is. */
	public Widget component(int i)
	{
		return client.getWidget(client.getTopLevelInterfaceId() << 16 | i);
	}

	/**
	 * The stone-row background at component {@code i} of the current top-level, if it is one: a
	 * plain picture (no children) showing a tab-row sprite. Resizable layouts only; in fixed mode the rows are part
	 * of the side panel's frame art and stay. Matched by sprite id, so resource packs and future layout changes that
	 * keep the game's sprites are covered.
	 */
	public Widget stoneRow(int i)
	{
		int top = client.getTopLevelInterfaceId();
		if (top != InterfaceID.TOPLEVEL_PRE_EOC && top != InterfaceID.TOPLEVEL_OSRS_STRETCH)
		{
			return null;
		}
		Widget w = client.getWidget(top << 16 | i);
		if (w == null || w.isSelfHidden() || w.getType() != WidgetType.GRAPHIC)
		{
			return null;
		}
		int sprite = w.getSpriteId();
		if (sprite != ROW_TOP && sprite != ROW_BOTTOM && sprite != ROW_STONE)
		{
			return null;
		}
		Widget[] kids = w.getStaticChildren();
		return kids == null || kids.length == 0 ? w : null;
	}

	/** The round minimap's draw area, or null if this layout has none or it is hidden (e.g. Compact Orbs). */
	public Widget minimap()
	{
		Layout l = layout();
		Widget w = l == null ? null : client.getWidget(l.minimap);
		return w == null || w.isHidden() ? null : w;
	}

	/**
	 * Whether the game offers this tab right now. A stone hidden only by us (Hide tab buttons) still counts;
	 * one the game hid (itself or a parent) does not.
	 */
	public boolean usable(Tab t, Set<Tab> hiddenByUs)
	{
		Widget s = stone(t);
		if (s == null)
		{
			return false;
		}
		if (!s.isHidden())
		{
			return true;
		}
		if (!hiddenByUs.contains(t) || !s.isSelfHidden())
		{
			return false;
		}
		Widget parent = s.getParent();
		return parent == null || !parent.isHidden();
	}

	/** Runs the tab button's own click (open; on the open tab: close). */
	public boolean press(Tab t)
	{
		Widget s = stone(t);
		Object[] op = s == null ? null : s.getOnOpListener();
		if (op == null)
		{
			return false;
		}
		client.createScriptEventBuilder(op).setSource(s).setOp(1).build().run();
		return true;
	}
}
