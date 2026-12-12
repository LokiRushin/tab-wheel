package com.tabwheel;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.widgets.Widget;

/**
 * Optional "Hide tab buttons": hides the game's tab stones and icons, and in the resizable layouts also the two rows
 * of empty stones drawn under them (fixed layout: icons only, the stones are part of the side panel's background art). Client thread only, applied before every frame because the game builds these
 * widgets again (new objects, shown) whenever it rebuilds the top-level interface. Only widgets that were showing are
 * hidden and remembered; restore shows exactly those again, if they are still the game's current widgets.
 * A layout switch (new top-level) shows the old set again and starts a new one.
 */
public final class TabHider
{
	private final GameTabs gameTabs;
	/** key = tab ordinal * 2 (+1 for the icon), or ROW + component number for a stone row -> the widget object we hid. */
	private static final int ROW = 1000;
	private final Map<Integer, Widget> ours = new HashMap<>();
	private int top = -1;
	/** {@link #hidden()}'s answer, rebuilt only after {@code ours} changed. */
	private Set<Tab> hiddenTabs = Collections.emptySet();
	private boolean hiddenStale;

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
			// new layout: show what we hid on the old one (harmless if those widgets are gone, needed if the game
			// reuses them when switching back), then start a fresh set
			for (Widget w : ours.values())
			{
				if (w.isSelfHidden())
				{
					w.setHidden(false);
				}
			}
			ours.clear();
			hiddenStale = true;
			top = now;
		}
		// forget widgets the game replaced (relog, hop): a rebuilt one the game hid itself is not ours
		if (ours.entrySet().removeIf(e -> current(e.getKey()) != e.getValue()))
		{
			hiddenStale = true;
		}
		if (!gameTabs.hideableLayout())
		{
			return;
		}
		boolean fixed = gameTabs.fixedLayout();
		for (Tab t : Tab.ALL)
		{
			if (!fixed)
			{
				hide(t.ordinal() * 2, gameTabs.stone(t));
			}
			hide(t.ordinal() * 2 + 1, gameTabs.icon(t));
		}
		if (!fixed)
		{
			for (int i = 0; i < GameTabs.MAX_COMPONENT; i++)
			{
				hide(ROW + i, gameTabs.stoneRow(i));
			}
		}
	}

	private Widget current(int key)
	{
		if (key >= ROW)
		{
			return gameTabs.component(key - ROW); // the same object, whatever sprite the game gives it later
		}
		Tab t = Tab.ALL[key / 2];
		return key % 2 == 0 ? gameTabs.stone(t) : gameTabs.icon(t);
	}

	private void hide(int key, Widget w)
	{
		if (w != null && !w.isSelfHidden())
		{
			w.setHidden(true);
			ours.put(key, w);
			hiddenStale = true;
		}
	}

	/**
	 * Tabs whose button (stone) we are hiding now; the game still offers those. Read-only; the same instance until
	 * the hidden set changes.
	 */
	public Set<Tab> hidden()
	{
		if (hiddenStale)
		{
			hiddenStale = false;
			Set<Tab> out = EnumSet.noneOf(Tab.class);
			for (Integer key : ours.keySet())
			{
				if (key < ROW && key % 2 == 0)
				{
					out.add(Tab.ALL[key / 2]);
				}
			}
			hiddenTabs = out.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(out);
		}
		return hiddenTabs;
	}

	/** Whether we are currently hiding any tab buttons or icons (client thread). */
	boolean hasHiddenTabButtons()
	{
		return hasHiddenWidgets(false);
	}

	/** Whether we are currently hiding any empty stone row widgets (client thread). */
	boolean hasHiddenStoneRows()
	{
		return hasHiddenWidgets(true);
	}

	private boolean hasHiddenWidgets(boolean stoneRows)
	{
		if (gameTabs.topLevel() != top)
		{
			return false;
		}
		for (Map.Entry<Integer, Widget> entry : ours.entrySet())
		{
			int key = entry.getKey();
			Widget widget = entry.getValue();
			if ((key >= ROW) == stoneRows && widget == current(key) && widget.isSelfHidden())
			{
				return true;
			}
		}
		return false;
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
			Widget w = e.getValue();
			if (current(e.getKey()) == w && w.isSelfHidden())
			{
				w.setHidden(false);
			}
		}
		ours.clear();
		hiddenStale = true;
	}
}
