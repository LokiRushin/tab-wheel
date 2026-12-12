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
	 * Java on X11 (Linux, also Xwayland and the BSDs) numbers the side buttons X 8 / 9 as AWT 6 / 7, because it skips X's
	 * wheel buttons 4-7; X 6 / 7 (horizontal scroll: a tilted wheel, a two-finger sideways swipe) then arrive as AWT
	 * 4 / 5 presses. Windows and macOS report the side buttons as 4 / 5. Decided once.
	 */
	static final boolean X11 = x11(System.getProperty("os.name"));

	static boolean x11(String osName)
	{
		return osName != null && !osName.startsWith("Windows") && !osName.startsWith("Mac");
	}

	/** Whether an AWT button number is this button on this platform. */
	public boolean matches(int button)
	{
		return matches(button, X11);
	}

	/**
	 * Whether an AWT button number is this button: on X11 back = 6 and forward = 7 only (4 / 5 there are horizontal
	 * scroll), elsewhere back = 4 and forward = 5 only.
	 */
	public boolean matches(int button, boolean x11)
	{
		if (code == 0)
		{
			return false;
		}
		if (x11 && (code == 4 || code == 5))
		{
			return button == code + 2;
		}
		return button == code;
	}

	/**
	 * This button's number on either platform (4 or 6 for back, 5 or 7 for forward). With a side button chosen these are
	 * always swallowed, even when they do not start the wheel: an extra-button press the game sees counts as a left
	 * click and walks the character.
	 */
	public boolean anyPlatform(int button)
	{
		return matches(button, false) || matches(button, true);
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
