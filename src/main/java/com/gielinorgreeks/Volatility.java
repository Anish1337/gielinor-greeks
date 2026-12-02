package com.gielinorgreeks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Historical volatility helpers. Pure math — no RuneLite dependencies.
 */
public final class Volatility
{
	private static final double SECONDS_PER_YEAR = 365.0 * 24.0 * 60.0 * 60.0;
	private static final long SECONDS_PER_DAY = 24L * 60L * 60L;
	private static final double LOW_PRICE_THRESHOLD = 1_000.0;
	private static final int MIN_PRICE_POINTS = 20;
	private static final int MIN_NONZERO_RETURNS = 10;
	private static final double RETURN_EPSILON = 1e-12;

	private Volatility()
	{
	}

	/**
	 * Annualized historical volatility for a price series (no reliability checks).
	 * Prefer {@link #estimate(List, double)} for UI display.
	 */
	public static double annualized(List<PricePoint> series)
	{
		Stats stats = computeStats(series);
		if (stats == null || stats.returns < 1)
		{
			return Double.NaN;
		}
		return Math.sqrt(stats.sumScaled / stats.returns);
	}

	/**
	 * Annualized volatility with reliability status for the given window.
	 *
	 * @param series price points in the window (already filtered, e.g. last 30d)
	 * @param currentPrice current GE price used for the LOW_PRICE check
	 */
	public static VolatilityEstimate estimate(List<PricePoint> series, double currentPrice)
	{
		if (currentPrice > 0 && currentPrice < LOW_PRICE_THRESHOLD)
		{
			return new VolatilityEstimate(VolatilityStatus.LOW_PRICE, Double.NaN);
		}

		Stats stats = computeStats(series);
		if (stats == null || stats.validPoints < MIN_PRICE_POINTS)
		{
			return new VolatilityEstimate(VolatilityStatus.INSUFFICIENT_DATA, Double.NaN);
		}

		if (stats.nonzeroReturns < MIN_NONZERO_RETURNS)
		{
			return new VolatilityEstimate(VolatilityStatus.INSUFFICIENT_MOVEMENT, Double.NaN);
		}

		if (stats.returns < 1)
		{
			return new VolatilityEstimate(VolatilityStatus.INSUFFICIENT_DATA, Double.NaN);
		}

		double value = Math.sqrt(stats.sumScaled / stats.returns);
		return new VolatilityEstimate(VolatilityStatus.OK, value);
	}

	/**
	 * Returns the subset of points within {@code days} of the newest timestamp.
	 */
	public static List<PricePoint> lastDays(List<PricePoint> series, int days)
	{
		if (series == null || series.isEmpty() || days <= 0)
		{
			return List.of();
		}

		long newest = Long.MIN_VALUE;
		for (PricePoint point : series)
		{
			newest = Math.max(newest, point.getTimestampSeconds());
		}

		long cutoff = newest - (long) days * SECONDS_PER_DAY;
		List<PricePoint> filtered = new ArrayList<>();
		for (PricePoint point : series)
		{
			if (point.getTimestampSeconds() >= cutoff)
			{
				filtered.add(point);
			}
		}

		filtered.sort(Comparator.comparingLong(PricePoint::getTimestampSeconds));
		return filtered;
	}

	private static Stats computeStats(List<PricePoint> series)
	{
		if (series == null || series.isEmpty())
		{
			return null;
		}

		List<PricePoint> sorted = new ArrayList<>(series);
		sorted.sort(Comparator.comparingLong(PricePoint::getTimestampSeconds));

		int validPoints = 0;
		for (PricePoint point : sorted)
		{
			if (point.getPrice() > 0)
			{
				validPoints++;
			}
		}

		double sumScaled = 0.0;
		int returns = 0;
		int nonzeroReturns = 0;

		for (int i = 1; i < sorted.size(); i++)
		{
			PricePoint prev = sorted.get(i - 1);
			PricePoint curr = sorted.get(i);

			if (prev.getPrice() <= 0 || curr.getPrice() <= 0)
			{
				continue;
			}

			long dtSeconds = curr.getTimestampSeconds() - prev.getTimestampSeconds();
			if (dtSeconds <= 0)
			{
				continue;
			}

			double dtYears = dtSeconds / SECONDS_PER_YEAR;
			double logReturn = Math.log(curr.getPrice() / prev.getPrice());
			sumScaled += (logReturn * logReturn) / dtYears;
			returns++;
			if (Math.abs(logReturn) > RETURN_EPSILON)
			{
				nonzeroReturns++;
			}
		}

		return new Stats(validPoints, returns, nonzeroReturns, sumScaled);
	}

	private static final class Stats
	{
		private final int validPoints;
		private final int returns;
		private final int nonzeroReturns;
		private final double sumScaled;

		private Stats(int validPoints, int returns, int nonzeroReturns, double sumScaled)
		{
			this.validPoints = validPoints;
			this.returns = returns;
			this.nonzeroReturns = nonzeroReturns;
			this.sumScaled = sumScaled;
		}
	}
}
