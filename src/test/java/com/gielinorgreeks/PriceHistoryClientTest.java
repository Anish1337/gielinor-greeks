package com.gielinorgreeks;

import java.util.List;
import org.junit.Assert;
import org.junit.Test;

public class PriceHistoryClientTest
{
	@Test
	public void resolvePriceUsesMidpointWhenBothPresent()
	{
		Assert.assertEquals(150.0, PriceHistoryClient.resolvePrice(100.0, 200.0), 1e-9);
		// Odd sum must not truncate like integer division would.
		Assert.assertEquals(5.5, PriceHistoryClient.resolvePrice(6.0, 5.0), 1e-9);
	}

	@Test
	public void resolvePriceFallsBackToSingleSide()
	{
		Assert.assertEquals(100.0, PriceHistoryClient.resolvePrice(100.0, null), 1e-9);
		Assert.assertEquals(200.0, PriceHistoryClient.resolvePrice(null, 200.0), 1e-9);
		Assert.assertNull(PriceHistoryClient.resolvePrice(null, null));
	}

	@Test
	public void toPriceSeriesSkipsEmptyPointsAndSorts()
	{
		WikiTimeseriesResponse response = new WikiTimeseriesResponse();
		WikiTimeseriesPoint a = new WikiTimeseriesPoint();
		a.timestamp = 200;
		a.avgHighPrice = 110.5;
		a.avgLowPrice = 89.5;

		WikiTimeseriesPoint b = new WikiTimeseriesPoint();
		b.timestamp = 100;
		b.avgHighPrice = null;
		b.avgLowPrice = null;

		WikiTimeseriesPoint c = new WikiTimeseriesPoint();
		c.timestamp = 50;
		c.avgHighPrice = 40.0;
		c.avgLowPrice = null;

		response.data = List.of(a, b, c);

		List<PricePoint> series = PriceHistoryClient.toPriceSeries(response);
		Assert.assertEquals(2, series.size());
		Assert.assertEquals(50, series.get(0).getTimestampSeconds());
		Assert.assertEquals(40.0, series.get(0).getPrice(), 1e-9);
		Assert.assertEquals(200, series.get(1).getTimestampSeconds());
		Assert.assertEquals(100.0, series.get(1).getPrice(), 1e-9);
	}
}
