package com.weatherservices.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.weatherservices.api.dto.DayWeather;
import com.weatherservices.api.dto.WeatherReport;
import com.weatherservices.api.dto.WeatherSummary;
import com.weatherservices.api.dto.WeatherSummary.DatedValue;
import com.weatherservices.client.OpenMeteoClient;
import com.weatherservices.client.OpenMeteoDailyResponse;
import com.weatherservices.config.WeatherProperties;
import com.weatherservices.exception.InvalidRequestException;
import com.weatherservices.model.DailyWeather;
import com.weatherservices.model.DataSource;
import com.weatherservices.model.Units;
import com.weatherservices.model.WeatherCondition;
import com.weatherservices.repository.DailyWeatherRepository;

/**
 * Builds weather reports for arbitrary time frames.
 * <p>
 * A time frame is split at {@code today - archiveDelayDays}: earlier days come from the historical
 * archive, later days (recent past, today, future) from the forecast API. Every day is cached in
 * MongoDB; historical days are kept forever, forecast days are re-fetched once older than
 * {@code forecastCacheTtl}.
 */
@Service
public class WeatherService {

    static final LocalDate EARLIEST_DATE = LocalDate.of(1940, 1, 1);

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final OpenMeteoClient client;
    private final DailyWeatherRepository repository;
    private final WeatherProperties properties;
    private final Clock clock;

    public WeatherService(OpenMeteoClient client, DailyWeatherRepository repository,
                          WeatherProperties properties, Clock clock) {
        this.client = client;
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    public WeatherReport getWeather(double latitude, double longitude, LocalDate start, LocalDate end, Units units) {
        LocalDate today = LocalDate.now(clock);
        validate(start, end, today);

        // ~1 km precision: nearby requests share cache entries and match the provider's grid anyway
        double lat = round(latitude, 2);
        double lon = round(longitude, 2);

        Map<String, DailyWeather> days = repository.findRange(lat, lon, units, start.toString(), end.toString())
                .stream()
                .collect(Collectors.toMap(DailyWeather::getDate, Function.identity(), (a, b) -> a, HashMap::new));

        Instant now = clock.instant();
        LocalDate firstForecastDay = today.minusDays(properties.archiveDelayDays());

        if (start.isBefore(firstForecastDay)) {
            LocalDate historicalEnd = min(end, firstForecastDay.minusDays(1));
            if (needsFetch(days, start, historicalEnd, now)) {
                refreshHistorical(days, lat, lon, start, historicalEnd, units, now);
            }
        }
        if (!end.isBefore(firstForecastDay)) {
            LocalDate forecastStart = max(start, firstForecastDay);
            if (needsFetch(days, forecastStart, end, now)) {
                store(days, fetchForecast(lat, lon, forecastStart, end, units, now));
            }
        }

        List<DailyWeather> ordered = start.datesUntil(end.plusDays(1))
                .map(d -> days.get(d.toString()))
                .filter(d -> d != null)
                .toList();

        String timezone = ordered.isEmpty() ? null : ordered.getFirst().getTimezone();
        List<DayWeather> dayDtos = ordered.stream().map(DayWeather::from).toList();
        return new WeatherReport(lat, lon, timezone, start, end,
                new WeatherReport.UnitLabels(units.name().toLowerCase(), units.temperatureLabel(),
                        units.windSpeedLabel(), units.precipitationLabel()),
                summarize(dayDtos, units),
                dayDtos);
    }

    private void validate(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || end == null) {
            throw new InvalidRequestException("start and end dates are required");
        }
        if (end.isBefore(start)) {
            throw new InvalidRequestException("end date must not be before start date");
        }
        if (start.isBefore(EARLIEST_DATE)) {
            throw new InvalidRequestException("Weather data is available from " + EARLIEST_DATE + " onwards");
        }
        // Keep a one day margin: "today" is UTC here but the provider counts days in local time
        LocalDate latestEnd = today.plusDays(properties.forecastDays() - 2L);
        if (end.isAfter(latestEnd)) {
            throw new InvalidRequestException("Forecasts are only available until " + latestEnd);
        }
        long length = ChronoUnit.DAYS.between(start, end) + 1;
        if (length > properties.maxRangeDays()) {
            throw new InvalidRequestException(
                    "Time frame is " + length + " days; at most " + properties.maxRangeDays() + " days are allowed");
        }
    }

    /** True when a day in [from, to] is missing, or is a forecast that has gone stale. */
    private boolean needsFetch(Map<String, DailyWeather> days, LocalDate from, LocalDate to, Instant now) {
        return from.datesUntil(to.plusDays(1)).anyMatch(date -> {
            DailyWeather d = days.get(date.toString());
            return d == null || (d.getSource() == DataSource.FORECAST && isStale(d, now));
        });
    }

    private boolean isStale(DailyWeather d, Instant now) {
        Duration ttl = properties.forecastCacheTtl();
        return d.getFetchedAt() == null || d.getFetchedAt().plus(ttl).isBefore(now);
    }

    private void refreshHistorical(Map<String, DailyWeather> days, double lat, double lon,
                                   LocalDate from, LocalDate to, Units units, Instant now) {
        List<DailyWeather> fetched = toDocuments(
                client.fetchHistorical(lat, lon, from, to, units), lat, lon, units, DataSource.HISTORICAL, now);

        // The archive lags a few days behind and may return empty values for its newest days.
        // Fill those from the forecast API; they are stored as FORECAST so they get retried later.
        List<DailyWeather> complete = new ArrayList<>();
        List<DailyWeather> empty = new ArrayList<>();
        for (DailyWeather d : fetched) {
            boolean hasData = d.getTemperatureMax() != null || d.getTemperatureMin() != null;
            (hasData ? complete : empty).add(d);
        }
        store(days, complete);

        if (!empty.isEmpty()) {
            List<LocalDate> gaps = empty.stream().map(d -> LocalDate.parse(d.getDate())).toList();
            LocalDate gapStart = Collections.min(gaps);
            LocalDate gapEnd = Collections.max(gaps);
            // The forecast API only reaches ~3 months back. Older gaps are stored as they are
            // (no values) so we don't ask the archive for them again on every request.
            if (!gapStart.isBefore(LocalDate.now(clock).minusDays(90))) {
                store(days, fetchForecast(lat, lon, gapStart, gapEnd, units, now));
            } else {
                log.warn("Archive returned no data for {} day(s) between {} and {} at {},{}",
                        gaps.size(), gapStart, gapEnd, lat, lon);
                store(days, empty);
            }
        }
    }

    private List<DailyWeather> fetchForecast(double lat, double lon, LocalDate from, LocalDate to,
                                             Units units, Instant now) {
        return toDocuments(client.fetchForecast(lat, lon, from, to, units), lat, lon, units, DataSource.FORECAST, now);
    }

    private void store(Map<String, DailyWeather> days, List<DailyWeather> fetched) {
        if (fetched.isEmpty()) return;
        repository.saveAll(fetched);
        fetched.forEach(d -> days.put(d.getDate(), d));
    }

    static List<DailyWeather> toDocuments(OpenMeteoDailyResponse response, double lat, double lon,
                                          Units units, DataSource source, Instant now) {
        OpenMeteoDailyResponse.Daily daily = response.daily();
        List<String> dates = daily.time() == null ? List.of() : daily.time();
        List<DailyWeather> result = new ArrayList<>(dates.size());
        for (int i = 0; i < dates.size(); i++) {
            DailyWeather d = new DailyWeather();
            d.setId(DailyWeather.idFor(lat, lon, units, dates.get(i)));
            d.setLatitude(lat);
            d.setLongitude(lon);
            d.setUnits(units);
            d.setDate(dates.get(i));
            d.setTimezone(response.timezone());
            d.setSource(source);
            d.setFetchedAt(now);
            d.setWeatherCode(at(daily.weatherCode(), i));
            d.setTemperatureMax(at(daily.temperatureMax(), i));
            d.setTemperatureMin(at(daily.temperatureMin(), i));
            d.setApparentTemperatureMax(at(daily.apparentTemperatureMax(), i));
            d.setApparentTemperatureMin(at(daily.apparentTemperatureMin(), i));
            d.setPrecipitationSum(at(daily.precipitationSum(), i));
            d.setWindSpeedMax(at(daily.windSpeedMax(), i));
            d.setSunrise(at(daily.sunrise(), i));
            d.setSunset(at(daily.sunset(), i));
            result.add(d);
        }
        return result;
    }

    static WeatherSummary summarize(List<DayWeather> days, Units units) {
        // A "wet day" is the climatological definition: at least 1 mm of precipitation
        double wetThreshold = units == Units.IMPERIAL ? 0.04 : 1.0;

        double meanSum = 0;
        int meanCount = 0;
        DatedValue highest = null;
        DatedValue lowest = null;
        DatedValue windiest = null;
        Double totalPrecipitation = null;
        int wetDays = 0;
        int historical = 0;
        Map<String, Integer> conditionCounts = new HashMap<>();
        Map<String, WeatherCondition> conditions = new HashMap<>();

        for (DayWeather d : days) {
            if (d.source() == DataSource.HISTORICAL) historical++;
            if (d.temperatureMax() != null && d.temperatureMin() != null) {
                meanSum += (d.temperatureMax() + d.temperatureMin()) / 2;
                meanCount++;
            }
            if (d.temperatureMax() != null && (highest == null || d.temperatureMax() > highest.value())) {
                highest = new DatedValue(d.temperatureMax(), d.date());
            }
            if (d.temperatureMin() != null && (lowest == null || d.temperatureMin() < lowest.value())) {
                lowest = new DatedValue(d.temperatureMin(), d.date());
            }
            if (d.windSpeedMax() != null && (windiest == null || d.windSpeedMax() > windiest.value())) {
                windiest = new DatedValue(d.windSpeedMax(), d.date());
            }
            if (d.precipitationSum() != null) {
                totalPrecipitation = (totalPrecipitation == null ? 0 : totalPrecipitation) + d.precipitationSum();
                if (d.precipitationSum() >= wetThreshold) wetDays++;
            }
            if (d.condition().code() >= 0) {
                conditionCounts.merge(d.condition().description(), 1, Integer::sum);
                conditions.putIfAbsent(d.condition().description(), d.condition());
            }
        }

        WeatherCondition mostCommon = conditionCounts.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                .map(e -> conditions.get(e.getKey()))
                .orElse(null);

        return new WeatherSummary(
                days.size(),
                historical,
                days.size() - historical,
                meanCount == 0 ? null : round(meanSum / meanCount, 1),
                highest,
                lowest,
                totalPrecipitation == null ? null : round(totalPrecipitation, 2),
                wetDays,
                windiest,
                mostCommon);
    }

    private static <T> T at(List<T> list, int i) {
        return list != null && i < list.size() ? list.get(i) : null;
    }

    private static double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }
}
