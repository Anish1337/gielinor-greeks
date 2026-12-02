package com.gielinorgreeks;

/**
 * One timestep from the OSRS Wiki prices timeseries API.
 * Field names match the JSON exactly. Average prices are doubles
 * because the API returns fractional mid-step averages.
 */
class WikiTimeseriesPoint
{
	long timestamp;
	Double avgHighPrice;
	Double avgLowPrice;
	Integer highPriceVolume;
	Integer lowPriceVolume;
}
