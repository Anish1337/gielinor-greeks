package com.gielinorgreeks;

import org.junit.Assert;
import org.junit.Test;

public class GpFormatTest
{
	@Test
	public void formatsCompactUnits()
	{
		Assert.assertEquals("1.33B", GpFormat.compact(1_330_000_000d));
		Assert.assertEquals("450.2M", GpFormat.compact(450_200_000d));
		Assert.assertEquals("12.5K", GpFormat.compact(12_500d));
		Assert.assertEquals("999", GpFormat.compact(999d));
	}
}
