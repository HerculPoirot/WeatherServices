package com.weatherservices.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings under the {@code weather.*} prefix in application.properties.
 *
 * @param forecastUrl       Open-Meteo forecast endpoint (recent past and up to 16 days ahead)
 * @param archiveUrl        Open-Meteo historical archive endpoint (1940 until ~5 days ago)
 * @param geocodingUrl      Open-Meteo geocoding endpoint
 * @param archiveDelayDays  days before today from which on the archive has no data yet
 * @param forecastDays      how many days ahead (including today) forecasts are available
 * @param maxRangeDays      largest time frame a single request may cover
 * @param forecastCacheTtl  how long cached forecast days stay fresh in MongoDB
 */
@ConfigurationProperties(prefix = "weather")
public record WeatherProperties(
        @DefaultValue("https://api.open-meteo.com/v1/forecast") String forecastUrl,
        @DefaultValue("https://archive-api.open-meteo.com/v1/archive") String archiveUrl,
        @DefaultValue("https://geocoding-api.open-meteo.com/v1/search") String geocodingUrl,
        @DefaultValue("5") int archiveDelayDays,
        @DefaultValue("16") int forecastDays,
        @DefaultValue("366") int maxRangeDays,
        @DefaultValue("1h") Duration forecastCacheTtl) {
}
