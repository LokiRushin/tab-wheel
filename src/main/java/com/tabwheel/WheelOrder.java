package com.tabwheel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Which tabs are on the wheel, and in what order, as one config string:
 * {@code combat,skills,-inventory,...}. A leading {@code -} means the tab is listed but not on the wheel.
 * Unknown or repeated names are dropped; tabs missing from the string are added at the end, off.
 * A string with no usable names gives the default (all 14 on, game order).
 */
public final class WheelOrder
{
	public static final class Entry
	{
		public final Tab tab;
		public final boolean on;

		public Entry(Tab tab, boolean on)
		{
			this.tab = tab;
			this.on = on;
		}

		@Override
		public boolean equals(Object o)
		{
			if (!(o instanceof Entry))
			{
				return false;
			}
			Entry e = (Entry) o;
			return tab == e.tab && on == e.on;
		}

		@Override
		public int hashCode()
		{
			return Objects.hash(tab, on);
		}

		@Override
		public String toString()
		{
			return (on ? "" : "-") + tab.key();
		}
	}

	public static final String DEFAULT = format(defaults());

	private WheelOrder()
	{
	}

	private static List<Entry> defaults()
	{
		List<Entry> out = new ArrayList<>();
		for (Tab t : Tab.values())
		{
			out.add(new Entry(t, true));
		}
		return out;
	}

	public static List<Entry> parse(String s)
	{
		List<Entry> out = new ArrayList<>();
		Set<Tab> seen = EnumSet.noneOf(Tab.class);
		if (s != null)
		{
			for (String raw : s.split(","))
			{
				String tok = raw.trim();
				boolean on = true;
				if (tok.startsWith("-"))
				{
					on = false;
					tok = tok.substring(1);
				}
				Tab t = Tab.byKey(tok);
				if (t != null && seen.add(t))
				{
					out.add(new Entry(t, on));
				}
			}
		}
		if (out.isEmpty())
		{
			return Collections.unmodifiableList(defaults());
		}
		for (Tab t : Tab.values())
		{
			if (!seen.contains(t))
			{
				out.add(new Entry(t, false));
			}
		}
		return Collections.unmodifiableList(out);
	}

	public static String format(List<Entry> entries)
	{
		StringBuilder sb = new StringBuilder();
		for (Entry e : entries)
		{
			if (sb.length() > 0)
			{
				sb.append(',');
			}
			sb.append(e);
		}
		return sb.toString();
	}

	/** Moves an entry to its final index in a copy, or returns the original list for a no-op. */
	static List<Entry> move(List<Entry> entries, int from, int to)
	{
		int size = entries.size();
		if (from == to || from < 0 || from >= size || to < 0 || to >= size)
		{
			return entries;
		}
		List<Entry> reordered = new ArrayList<>(entries);
		Entry entry = reordered.remove(from);
		reordered.add(to, entry);
		return reordered;
	}

	/**
	 * The order string with one tab switched on or off, its place in the order kept (the settings tick boxes).
	 * Returns the string unchanged when the tab already has that state.
	 */
	public static String withTab(String order, Tab tab, boolean on)
	{
		List<Entry> list = new ArrayList<>(parse(order));
		for (int i = 0; i < list.size(); i++)
		{
			Entry e = list.get(i);
			if (e.tab == tab)
			{
				if (e.on == on)
				{
					return order;
				}
				list.set(i, new Entry(tab, on));
			}
		}
		return format(list);
	}

	public static List<Tab> enabled(List<Entry> entries)
	{
		List<Tab> out = new ArrayList<>();
		for (Entry e : entries)
		{
			if (e.on)
			{
				out.add(e.tab);
			}
		}
		return out;
	}
}
