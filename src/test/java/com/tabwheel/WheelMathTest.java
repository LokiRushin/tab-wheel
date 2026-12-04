package com.tabwheel;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WheelMathTest
{
	@Test
	public void everySliceCentrePicksThatSlice()
	{
		for (int n = 1; n <= 14; n++)
		{
			for (int i = 0; i < n; i++)
			{
				double c = Math.toRadians(WheelMath.centreDeg(i, n));
				assertEquals("n=" + n + " i=" + i, i, WheelMath.pick(Math.sin(c) * 50, -Math.cos(c) * 50, n, 15));
			}
		}
	}

	@Test
	public void fourSlicesClockwiseFromTop()
	{
		assertEquals(0, WheelMath.pick(0, -50, 4, 15));
		assertEquals(1, WheelMath.pick(50, 0, 4, 15));
		assertEquals(2, WheelMath.pick(0, 50, 4, 15));
		assertEquals(3, WheelMath.pick(-50, 0, 4, 15));
	}

	@Test
	public void deadZoneAndNoSlices()
	{
		assertEquals(-1, WheelMath.pick(10, 0, 4, 15));
		assertEquals(-1, WheelMath.pick(5, 5, 0, 15));
	}

	@Test
	public void justLeftOfTopIsLastSlice()
	{
		assertEquals(3, WheelMath.pick(-60, -50, 4, 15));
		assertEquals(0, WheelMath.pick(-40, -50, 4, 15));
	}
}
