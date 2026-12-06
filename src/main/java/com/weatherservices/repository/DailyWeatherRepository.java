package com.weatherservices.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import com.weatherservices.model.DailyWeather;
import com.weatherservices.model.Units;

public interface DailyWeatherRepository extends MongoRepository<DailyWeather, String> {

    /** All cached days for a location in the inclusive range [from, to] (ISO dates), oldest first. */
    @Query(value = "{ 'latitude': ?0, 'longitude': ?1, 'units': ?2, 'date': { $gte: ?3, $lte: ?4 } }",
            sort = "{ 'date': 1 }")
    List<DailyWeather> findRange(double latitude, double longitude, String units, String from, String to);

    default List<DailyWeather> findRange(double latitude, double longitude, Units units, String from, String to) {
        // enums are stored by name
        return findRange(latitude, longitude, units.name(), from, to);
    }
}
