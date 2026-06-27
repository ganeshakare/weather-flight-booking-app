package com.travel.agent.model;

import java.util.LinkedHashMap;
import java.util.Map;


/**
 * Minimal static directory of major Indian cities: name -> (IATA code, lat, lon).
 * This grounds the LLM's tool calls in real, unambiguous identifiers instead of
 * letting the model guess airport codes or coordinates (a common hallucination source).
 */
public final class IndianCities {

    public record CityInfo(String displayName,
                           String iataCode,
                           double lat,
                           double lon) {
    }

    private static final Map<String, CityInfo> CITIES = Map.of(
            "new delhi", new CityInfo("New Delhi", "DEL", 28.6139, 77.2090),
            "mumbai", new CityInfo("Mumbai", "BOM", 19.0760, 72.8777),
            "pune", new CityInfo("Pune", "PNQ", 18.5204, 73.8567)
    );

    public static CityInfo lookup(String cityName) {
        if (cityName == null || cityName.isBlank()) {
            return null;
        }

        return CITIES.get(cityName.trim().toLowerCase());
    }
}