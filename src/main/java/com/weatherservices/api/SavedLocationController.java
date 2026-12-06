package com.weatherservices.api;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.weatherservices.api.dto.SavedLocationRequest;
import com.weatherservices.model.SavedLocation;
import com.weatherservices.service.LocationService;

/** Bookmarked locations, stored in MongoDB. */
@RestController
@RequestMapping("/api/locations/saved")
public class SavedLocationController {

    private final LocationService locationService;

    public SavedLocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @GetMapping
    public List<SavedLocation> list() {
        return locationService.findAllSaved();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavedLocation create(@Valid @RequestBody SavedLocationRequest request) {
        return locationService.save(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        locationService.delete(id);
    }
}
