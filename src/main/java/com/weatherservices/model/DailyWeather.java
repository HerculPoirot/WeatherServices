package com.weatherservices.model;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One day of weather for one location, cached in MongoDB.
 * The id is deterministic ({@link #idFor}) so re-fetching a day simply overwrites it.
 * {@code date} is stored as an ISO string (yyyy-MM-dd) in the location's local time zone,
 * which sorts and range-queries correctly without any time zone conversion.
 */
@Document("daily_weather")
@CompoundIndex(name = "location_units_date", def = "{'latitude': 1, 'longitude': 1, 'units': 1, 'date': 1}")
public class DailyWeather {

    @Id
    private String id;
    private double latitude;
    private double longitude;
    private Units units;
    private String date;
    private String timezone;
    private DataSource source;
    private Instant fetchedAt;

    private Integer weatherCode;
    private Double temperatureMax;
    private Double temperatureMin;
    private Double apparentTemperatureMax;
    private Double apparentTemperatureMin;
    private Double precipitationSum;
    private Double windSpeedMax;
    private String sunrise;
    private String sunset;

    public static String idFor(double latitude, double longitude, Units units, String date) {
        return latitude + ":" + longitude + ":" + units + ":" + date;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public Units getUnits() { return units; }
    public void setUnits(Units units) { this.units = units; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    public DataSource getSource() { return source; }
    public void setSource(DataSource source) { this.source = source; }

    public Instant getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(Instant fetchedAt) { this.fetchedAt = fetchedAt; }

    public Integer getWeatherCode() { return weatherCode; }
    public void setWeatherCode(Integer weatherCode) { this.weatherCode = weatherCode; }

    public Double getTemperatureMax() { return temperatureMax; }
    public void setTemperatureMax(Double temperatureMax) { this.temperatureMax = temperatureMax; }

    public Double getTemperatureMin() { return temperatureMin; }
    public void setTemperatureMin(Double temperatureMin) { this.temperatureMin = temperatureMin; }

    public Double getApparentTemperatureMax() { return apparentTemperatureMax; }
    public void setApparentTemperatureMax(Double apparentTemperatureMax) { this.apparentTemperatureMax = apparentTemperatureMax; }

    public Double getApparentTemperatureMin() { return apparentTemperatureMin; }
    public void setApparentTemperatureMin(Double apparentTemperatureMin) { this.apparentTemperatureMin = apparentTemperatureMin; }

    public Double getPrecipitationSum() { return precipitationSum; }
    public void setPrecipitationSum(Double precipitationSum) { this.precipitationSum = precipitationSum; }

    public Double getWindSpeedMax() { return windSpeedMax; }
    public void setWindSpeedMax(Double windSpeedMax) { this.windSpeedMax = windSpeedMax; }

    public String getSunrise() { return sunrise; }
    public void setSunrise(String sunrise) { this.sunrise = sunrise; }

    public String getSunset() { return sunset; }
    public void setSunset(String sunset) { this.sunset = sunset; }
}
