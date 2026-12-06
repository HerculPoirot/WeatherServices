package com.weatherservices.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.weatherservices.api.dto.LocationResult;
import com.weatherservices.api.dto.SavedLocationRequest;
import com.weatherservices.client.OpenMeteoClient;
import com.weatherservices.exception.InvalidRequestException;
import com.weatherservices.exception.NotFoundException;
import com.weatherservices.model.SavedLocation;
import com.weatherservices.repository.SavedLocationRepository;

@Service
public class LocationService {

    private static final int MAX_SEARCH_RESULTS = 8;

    private final OpenMeteoClient client;
    private final SavedLocationRepository repository;

    public LocationService(OpenMeteoClient client, SavedLocationRepository repository) {
        this.client = client;
        this.repository = repository;
    }

    public List<LocationResult> search(String query) {
        String q = query == null ? "" : query.trim();
        // The geocoder needs at least two characters to return anything useful
        if (q.length() < 2) return List.of();
        return client.searchLocations(q, MAX_SEARCH_RESULTS).stream().map(LocationResult::from).toList();
    }

    public List<SavedLocation> findAllSaved() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    public SavedLocation save(SavedLocationRequest request) {
        if (repository.existsByLatitudeAndLongitude(request.latitude(), request.longitude())) {
            throw new InvalidRequestException(request.name() + " is already saved");
        }
        SavedLocation location = new SavedLocation();
        location.setName(request.name().trim());
        location.setRegion(request.region());
        location.setCountry(request.country());
        location.setLatitude(request.latitude());
        location.setLongitude(request.longitude());
        return repository.save(location);
    }

    public void delete(String id) {
        if (!repository.existsById(id)) {
            throw new NotFoundException("No saved location with id " + id);
        }
        repository.deleteById(id);
    }
}
