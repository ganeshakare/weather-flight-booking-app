package com.travel.agent.model;

public class CityLookup {
    public record CityInfo(String displayName, String iataCode, double lat, double lon) {}

    public enum Cities {
        NEW_DELHI(new CityInfo("New Delhi", "DEL", 28.6139, 77.2090)),
        MUMBAI(new CityInfo("Mumbai", "BOM", 19.0760, 72.8777)),
        PUNE(new CityInfo("Pune", "PNQ", 18.5204, 73.8567));

        private final CityInfo cityInfo;

        Cities(CityInfo cityInfo) {
            this.cityInfo = cityInfo;
        }

        public CityInfo getCityInfo() {
            return cityInfo;
        }
    }

    public static CityInfo lookup(String cityName) {
        if (cityName == null || cityName.isBlank()) {
            return null;
        }

        try {
            return Cities.valueOf(
                            cityName.trim()
                                    .toUpperCase()
                                    .replace(" ", "_"))
                    .getCityInfo();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
