package com.weatherservices.api.dto;

import com.weatherservices.client.OpenMeteoGeocodingResponse;

/** A place found by the location search. */
public record LocationResult(
        String name,
        String region,
        String country,
        String countryCode,
        double latitude,
        double longitude,
        String timezone) {

    public static LocationResult from(OpenMeteoGeocodingResponse.Result r) {
        return new LocationResult(r.name(), r.admin1(), r.country(), r.countryCode(),
                r.latitude(), r.longitude(), r.timezone());
    }
}
