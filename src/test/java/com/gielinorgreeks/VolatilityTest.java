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
		Assert.assertEquals(31, last30.size());
		Assert.assertEquals(t0 + 29 * DAY, last30.get(0).getTimestampSeconds());
		Assert.assertEquals(t0 + 59 * DAY, last30.get(last30.size() - 1).getTimestampSeconds());
	}

	@Test
	public void lowPriceSeriesIsUnreliable()
	{
		List<PricePoint> series = oscillating(5.0, 6.0, 40);
		VolatilityEstimate estimate = Volatility.estimate(series, 6.0);
		Assert.assertEquals(VolatilityStatus.LOW_PRICE, estimate.getStatus());
		Assert.assertTrue(Double.isNaN(estimate.getValue()));
	}

	@Test
	public void flatSeriesHasInsufficientMovement()
	{
		List<PricePoint> series = new ArrayList<>();
		long t0 = 1_700_000_000L;
		for (int i = 0; i < 40; i++)
		{
			series.add(new PricePoint(t0 + i * DAY, 50_000.0));
		}

		VolatilityEstimate estimate = Volatility.estimate(series, 50_000.0);
		Assert.assertEquals(VolatilityStatus.INSUFFICIENT_MOVEMENT, estimate.getStatus());
	}

	@Test
	public void shortSeriesHasInsufficientData()
	{
		List<PricePoint> series = oscillating(10_000.0, 10_500.0, 10);
		VolatilityEstimate estimate = Volatility.estimate(series, 10_000.0);
		Assert.assertEquals(VolatilityStatus.INSUFFICIENT_DATA, estimate.getStatus());
	}

	private static List<PricePoint> oscillating(double a, double b, int points)
	{
		List<PricePoint> series = new ArrayList<>();
		long t0 = 1_700_000_000L;
		for (int i = 0; i < points; i++)
		{
			series.add(new PricePoint(t0 + i * DAY, i % 2 == 0 ? a : b));
		}
		return series;
	}
}
