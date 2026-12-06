package com.weatherservices.client;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.weatherservices.config.WeatherProperties;
import com.weatherservices.exception.UpstreamServiceException;
import com.weatherservices.model.Units;

/**
 * Thin wrapper around the free Open-Meteo APIs (no API key required).
 */
@Component
public class OpenMeteoClient {

    private static final String DAILY_VARIABLES = String.join(",",
            "weather_code",
            "temperature_2m_max",
            "temperature_2m_min",
            "apparent_temperature_max",
            "apparent_temperature_min",
            "precipitation_sum",
            "wind_speed_10m_max",
            "sunrise",
            "sunset");

    private final RestClient restClient;
    private final WeatherProperties properties;

    public OpenMeteoClient(RestClient openMeteoRestClient, WeatherProperties properties) {
        this.restClient = openMeteoRestClient;
        this.properties = properties;
    }

    /** Observed data for days that are at least {@code archiveDelayDays} in the past. */
    public OpenMeteoDailyResponse fetchHistorical(double lat, double lon, LocalDate start, LocalDate end, Units units) {
        return fetchDaily(properties.archiveUrl(), lat, lon, start, end, units);
    }

    /** Model data for the recent past, today and the coming days. */
    public OpenMeteoDailyResponse fetchForecast(double lat, double lon, LocalDate start, LocalDate end, Units units) {
        return fetchDaily(properties.forecastUrl(), lat, lon, start, end, units);
    }

    public List<OpenMeteoGeocodingResponse.Result> searchLocations(String name, int count) {
        URI uri = UriComponentsBuilder.fromUriString(properties.geocodingUrl())
                .queryParam("name", name)
                .queryParam("count", count)
                .queryParam("language", "en")
                .queryParam("format", "json")
                .encode()
                .build()
                .toUri();
        OpenMeteoGeocodingResponse response = get(uri, OpenMeteoGeocodingResponse.class);
        return response == null || response.results() == null ? List.of() : response.results();
    }

    private OpenMeteoDailyResponse fetchDaily(String baseUrl, double lat, double lon,
                                              LocalDate start, LocalDate end, Units units) {
        URI uri = UriComponentsBuilder.fromUriString(baseUrl)
                .queryParam("latitude", lat)
                .queryParam("longitude", lon)
                .queryParam("start_date", start)
                .queryParam("end_date", end)
                .queryParam("daily", DAILY_VARIABLES)
                .queryParam("timezone", "auto")
                .queryParam("temperature_unit", units.temperatureUnit())
                .queryParam("wind_speed_unit", units.windSpeedUnit())
                .queryParam("precipitation_unit", units.precipitationUnit())
                .encode()
                .build()
                .toUri();
        OpenMeteoDailyResponse response = get(uri, OpenMeteoDailyResponse.class);
        if (response == null || response.daily() == null) {
            throw new UpstreamServiceException("Weather provider returned no daily data");
        }
        return response;
    }

    private <T> T get(URI uri, Class<T> type) {
        try {
            return restClient.get().uri(uri).retrieve().body(type);
        } catch (RestClientException e) {
            throw new UpstreamServiceException("Weather provider request failed: " + e.getMessage(), e);
        }
    }
}
