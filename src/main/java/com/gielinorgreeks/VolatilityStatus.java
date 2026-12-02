package com.gielinorgreeks;

/**
 * Reliability of a historical volatility estimate.
 */
public enum VolatilityStatus
{
	OK,
	LOW_PRICE,
	INSUFFICIENT_MOVEMENT,
	INSUFFICIENT_DATA;

	/**
	 * Short user-facing message for unreliable estimates.
	 */
	public String message()
	{
		switch (this)
		{
			case LOW_PRICE:
				return "Price too low for reliable volatility";
			case INSUFFICIENT_MOVEMENT:
				return "Insufficient price movement";
			case INSUFFICIENT_DATA:
				return "Not enough price history";
			case OK:
			default:
				return "";
		}
	}
}
