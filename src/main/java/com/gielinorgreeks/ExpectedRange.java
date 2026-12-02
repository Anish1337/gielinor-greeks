package com.gielinorgreeks;

/**
 * Driftless lognormal expected price ranges and target probabilities.
 * Pure math — no RuneLite dependencies.
 */
public final class ExpectedRange
{
	/** z for a central 90% interval of the standard normal. */
	public static final double Z_90 = 1.645;

	private ExpectedRange()
	{
	}

	/**
	 * 90% price range under a driftless geometric Brownian motion:
	 * {@code S · exp(−σ²T/2 ± z·σ·√T)} with {@code z = 1.645}.
	 *
	 * @return {@code [lower, upper]}
	 */
	public static double[] range90(double spot, double sigma, double timeYears)
	{
		if (spot <= 0 || sigma < 0 || timeYears < 0)
		{
			return new double[] {Double.NaN, Double.NaN};
		}

		double drift = -0.5 * sigma * sigma * timeYears;
		double spread = Z_90 * sigma * Math.sqrt(timeYears);
		double lower = spot * Math.exp(drift - spread);
		double upper = spot * Math.exp(drift + spread);
		return new double[] {lower, upper};
	}

	/**
	 * {@code P(price > target)} at horizon {@code timeYears}:
	 * {@code N(d2)} with {@code d2 = (ln(S/X) − σ²T/2) / (σ√T)}.
	 */
	public static double probabilityAbove(double spot, double target, double sigma, double timeYears)
	{
		if (spot <= 0 || target <= 0 || sigma <= 0 || timeYears <= 0)
		{
			return Double.NaN;
		}

		double d2 = (Math.log(spot / target) - 0.5 * sigma * sigma * timeYears)
			/ (sigma * Math.sqrt(timeYears));
		return BlackScholes.normCdf(d2);
	}
}
