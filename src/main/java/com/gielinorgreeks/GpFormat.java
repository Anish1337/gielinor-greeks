package com.gielinorgreeks;

/**
 * Compact GP formatting for large values (1.33B, 450.2M, 12.5K).
 */
public final class GpFormat
{
	private GpFormat()
	{
	}

	public static String compact(double value)
	{
		if (Double.isNaN(value) || Double.isInfinite(value))
		{
			return "n/a";
		}

		double abs = Math.abs(value);
		String suffix;
		double scaled;

		if (abs >= 1_000_000_000d)
		{
			scaled = value / 1_000_000_000d;
			suffix = "B";
		}
		else if (abs >= 1_000_000d)
		{
			scaled = value / 1_000_000d;
			suffix = "M";
		}
		else if (abs >= 1_000d)
		{
			scaled = value / 1_000d;
			suffix = "K";
		}
		else
		{
			return String.format("%,.0f", value);
		}

		String number = String.format("%.2f", scaled);
		if (number.indexOf('.') >= 0)
		{
			number = number.replaceAll("0+$", "").replaceAll("\\.$", "");
		}
		return number + suffix;
	}
}
