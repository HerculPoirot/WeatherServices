package com.weatherservices.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.weatherservices.api.dto.LocationResult;
import com.weatherservices.api.dto.WeatherReport;
import com.weatherservices.api.dto.WeatherSummary;
import com.weatherservices.exception.InvalidRequestException;
import com.weatherservices.exception.UpstreamServiceException;
import com.weatherservices.model.Units;
import com.weatherservices.service.LocationService;
import com.weatherservices.service.WeatherService;

@WebMvcTest(WeatherController.class)
class WeatherControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    WeatherService weatherService;

    @MockitoBean
    LocationService locationService;

    @Test
    void returnsWeatherReport() throws Exception {
        LocalDate start = LocalDate.of(2026, 7, 1);
        LocalDate end = LocalDate.of(2026, 7, 2);
        WeatherReport report = new WeatherReport(52.52, 13.41, "Europe/Berlin", start, end,
                new WeatherReport.UnitLabels("metric", "°C", "km/h", "mm"),
                new WeatherSummary(0, 0, 0, null, null, null, null, 0, null, null),
                List.of());
        when(weatherService.getWeather(52.52, 13.41, start, end, Units.METRIC)).thenReturn(report);

        mvc.perform(get("/api/weather")
                        .param("lat", "52.52").param("lon", "13.41")
                        .param("start", "2026-07-01").param("end", "2026-07-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Europe/Berlin"))
                .andExpect(jsonPath("$.startDate").value("2026-07-01"))
                .andExpect(jsonPath("$.units.temperature").value("°C"));
    }

    @Test
    void invalidTimeFrameIsBadRequest() throws Exception {
        when(weatherService.getWeather(anyDouble(), anyDouble(), any(), any(), any()))
                .thenThrow(new InvalidRequestException("end date must not be before start date"));

        mvc.perform(get("/api/weather")
                        .param("lat", "1").param("lon", "1")
                        .param("start", "2026-07-02").param("end", "2026-07-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("end date must not be before start date"));
    }

    @Test
    void outOfRangeLatitudeIsBadRequest() throws Exception {
        mvc.perform(get("/api/weather")
                        .param("lat", "123").param("lon", "1")
                        .param("start", "2026-07-01").param("end", "2026-07-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownUnitsIsBadRequest() throws Exception {
        mvc.perform(get("/api/weather")
                        .param("lat", "1").param("lon", "1")
                        .param("start", "2026-07-01").param("end", "2026-07-01")
                        .param("units", "kelvin"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void providerFailureIsBadGateway() throws Exception {
        when(weatherService.getWeather(anyDouble(), anyDouble(), any(), any(), any()))
                .thenThrow(new UpstreamServiceException("timeout"));

        mvc.perform(get("/api/weather")
                        .param("lat", "1").param("lon", "1")
                        .param("start", "2026-07-01").param("end", "2026-07-01"))
                .andExpect(status().isBadGateway());
    }

    @Test
    void searchesLocations() throws Exception {
        when(locationService.search("Berlin")).thenReturn(List.of(
                new LocationResult("Berlin", "Land Berlin", "Germany", "DE", 52.52, 13.41, "Europe/Berlin")));

        mvc.perform(get("/api/locations/search").param("q", "Berlin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Berlin"))
                .andExpect(jsonPath("$[0].latitude").value(52.52));
    }
}
