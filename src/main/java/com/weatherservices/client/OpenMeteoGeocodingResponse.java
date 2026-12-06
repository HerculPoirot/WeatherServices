package com.weatherservices.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenMeteoGeocodingResponse(List<Result> results) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Result(
            long id,
            String name,
            double latitude,
            double longitude,
            String country,
            @JsonProperty("country_code") String countryCode,
            String admin1,
            String timezone) {
    }
}
