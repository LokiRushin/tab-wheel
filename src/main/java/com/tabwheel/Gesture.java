package com.tabwheel;

/**
 * One hold of the shortcut: press, moves, release. Pure and not thread-safe (the caller locks).
 * The pick is the direction from the press point to the release point, measured whether or not the wheel
 * has become visible yet, so a fast flick works. A release inside the dead zone within {@link #TAP_MS} is a
 * tap (jump back); after a longer hold it does nothing.
 */
public final class Gesture
{
	public static final long SHOW_DELAY_MS = 100;
	public static final long TAP_MS = 250;

	public enum Kind
	{
		NONE, PICK, JUMP_BACK
	}

	public static final class Outcome
	{
		static final Outcome NONE = new Outcome(Kind.NONE, -1);
		static final Outcome JUMP_BACK = new Outcome(Kind.JUMP_BACK, -1);

		public final Kind kind;
		public final int index;

		Outcome(Kind kind, int index)
		{
			this.kind = kind;
			this.index = index;
		}

		@Override
		public String toString()
		{
			return kind + (kind == Kind.PICK ? " " + index : "");
		}
	}

	private boolean active;
	private long pressMs;
	private int px;
	private int py;
	private int slices;
	private int hover = -1;

	/** @return false (and nothing changes) if a hold is already active, e.g. key auto-repeat */
	public boolean press(long ms, int x, int y, int slices)
	{
		if (active)
		{
			return false;
		}
		active = true;
		pressMs = ms;
		px = x;
		py = y;
		this.slices = slices;
		hover = -1;
		return true;
	}

	public void move(int x, int y)
	{
		if (active)
		{
			hover = WheelMath.pick(x - px, y - py, slices, WheelMath.DEAD_PX);
		}
	}

	public boolean active()
	{
		return active;
	}

	public boolean visible(long ms)
	{
		return active && ms - pressMs >= SHOW_DELAY_MS;
	}

	public int hover()
	{
		return active ? hover : -1;
	}

	public int pressX()
	{
		return px;
	}

	public int pressY()
	{
		return py;
	}

	public Outcome release(long ms, int x, int y)
	{
		if (!active)
		{
			return Outcome.NONE;
		}
		active = false;
		hover = -1;
		int i = WheelMath.pick(x - px, y - py, slices, WheelMath.DEAD_PX);
		if (i >= 0)
		{
			return new Outcome(Kind.PICK, i);
		}
		return ms - pressMs <= TAP_MS ? Outcome.JUMP_BACK : Outcome.NONE;
	}

	public void cancel()
	{
		active = false;
		hover = -1;
	}
}
