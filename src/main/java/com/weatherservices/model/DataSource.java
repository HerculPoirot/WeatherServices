package com.weatherservices.model;

/** Where a day's values come from. Historical days never change, forecasts are refreshed. */
public enum DataSource {
    HISTORICAL,
    FORECAST
}
