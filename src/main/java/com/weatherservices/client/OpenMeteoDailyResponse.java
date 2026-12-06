package com.weatherservices.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Daily section of an Open-Meteo forecast/archive response. Every list is aligned with {@code time}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenMeteoDailyResponse(
        double latitude,
        double longitude,
        String timezone,
        Daily daily) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Daily(
            List<String> time,
            @JsonProperty("weather_code") List<Integer> weatherCode,
            @JsonProperty("temperature_2m_max") List<Double> temperatureMax,
            @JsonProperty("temperature_2m_min") List<Double> temperatureMin,
            @JsonProperty("apparent_temperature_max") List<Double> apparentTemperatureMax,
            @JsonProperty("apparent_temperature_min") List<Double> apparentTemperatureMin,
            @JsonProperty("precipitation_sum") List<Double> precipitationSum,
            @JsonProperty("wind_speed_10m_max") List<Double> windSpeedMax,
            List<String> sunrise,
            List<String> sunset) {
    }
}
