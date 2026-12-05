package com.tabwheel;

/**
 * Alt+Tab memory over all side-panel tabs, fed with every change of varc 171 (the open panel, -1 = closed).
 * A tap of the shortcut jumps to {@link #jumpTarget()}.
 */
public final class TabHistory
{
	private int current = Integer.MIN_VALUE;
	private int lastOpen = -1;
	private int previousOpen = -1;

	public void onPanel(int panel)
	{
		if (panel == current)
		{
			return;
		}
		current = panel;
		if (panel >= 0 && panel != lastOpen)
		{
			previousOpen = lastOpen;
			lastOpen = panel;
		}
	}

	/** Panel open: the different tab open before it, else -1. Panel closed: the last open tab, else -1. */
	public int jumpTarget()
	{
		return current >= 0 ? previousOpen : lastOpen;
	}
}
