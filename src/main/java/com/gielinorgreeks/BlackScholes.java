package com.gielinorgreeks;

/**
 * Black-Scholes option pricing helpers.
 * Kept minimal for milestone 1; expanded later for GE option analytics.
 */
public final class BlackScholes
{
	private BlackScholes()
	{
	}

	/**
	 * Cumulative distribution function for the standard normal distribution.
	 */
	public static double normCdf(double x)
	{
		return 0.5 * (1.0 + erf(x / Math.sqrt(2.0)));
	}

	/**
	 * European call price under Black-Scholes.
	 *
	 * @param spot spot price
	 * @param strike strike price
	 * @param rate risk-free rate
	 * @param volatility annualized volatility
	 * @param timeYears time to expiry in years
	 */
	public static double callPrice(double spot, double strike, double rate, double volatility, double timeYears)
	{
		if (timeYears <= 0 || volatility <= 0)
		{
			return Math.max(0, spot - strike);
		}

		double d1 = d1(spot, strike, rate, volatility, timeYears);
		double d2 = d1 - volatility * Math.sqrt(timeYears);
		return spot * normCdf(d1) - strike * Math.exp(-rate * timeYears) * normCdf(d2);
	}

	/**
	 * European put price under Black-Scholes.
	 */
	public static double putPrice(double spot, double strike, double rate, double volatility, double timeYears)
	{
		if (timeYears <= 0 || volatility <= 0)
		{
			return Math.max(0, strike - spot);
		}

		double d1 = d1(spot, strike, rate, volatility, timeYears);
		double d2 = d1 - volatility * Math.sqrt(timeYears);
		return strike * Math.exp(-rate * timeYears) * normCdf(-d2) - spot * normCdf(-d1);
	}

	private static double d1(double spot, double strike, double rate, double volatility, double timeYears)
	{
		return (Math.log(spot / strike) + (rate + 0.5 * volatility * volatility) * timeYears)
			/ (volatility * Math.sqrt(timeYears));
	}

	/**
	 * Abramowitz and Stegun approximation for erf.
	 */
	private static double erf(double x)
	{
		double sign = x < 0 ? -1 : 1;
		x = Math.abs(x);

		double a1 = 0.254829592;
		double a2 = -0.284496736;
		double a3 = 1.421413741;
		double a4 = -1.453152027;
		double a5 = 1.061405429;
		double p = 0.3275911;

		double t = 1.0 / (1.0 + p * x);
		double y = 1.0 - (((((a5 * t + a4) * t) + a3) * t + a2) * t + a1) * t * Math.exp(-x * x);
		return sign * y;
	}
}
