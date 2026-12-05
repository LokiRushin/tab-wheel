package com.tabwheel;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.widgets.Widget;

/**
 * Optional "Hide tab buttons": hides the game's tab stones and icons (fixed layout: icons only, the stones are part
 * of the side panel's background art). Client thread only, applied before every frame because the game builds these
 * widgets again (new objects, shown) whenever it rebuilds the top-level interface. Only widgets that were showing are
 * hidden and remembered; restore shows exactly those again, if they are still the game's current widgets.
 * A layout switch (new top-level) forgets the old set: those widgets are gone.
 */
public final class TabHider
{
	private final GameTabs gameTabs;
	/** key = tab ordinal * 2 (+1 for the icon) -> the widget object we hid. */
	private final Map<Integer, Widget> ours = new HashMap<>();
	private int top = -1;

	public TabHider(GameTabs gameTabs)
	{
		this.gameTabs = gameTabs;
	}

	public void apply(boolean want)
	{
		if (!want)
		{
			if (!ours.isEmpty())
			{
				restore();
			}
			return;
		}
		int now = gameTabs.topLevel();
		if (now != top)
		{
			ours.clear();
			top = now;
		}
		if (!gameTabs.hideableLayout())
		{
			return;
		}
		boolean fixed = gameTabs.fixedLayout();
		for (Tab t : Tab.values())
		{
			if (!fixed)
			{
				hide(t.ordinal() * 2, gameTabs.stone(t));
			}
			hide(t.ordinal() * 2 + 1, gameTabs.icon(t));
		}
	}

	private void hide(int key, Widget w)
	{
		if (w != null && !w.isSelfHidden())
		{
			w.setHidden(true);
			ours.put(key, w);
		}
	}

	/** Tabs whose button (stone) we are hiding now; the game still offers those. */
	public Set<Tab> hidden()
	{
		if (ours.isEmpty())
		{
			return Collections.emptySet();
		}
		Set<Tab> out = EnumSet.noneOf(Tab.class);
		for (Integer key : ours.keySet())
		{
			if (key % 2 == 0)
			{
				out.add(Tab.values()[key / 2]);
			}
		}
		return out;
	}

	/** Shows again what we hid (still the game's widgets on this layout only). */
	public void restore()
	{
		boolean sameLayout = gameTabs.topLevel() == top;
		for (Map.Entry<Integer, Widget> e : ours.entrySet())
		{
			if (!sameLayout)
			{
				break;
			}
			Tab t = Tab.values()[e.getKey() / 2];
			Widget current = e.getKey() % 2 == 0 ? gameTabs.stone(t) : gameTabs.icon(t);
			Widget w = e.getValue();
			if (current == w && w.isSelfHidden())
			{
				w.setHidden(false);
			}
		}
		ours.clear();
	}
}
