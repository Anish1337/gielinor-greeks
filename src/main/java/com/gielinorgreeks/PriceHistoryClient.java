package com.gielinorgreeks;

import com.google.gson.Gson;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Fetches OSRS Wiki GE price history via OkHttp.
 */
@Slf4j
@Singleton
class PriceHistoryClient
{
	private static final String USER_AGENT = "gielinor-greeks RuneLite plugin - github.com/Anish1337";
	private static final String TIMESERIES_URL =
		"https://prices.runescape.wiki/api/v2/osrs/timeseries?id=%d&lookback=1y";

	private final OkHttpClient okHttpClient;
	private final Gson gson;

	private Call inFlight;
	private List<PricePoint> lastSeries;

	@Inject
	PriceHistoryClient(OkHttpClient okHttpClient, Gson gson)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
	}

	/**
	 * Asynchronously fetch 1y price history for an item.
	 * Invokes {@code callback} on an OkHttp thread with the series, or {@code null} on failure.
	 */
	void fetchAsync(int itemId, Consumer<List<PricePoint>> callback)
	{
		cancelInFlight();

		Request request = new Request.Builder()
			.url(String.format(TIMESERIES_URL, itemId))
			.header("User-Agent", USER_AGENT)
			.get()
			.build();

		Call call = okHttpClient.newCall(request);
		inFlight = call;

		call.enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				if (call.isCanceled())
				{
					return;
				}
				log.debug("Price history request failed for item {}", itemId, e);
				lastSeries = null;
				callback.accept(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				if (call.isCanceled())
				{
					response.close();
					return;
				}

				try (ResponseBody body = response.body())
				{
					if (!response.isSuccessful() || body == null)
					{
						log.debug("Price history HTTP {} for item {}", response.code(), itemId);
						lastSeries = null;
						callback.accept(null);
						return;
					}

					WikiTimeseriesResponse parsed = gson.fromJson(body.charStream(), WikiTimeseriesResponse.class);
					List<PricePoint> series = toPriceSeries(parsed);
					lastSeries = series;
					callback.accept(series);
				}
				catch (RuntimeException e)
				{
					log.debug("Failed to parse price history for item {}", itemId, e);
					lastSeries = null;
					callback.accept(null);
				}
			}
		});
	}

	void cancelInFlight()
	{
		Call call = inFlight;
		if (call != null)
		{
			call.cancel();
			inFlight = null;
		}
	}

	List<PricePoint> getLastSeries()
	{
		return lastSeries;
	}

	static List<PricePoint> toPriceSeries(WikiTimeseriesResponse response)
	{
		if (response == null || response.data == null)
		{
			return List.of();
		}

		List<PricePoint> series = new ArrayList<>();
		for (WikiTimeseriesPoint point : response.data)
		{
			if (point == null)
			{
				continue;
			}

			Double price = resolvePrice(point.avgHighPrice, point.avgLowPrice);
			if (price == null)
			{
				continue;
			}

			series.add(new PricePoint(point.timestamp, price));
		}

		series.sort(Comparator.comparingLong(PricePoint::getTimestampSeconds));
		return series;
	}

	static Double resolvePrice(Double high, Double low)
	{
		if (high != null && low != null)
		{
			// Explicit double arithmetic — avoid integer truncation (e.g. (6+5)/2 → 5).
			return (high.doubleValue() + low.doubleValue()) / 2.0;
		}
		if (high != null)
		{
			return high;
		}
		if (low != null)
		{
			return low;
		}
		return null;
	}
}
