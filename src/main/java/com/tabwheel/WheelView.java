package com.tabwheel;

import java.util.Collections;
import java.util.List;

/** One frame's worth of wheel, immutable: safe to hand from the controller to the overlay. */
public final class WheelView
{
	public final int cx;
	public final int cy;
	public final int radius;
	public final List<Tab> slices;
	/** Per slice: the game offers this tab now (greyed otherwise). Treat as read-only. */
	public final boolean[] usable;
	/** The slice under the pointer, -1 = the middle. */
	public final int hover;
	/** The open side panel's tab, or null. */
	public final Tab open;

	public WheelView(int cx, int cy, int radius, List<Tab> slices, boolean[] usable, int hover, Tab open)
	{
		this.cx = cx;
		this.cy = cy;
		this.radius = radius;
		this.slices = Collections.unmodifiableList(slices);
		this.usable = usable.clone();
		this.hover = hover;
		this.open = open;
	}
}
