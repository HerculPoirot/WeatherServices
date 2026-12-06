package com.weatherservices.api.dto;

import java.time.LocalDate;

import com.weatherservices.model.WeatherCondition;

/** Aggregates over the whole requested time frame. Values are null when no day had data. */
public record WeatherSummary(
        int dayCount,
        int historicalDays,
        int forecastDays,
        Double averageTemperature,
        DatedValue highestTemperature,
        DatedValue lowestTemperature,
        Double totalPrecipitation,
        int wetDays,
        DatedValue strongestWind,
        WeatherCondition mostCommonCondition) {

    public record DatedValue(double value, LocalDate date) {
    }
}
