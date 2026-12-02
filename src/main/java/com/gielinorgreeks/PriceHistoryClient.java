package com.gielinorgreeks;

import com.google.gson.Gson;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
 * Successful responses are cached per item for {@link #CACHE_TTL_MS}.
 */
@Slf4j
@Singleton
class PriceHistoryClient
{
	private static final String USER_AGENT = "gielinor-greeks RuneLite plugin - github.com/Anish1337";
	private static final String TIMESERIES_URL =
		"https://prices.runescape.wiki/api/v2/osrs/timeseries?id=%d&lookback=1y";
	private static final long CACHE_TTL_MS = 10L * 60L * 1000L;

	private final OkHttpClient okHttpClient;
	private final Gson gson;
	private final Map<Integer, CacheEntry> cache = new HashMap<>();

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
	 * Invokes {@code callback} with the series, or {@code null} on failure.
	 * Cache hits may invoke the callback on the calling thread; network responses
	 * invoke it on an OkHttp thread.
	 */
	void fetchAsync(int itemId, Consumer<List<PricePoint>> callback)
	{
		List<PricePoint> cached = getCached(itemId);
		if (cached != null)
		{
			log.debug("Price history cache hit for item {}", itemId);
			lastSeries = cached;
			callback.accept(cached);
			return;
		}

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
					putCache(itemId, series);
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

	private synchronized List<PricePoint> getCached(int itemId)
	{
		CacheEntry entry = cache.get(itemId);
		if (entry == null)
		{
			return null;
		}
		if (System.currentTimeMillis() >= entry.expiresAtMs)
		{
			cache.remove(itemId);
			return null;
		}
		return entry.series;
	}

	private synchronized void putCache(int itemId, List<PricePoint> series)
	{
		cache.put(itemId, new CacheEntry(series, System.currentTimeMillis() + CACHE_TTL_MS));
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

	private static final class CacheEntry
	{
		private final List<PricePoint> series;
		private final long expiresAtMs;

		private CacheEntry(List<PricePoint> series, long expiresAtMs)
		{
			this.series = series;
			this.expiresAtMs = expiresAtMs;
		}
	}
}
