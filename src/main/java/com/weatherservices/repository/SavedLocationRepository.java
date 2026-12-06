package com.weatherservices.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.weatherservices.model.SavedLocation;

public interface SavedLocationRepository extends MongoRepository<SavedLocation, String> {

    List<SavedLocation> findAllByOrderByCreatedAtDesc();

    boolean existsByLatitudeAndLongitude(double latitude, double longitude);
}
