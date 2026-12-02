package com.gielinorgreeks;

/**
 * A single price observation used for volatility calculations.
 */
public final class PricePoint
{
	private final long timestampSeconds;
	private final double price;

	public PricePoint(long timestampSeconds, double price)
	{
		this.timestampSeconds = timestampSeconds;
		this.price = price;
	}

	public long getTimestampSeconds()
	{
		return timestampSeconds;
	}

	public double getPrice()
	{
		return price;
	}
}
