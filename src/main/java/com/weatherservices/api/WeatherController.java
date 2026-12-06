package com.weatherservices.api;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.weatherservices.api.dto.LocationResult;
import com.weatherservices.api.dto.WeatherReport;
import com.weatherservices.model.Units;
import com.weatherservices.service.LocationService;
import com.weatherservices.service.WeatherService;

@RestController
@RequestMapping("/api")
public class WeatherController {

    private final WeatherService weatherService;
    private final LocationService locationService;

    public WeatherController(WeatherService weatherService, LocationService locationService) {
        this.weatherService = weatherService;
        this.locationService = locationService;
    }

    /**
     * Daily weather for a location over a time frame, e.g.
     * {@code GET /api/weather?lat=52.52&lon=13.41&start=2026-07-01&end=2026-07-31&units=metric}
     */
    @GetMapping("/weather")
    public WeatherReport weather(
            @RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
            @RequestParam @DecimalMin("-180") @DecimalMax("180") double lon,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(defaultValue = "metric") String units) {
        return weatherService.getWeather(lat, lon, start, end, Units.from(units));
    }

    /** Location search by name, e.g. {@code GET /api/locations/search?q=Berlin} */
    @GetMapping("/locations/search")
    public List<LocationResult> searchLocations(@RequestParam("q") String query) {
        return locationService.search(query);
    }
}
