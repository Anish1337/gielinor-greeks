package com.gielinorgreeks;

import org.junit.Assert;
import org.junit.Test;

public class ExpectedRangeTest
{
	private static final double TOLERANCE = 1e-9;

	@Test
	public void rangeIsSymmetricInLogSpaceAroundMedian()
	{
		double spot = 1_400_000_000.0;
		double sigma = 0.20;
		double t = 30.0 / 365.0;

		double[] range = ExpectedRange.range90(spot, sigma, t);
		double median = spot * Math.exp(-0.5 * sigma * sigma * t);

		double logLower = Math.log(range[0]);
		double logUpper = Math.log(range[1]);
		double logMedian = Math.log(median);

		Assert.assertEquals(logMedian - logLower, logUpper - logMedian, TOLERANCE);
		Assert.assertTrue(range[0] < median);
		Assert.assertTrue(range[1] > median);
	}

	@Test
	public void probabilityAboveSpotIsSlightlyBelowHalf()
	{
		double spot = 1_400_000_000.0;
		double sigma = 0.15;
		double t = 7.0 / 365.0;

		double prob = ExpectedRange.probabilityAbove(spot, spot, sigma, t);
		Assert.assertTrue(prob < 0.5);
		Assert.assertTrue(prob > 0.4);

		double expected = BlackScholes.normCdf(-0.5 * sigma * Math.sqrt(t));
		Assert.assertEquals(expected, prob, TOLERANCE);
	}
}
