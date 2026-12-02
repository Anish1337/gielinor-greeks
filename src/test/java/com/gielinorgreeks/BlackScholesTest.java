package com.gielinorgreeks;

import org.junit.Assert;
import org.junit.Test;

public class BlackScholesTest
{
	private static final double TOLERANCE = 1e-4;

	@Test
	public void callPriceMatchesKnownValue()
	{
		// Spot 100, strike 100, r=0.05, sigma=0.2, T=1
		double price = BlackScholes.callPrice(100, 100, 0.05, 0.2, 1.0);
		Assert.assertEquals(10.4506, price, TOLERANCE);
	}

	@Test
	public void putPriceMatchesKnownValue()
	{
		double price = BlackScholes.putPrice(100, 100, 0.05, 0.2, 1.0);
		Assert.assertEquals(5.5735, price, TOLERANCE);
	}

	@Test
	public void expiredCallIsIntrinsicValue()
	{
		Assert.assertEquals(10.0, BlackScholes.callPrice(110, 100, 0.05, 0.2, 0), TOLERANCE);
		Assert.assertEquals(0.0, BlackScholes.callPrice(90, 100, 0.05, 0.2, 0), TOLERANCE);
	}
}
