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

	private Volatility()
	{
	}

	/**
	 * Annualized historical volatility for a price series.
	 * <p>
	 * Uses log returns {@code r_i = ln(P_i / P_{i-1})} with actual time gaps
	 * {@code dt_i} in years (365-day year):
	 * {@code sqrt( sum(r_i^2 / dt_i) / (n - 1) )} where {@code n} is the number
	 * of price points (so the denominator equals the number of returns).
	 *
	 * @return annualized volatility as a decimal (e.g. 0.42 for 42%), or
	 * {@link Double#NaN} if the series is too short or invalid
	 */
	public static double annualized(List<PricePoint> series)
	{
		if (series == null || series.size() < 2)
		{
			return Double.NaN;
		}

		List<PricePoint> sorted = new ArrayList<>(series);
		sorted.sort(Comparator.comparingLong(PricePoint::getTimestampSeconds));

		double sum = 0.0;
		int returns = 0;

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
			sum += (logReturn * logReturn) / dtYears;
			returns++;
		}

		if (returns < 1)
		{
			return Double.NaN;
		}

		// n = number of price points contributing returns + 1 ≈ returns + 1,
		// so (n - 1) == returns when every consecutive pair is valid.
		return Math.sqrt(sum / returns);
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
}
