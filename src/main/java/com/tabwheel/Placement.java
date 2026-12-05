package com.tabwheel;

/** Where the wheel is drawn. The pick is always the flick from where the pointer was at the press. */
public enum Placement
{
	POINTER("At the pointer"),
	MINIMAP("Over the minimap");

	private final String label;

	Placement(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
