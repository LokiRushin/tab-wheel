package com.tabwheel;

/** Which slice a flick points at. Slice 0 is straight up; slices go clockwise, each centred on i * 360 / n. */
public final class WheelMath
{
	/** Flicks shorter than this (canvas pixels) pick nothing. */
	public static final double DEAD_PX = 15;

	private WheelMath()
	{
	}

	/** @return the slice index, or -1 inside the dead zone or when there are no slices */
	public static int pick(double dx, double dy, int n, double dead)
	{
		if (n <= 0 || dx * dx + dy * dy <= dead * dead)
		{
			return -1;
		}
		double step = 360.0 / n;
		double th = Math.toDegrees(Math.atan2(dx, -dy)); // 0 = up, clockwise (screen y grows down)
		return (int) Math.floor((th + 360 + step / 2) / step) % n;
	}

	/** Centre angle of slice i in degrees, 0 = up, clockwise. */
	public static double centreDeg(int i, int n)
	{
		return i * 360.0 / n;
	}
}
