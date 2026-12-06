package com.weatherservices.api.dto;

import java.time.LocalDate;

import com.weatherservices.model.DailyWeather;
import com.weatherservices.model.DataSource;
import com.weatherservices.model.WeatherCondition;

public record DayWeather(
        LocalDate date,
        DataSource source,
        WeatherCondition condition,
        Double temperatureMax,
        Double temperatureMin,
        Double apparentTemperatureMax,
        Double apparentTemperatureMin,
        Double precipitationSum,
        Double windSpeedMax,
        String sunrise,
        String sunset) {

    public static DayWeather from(DailyWeather d) {
        return new DayWeather(
                LocalDate.parse(d.getDate()),
                d.getSource(),
                WeatherCondition.of(d.getWeatherCode()),
                d.getTemperatureMax(),
                d.getTemperatureMin(),
                d.getApparentTemperatureMax(),
                d.getApparentTemperatureMin(),
                d.getPrecipitationSum(),
                d.getWindSpeedMax(),
                d.getSunrise(),
                d.getSunset());
    }
}
