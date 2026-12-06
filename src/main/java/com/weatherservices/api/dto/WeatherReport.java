package com.weatherservices.api.dto;

import java.time.LocalDate;
import java.util.List;

/** Response of {@code GET /api/weather}: every day of the requested time frame plus a summary. */
public record WeatherReport(
        double latitude,
        double longitude,
        String timezone,
        LocalDate startDate,
        LocalDate endDate,
        UnitLabels units,
        WeatherSummary summary,
        List<DayWeather> days) {

    public record UnitLabels(String system, String temperature, String windSpeed, String precipitation) {
    }
}
