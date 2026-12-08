package com.tabwheel;

import java.util.ArrayList;
import java.util.List;

/** A fixed-size history of Tab Wheel diagnostics. Entries carry no event payloads. */
final class ReportHistory
{
	static final int CAPACITY = 20;

	enum Event
	{
		SIDE_BUTTONS_BLOCKED("RuneLite is blocking the configured side button"),
		RELEASE_LOST("Mouse release lost; wheel closed"),
		NO_TAB("Gesture had no tab to open"),
		TAB_UNAVAILABLE("Selected tab was unavailable"),
		NO_TAB_LISTENER("Selected tab had no click listener"),
		MINIMAP_FALLBACK("Minimap unavailable; wheel used pointer placement"),
		CLIPBOARD_UNAVAILABLE("System clipboard unavailable");

		final String text;

		Event(String text)
		{
			this.text = text;
		}
	}

	private final Event[] events = new Event[CAPACITY];
	private int next;
	private int size;

	synchronized void record(Event event)
	{
		events[next] = event;
		next = (next + 1) % CAPACITY;
		size = Math.min(size + 1, CAPACITY);
	}

	synchronized List<Event> snapshot()
	{
		List<Event> result = new ArrayList<>(size);
		int first = (next + CAPACITY - size) % CAPACITY;
		for (int i = 0; i < size; i++)
		{
			result.add(events[(first + i) % CAPACITY]);
		}
		return result;
	}
}
