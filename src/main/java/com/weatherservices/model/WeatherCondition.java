package com.weatherservices.model;

/**
 * Human readable form of a WMO weather interpretation code as used by Open-Meteo.
 * See https://open-meteo.com/en/docs (section "WMO Weather interpretation codes").
 */
public record WeatherCondition(int code, String description, String icon) {

    public static WeatherCondition of(Integer code) {
        if (code == null) return new WeatherCondition(-1, "Unknown", "❔");
        return switch (code) {
            case 0 -> new WeatherCondition(code, "Clear sky", "☀️");
            case 1 -> new WeatherCondition(code, "Mainly clear", "🌤️");
            case 2 -> new WeatherCondition(code, "Partly cloudy", "⛅");
            case 3 -> new WeatherCondition(code, "Overcast", "☁️");
            case 45, 48 -> new WeatherCondition(code, "Fog", "🌫️");
            case 51, 53, 55 -> new WeatherCondition(code, "Drizzle", "🌦️");
            case 56, 57 -> new WeatherCondition(code, "Freezing drizzle", "🌧️");
            case 61 -> new WeatherCondition(code, "Light rain", "🌦️");
            case 63 -> new WeatherCondition(code, "Rain", "🌧️");
            case 65 -> new WeatherCondition(code, "Heavy rain", "🌧️");
            case 66, 67 -> new WeatherCondition(code, "Freezing rain", "🌧️");
            case 71 -> new WeatherCondition(code, "Light snow", "🌨️");
            case 73 -> new WeatherCondition(code, "Snow", "🌨️");
            case 75 -> new WeatherCondition(code, "Heavy snow", "❄️");
            case 77 -> new WeatherCondition(code, "Snow grains", "🌨️");
            case 80, 81 -> new WeatherCondition(code, "Rain showers", "🌦️");
            case 82 -> new WeatherCondition(code, "Violent rain showers", "⛈️");
            case 85, 86 -> new WeatherCondition(code, "Snow showers", "🌨️");
            case 95 -> new WeatherCondition(code, "Thunderstorm", "⛈️");
            case 96, 99 -> new WeatherCondition(code, "Thunderstorm with hail", "⛈️");
            default -> new WeatherCondition(code, "Unknown", "❔");
        };
    }
}
