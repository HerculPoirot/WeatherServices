package com.weatherservices.model;

import java.util.Locale;

import com.weatherservices.exception.InvalidRequestException;

public enum Units {
    METRIC("celsius", "kmh", "mm", "°C", "km/h", "mm"),
    IMPERIAL("fahrenheit", "mph", "inch", "°F", "mph", "in");

    private final String temperatureUnit;
    private final String windSpeedUnit;
    private final String precipitationUnit;
    private final String temperatureLabel;
    private final String windSpeedLabel;
    private final String precipitationLabel;

    Units(String temperatureUnit, String windSpeedUnit, String precipitationUnit,
          String temperatureLabel, String windSpeedLabel, String precipitationLabel) {
        this.temperatureUnit = temperatureUnit;
        this.windSpeedUnit = windSpeedUnit;
        this.precipitationUnit = precipitationUnit;
        this.temperatureLabel = temperatureLabel;
        this.windSpeedLabel = windSpeedLabel;
        this.precipitationLabel = precipitationLabel;
    }

    public static Units from(String value) {
        if (value == null || value.isBlank()) return METRIC;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("units must be 'metric' or 'imperial'");
        }
    }

    public String temperatureUnit() { return temperatureUnit; }
    public String windSpeedUnit() { return windSpeedUnit; }
    public String precipitationUnit() { return precipitationUnit; }
    public String temperatureLabel() { return temperatureLabel; }
    public String windSpeedLabel() { return windSpeedLabel; }
    public String precipitationLabel() { return precipitationLabel; }
}
