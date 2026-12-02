package com.gielinorgreeks;

import java.util.List;

/**
 * Response body from the OSRS Wiki prices timeseries API.
 */
class WikiTimeseriesResponse
{
	List<WikiTimeseriesPoint> data;
	int itemId;
	long startTimestamp;
	long endTimestamp;
	int timestep;
}
