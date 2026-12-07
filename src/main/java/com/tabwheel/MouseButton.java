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

	/**
	 * Whether an AWT button number is this button. The side buttons are 4 / 5 on Windows and macOS, but on Linux (X11
	 * and Xwayland) Java skips X's wheel buttons 4-7, so the side buttons X 8 / 9 arrive as 6 / 7.
	 */
	public boolean matches(int button)
	{
		if (code == 0)
		{
			return false;
		}
		return button == code || (code == 4 && button == 6) || (code == 5 && button == 7);
	}

	/** A side button on any platform (4 / 5, or 6 / 7 on Linux). */
	public static boolean side(int button)
	{
		return button >= 4 && button <= 7;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
