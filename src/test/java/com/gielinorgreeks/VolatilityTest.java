package com.gielinorgreeks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class VolatilityTest
{
	private static final long DAY = 24L * 60L * 60L;
	private static final double TOLERANCE = 1e-9;

	@Test
	public void constantPriceSeriesGivesZeroVolatility()
	{
		List<PricePoint> series = new ArrayList<>();
		long t0 = 1_700_000_000L;
		for (int i = 0; i < 60; i++)
		{
			series.add(new PricePoint(t0 + i * DAY, 1000.0));
		}

		Assert.assertEquals(0.0, Volatility.annualized(series), TOLERANCE);
	}

	@Test
	public void syntheticDailyReturnsMatchExpectedAnnualizedVol()
	{
		// Constant daily log return r; with dt = 1/365 years,
		// annualized vol = |r| * sqrt(365).
		double dailyLogReturn = 0.01;
		double expected = Math.abs(dailyLogReturn) * Math.sqrt(365.0);

		List<PricePoint> series = new ArrayList<>();
		long t0 = 1_700_000_000L;
		double price = 100.0;
		series.add(new PricePoint(t0, price));
		for (int i = 1; i <= 100; i++)
		{
			price *= Math.exp(dailyLogReturn);
			series.add(new PricePoint(t0 + i * DAY, price));
		}

		Assert.assertEquals(expected, Volatility.annualized(series), 1e-9);
	}

	@Test
	public void tooShortSeriesIsNaN()
	{
		Assert.assertTrue(Double.isNaN(Volatility.annualized(List.of())));
		Assert.assertTrue(Double.isNaN(Volatility.annualized(
			List.of(new PricePoint(0, 100.0)))));
	}

	@Test
	public void lastDaysFiltersToWindow()
	{
		long t0 = 1_700_000_000L;
		List<PricePoint> series = new ArrayList<>();
		for (int i = 0; i < 60; i++)
		{
			series.add(new PricePoint(t0 + i * DAY, 100.0 + i));
		}

		List<PricePoint> last30 = Volatility.lastDays(series, 30);
		// newest = t0+59d; cutoff = newest-30d = t0+29d → points i=29..59
		Assert.assertEquals(31, last30.size());
		Assert.assertEquals(t0 + 29 * DAY, last30.get(0).getTimestampSeconds());
		Assert.assertEquals(t0 + 59 * DAY, last30.get(last30.size() - 1).getTimestampSeconds());
	}
}
