package com.ellifo.backend.controller;

import com.ellifo.backend.dto.LocationListResponseDto;
import com.ellifo.backend.service.LocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@RequiredArgsConstructor
@RequestMapping("/public/locations")
public class LocationController {
    private final LocationService locationService;

    @GetMapping("/countries")
    public LocationListResponseDto countries() {
        return LocationListResponseDto.success(locationService.countries());
    }

    @GetMapping("/countries/{countryCode}/states")
    public LocationListResponseDto states(@PathVariable String countryCode) {
        return LocationListResponseDto.success(locationService.states(countryCode));
    }

    @GetMapping("/countries/{countryCode}/states/{stateCode}/cities")
    public LocationListResponseDto cities(@PathVariable String countryCode,
                                          @PathVariable String stateCode) {
        return LocationListResponseDto.success(locationService.cities(countryCode, stateCode));
    }
}
