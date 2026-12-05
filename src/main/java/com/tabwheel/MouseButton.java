package com.tabwheel;

/** The mouse button that holds the wheel open (AWT button numbers). */
public enum MouseButton
{
	NONE(0, "None"),
	MIDDLE(2, "Middle"),
	BACK(4, "Back (side)"),
	FORWARD(5, "Forward (side)");

	private final int code;
	private final String label;

	MouseButton(int code, String label)
	{
		this.code = code;
		this.label = label;
	}

	public int code()
	{
		return code;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
