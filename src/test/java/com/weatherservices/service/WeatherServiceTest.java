package com.weatherservices.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.weatherservices.api.dto.WeatherReport;
import com.weatherservices.client.OpenMeteoClient;
import com.weatherservices.client.OpenMeteoDailyResponse;
import com.weatherservices.config.WeatherProperties;
import com.weatherservices.exception.InvalidRequestException;
import com.weatherservices.model.DailyWeather;
import com.weatherservices.model.DataSource;
import com.weatherservices.model.Units;
import com.weatherservices.repository.DailyWeatherRepository;

class WeatherServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 5);

    private OpenMeteoClient client;
    private DailyWeatherRepository repository;
    private WeatherService service;

    @BeforeEach
    void setUp() {
        client = mock(OpenMeteoClient.class);
        repository = mock(DailyWeatherRepository.class);
        WeatherProperties properties = new WeatherProperties("f", "a", "g", 5, 16, 366, Duration.ofHours(1));
        service = new WeatherService(client, repository, properties, Clock.fixed(NOW, ZoneOffset.UTC));
        when(repository.findRange(anyDouble(), anyDouble(), any(Units.class), anyString(), anyString())).thenReturn(List.of());
    }

    @Test
    void pastRangeUsesArchiveOnly() {
        LocalDate start = LocalDate.of(2025, 7, 1);
        LocalDate end = LocalDate.of(2025, 7, 3);
        when(client.fetchHistorical(52.52, 13.41, start, end, Units.METRIC)).thenReturn(response(start, 3, 20.0));

        WeatherReport report = service.getWeather(52.5212, 13.4111, start, end, Units.METRIC);

        assertThat(report.days()).hasSize(3);
        assertThat(report.days()).allMatch(d -> d.source() == DataSource.HISTORICAL);
        assertThat(report.latitude()).isEqualTo(52.52);
        verify(client, never()).fetchForecast(anyDouble(), anyDouble(), any(), any(), any());
        verify(repository).saveAll(any());
    }

    @Test
    void rangeSpanningTodayIsSplitBetweenArchiveAndForecast() {
        LocalDate start = TODAY.minusDays(7);
        LocalDate end = TODAY.plusDays(2);
        LocalDate firstForecastDay = TODAY.minusDays(5);
        when(client.fetchHistorical(eq(10.0), eq(20.0), eq(start), eq(firstForecastDay.minusDays(1)), any()))
                .thenReturn(response(start, 2, 15.0));
        when(client.fetchForecast(eq(10.0), eq(20.0), eq(firstForecastDay), eq(end), any()))
                .thenReturn(response(firstForecastDay, 8, 18.0));

        WeatherReport report = service.getWeather(10, 20, start, end, Units.METRIC);

        assertThat(report.days()).hasSize(10);
        assertThat(report.summary().historicalDays()).isEqualTo(2);
        assertThat(report.summary().forecastDays()).isEqualTo(8);
        assertThat(report.days().getFirst().date()).isEqualTo(start);
        assertThat(report.days().getLast().date()).isEqualTo(end);
    }

    @Test
    void cachedHistoricalDaysAreNotFetchedAgain() {
        LocalDate start = LocalDate.of(2020, 1, 1);
        LocalDate end = LocalDate.of(2020, 1, 2);
        List<DailyWeather> cached = WeatherService.toDocuments(
                response(start, 2, 3.0), 10, 20, Units.METRIC, DataSource.HISTORICAL, NOW.minus(Duration.ofDays(400)));
        when(repository.findRange(10.0, 20.0, Units.METRIC, "2020-01-01", "2020-01-02")).thenReturn(cached);

        WeatherReport report = service.getWeather(10, 20, start, end, Units.METRIC);

        assertThat(report.days()).hasSize(2);
        verify(client, never()).fetchHistorical(anyDouble(), anyDouble(), any(), any(), any());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void staleForecastIsRefreshed() {
        LocalDate start = TODAY;
        LocalDate end = TODAY.plusDays(1);
        List<DailyWeather> cached = WeatherService.toDocuments(
                response(start, 2, 3.0), 10, 20, Units.METRIC, DataSource.FORECAST, NOW.minus(Duration.ofHours(2)));
        when(repository.findRange(anyDouble(), anyDouble(), any(Units.class), anyString(), anyString())).thenReturn(cached);
        when(client.fetchForecast(10.0, 20.0, start, end, Units.METRIC)).thenReturn(response(start, 2, 9.0));

        WeatherReport report = service.getWeather(10, 20, start, end, Units.METRIC);

        assertThat(report.days()).extracting(d -> d.temperatureMax()).containsOnly(9.0);
    }

    @Test
    void archiveGapsAreFilledFromForecast() {
        LocalDate start = TODAY.minusDays(8);
        LocalDate end = TODAY.minusDays(6);
        OpenMeteoDailyResponse archive = response(start, 3, 12.0);
        // newest archive day has no values yet
        archive.daily().temperatureMax().set(2, null);
        archive.daily().temperatureMin().set(2, null);
        when(client.fetchHistorical(anyDouble(), anyDouble(), any(), any(), any())).thenReturn(archive);
        when(client.fetchForecast(10.0, 20.0, end, end, Units.METRIC)).thenReturn(response(end, 1, 13.0));

        WeatherReport report = service.getWeather(10, 20, start, end, Units.METRIC);

        assertThat(report.days()).hasSize(3);
        assertThat(report.days().getLast().source()).isEqualTo(DataSource.FORECAST);
        assertThat(report.days().getLast().temperatureMax()).isEqualTo(13.0);
    }

    @Test
    void summaryAggregatesTheTimeFrame() {
        LocalDate start = LocalDate.of(2024, 3, 1);
        OpenMeteoDailyResponse r = new OpenMeteoDailyResponse(10, 20, "Europe/Berlin", new OpenMeteoDailyResponse.Daily(
                List.of("2024-03-01", "2024-03-02", "2024-03-03"),
                List.of(0, 63, 63),
                List.of(10.0, 14.0, 8.0),
                List.of(2.0, 4.0, -1.0),
                List.of(9.0, 13.0, 6.0),
                List.of(0.0, 2.0, -4.0),
                List.of(0.0, 5.5, 0.4),
                List.of(12.0, 30.0, 20.0),
                List.of("2024-03-01T06:50", "2024-03-02T06:48", "2024-03-03T06:46"),
                List.of("2024-03-01T17:50", "2024-03-02T17:52", "2024-03-03T17:54")));
        when(client.fetchHistorical(anyDouble(), anyDouble(), any(), any(), any())).thenReturn(r);

        var summary = service.getWeather(10, 20, start, start.plusDays(2), Units.METRIC).summary();

        assertThat(summary.dayCount()).isEqualTo(3);
        assertThat(summary.averageTemperature()).isEqualTo(6.2); // (6 + 9 + 3.5) / 3
        assertThat(summary.highestTemperature().value()).isEqualTo(14.0);
        assertThat(summary.highestTemperature().date()).isEqualTo(LocalDate.of(2024, 3, 2));
        assertThat(summary.lowestTemperature().value()).isEqualTo(-1.0);
        assertThat(summary.totalPrecipitation()).isEqualTo(5.9);
        assertThat(summary.wetDays()).isEqualTo(1);
        assertThat(summary.strongestWind().value()).isEqualTo(30.0);
        assertThat(summary.mostCommonCondition().description()).isEqualTo("Rain");
    }

    @Test
    void rejectsInvalidTimeFrames() {
        assertThatThrownBy(() -> service.getWeather(0, 0, TODAY, TODAY.minusDays(1), Units.METRIC))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getWeather(0, 0, LocalDate.of(1939, 12, 31), LocalDate.of(1940, 1, 5), Units.METRIC))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getWeather(0, 0, TODAY, TODAY.plusDays(20), Units.METRIC))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getWeather(0, 0, LocalDate.of(2020, 1, 1), LocalDate.of(2021, 6, 1), Units.METRIC))
                .isInstanceOf(InvalidRequestException.class);
    }

    /** {@code days} consecutive days starting at {@code start}, all with the given max temperature. */
    private static OpenMeteoDailyResponse response(LocalDate start, int days, double tempMax) {
        List<String> dates = start.datesUntil(start.plusDays(days)).map(LocalDate::toString).toList();
        return new OpenMeteoDailyResponse(10, 20, "Europe/Berlin", new OpenMeteoDailyResponse.Daily(
                dates,
                filled(days, 1),
                filled(days, tempMax),
                filled(days, tempMax - 10),
                filled(days, tempMax - 1),
                filled(days, tempMax - 11),
                filled(days, 0.0),
                filled(days, 10.0),
                dates.stream().map(d -> d + "T07:00").toList(),
                dates.stream().map(d -> d + "T17:00").toList()));
    }

    /** Mutable so individual tests can blank out values. */
    private static <T> List<T> filled(int n, T value) {
        return new ArrayList<>(Collections.nCopies(n, value));
    }
}
