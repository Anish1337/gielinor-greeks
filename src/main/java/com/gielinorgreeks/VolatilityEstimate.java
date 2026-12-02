package com.gielinorgreeks;

/**
 * Annualized volatility with a reliability status.
 */
public final class VolatilityEstimate
{
	private final VolatilityStatus status;
	private final double value;

	public VolatilityEstimate(VolatilityStatus status, double value)
	{
		this.status = status;
		this.value = value;
	}

	public VolatilityStatus getStatus()
	{
		return status;
	}

	/**
	 * Annualized volatility as a decimal when {@link #getStatus()} is {@link VolatilityStatus#OK},
	 * otherwise {@link Double#NaN}.
	 */
	public double getValue()
	{
		return value;
	}

	public boolean isOk()
	{
		return status == VolatilityStatus.OK;
	}
}
