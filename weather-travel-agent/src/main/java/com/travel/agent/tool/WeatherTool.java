package com.travel.agent.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.travel.agent.model.IndianCities;
import com.travel.agent.model.WeatherModels.DailyForecast;
import com.travel.agent.model.WeatherModels.FiveDayForecastResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Live weather tool backed by Open-Meteo (https://open-meteo.com) — free,
 * no API key required, updated multiple times a day. Returns a real 5-day
 * (today + next 4 days) forecast for any supported Indian city.
 *
 * If you'd rather use OpenWeatherMap, swap the RestClient call below for
 * https://api.openweathermap.org/data/2.5/forecast and set your own key —
 * the @Tool contract the agent sees stays identical either way.
 */
@Slf4j
@Component
public class WeatherTool {

    private final RestClient restClient = RestClient.builder()
            .baseUrl("https://api.open-meteo.com/v1")
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Tool(description = """
            Get the live 5-day weather forecast (today plus the next 4 days) for a city in India.
            Returns daily min/max temperature in Celsius, sky condition, chance of rain, wind speed,
            and humidity. Use this before recommending travel dates, packing advice, or whether an
            outdoor itinerary is sensible. cityName must be a major Indian city such as Delhi, Mumbai,
            Bangalore, Goa, Jaipur, etc.
            """)
    @Cacheable(value = "weatherForecast", key = "#cityName")
    public FiveDayForecastResponse getFiveDayForecast(
            @ToolParam(description = "Name of the Indian city, e.g. 'Goa' or 'Jaipur'") String cityName) {

        IndianCities.CityInfo city = IndianCities.lookup(cityName);
        if (city == null) {
            throw new IllegalArgumentException(
                    "Unknown city '" + cityName + "'. Try a major Indian city like Delhi, Mumbai, Bangalore, Goa, Jaipur, Chennai, Kolkata, Hyderabad, Pune, Udaipur.");
        }

        log.info("Fetching live 5-day forecast for {} ({}, {})", city.displayName(), city.lat(), city.lon());

        String json = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/forecast")
                        .queryParam("latitude", city.lat())
                        .queryParam("longitude", city.lon())
                        .queryParam("daily", "temperature_2m_max,temperature_2m_min,precipitation_probability_max,windspeed_10m_max,relative_humidity_2m_max,weathercode")
                        .queryParam("forecast_days", 5)
                        .queryParam("timezone", "Asia/Kolkata")
                        .build())
                .retrieve()
                .body(String.class);

        return parseForecast(city, json);
    }

    private FiveDayForecastResponse parseForecast(IndianCities.CityInfo city, String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode daily = root.path("daily");

            List<String> dates = toStringList(daily.path("time"));
            List<Double> maxTemps = toDoubleList(daily.path("temperature_2m_max"));
            List<Double> minTemps = toDoubleList(daily.path("temperature_2m_min"));
            List<Double> precipProb = toDoubleList(daily.path("precipitation_probability_max"));
            List<Double> windSpeed = toDoubleList(daily.path("windspeed_10m_max"));
            List<Double> humidity = toDoubleList(daily.path("relative_humidity_2m_max"));
            List<Integer> weatherCodes = toIntList(daily.path("weathercode"));

            List<DailyForecast> forecasts = new ArrayList<>();
            for (int i = 0; i < dates.size(); i++) {
                forecasts.add(new DailyForecast(
                        LocalDate.parse(dates.get(i)),
                        minTemps.get(i),
                        maxTemps.get(i),
                        decodeWeatherCode(weatherCodes.get(i)),
                        precipProb.get(i),
                        windSpeed.get(i),
                        humidity.get(i).intValue()
                ));
            }

            String advisory = buildAdvisory(forecasts);

            return new FiveDayForecastResponse(city.displayName(), city.lat(), city.lon(), forecasts, advisory);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse weather data for " + city.displayName(), e);
        }
    }

    private String buildAdvisory(List<DailyForecast> forecasts) {
        boolean rainLikely = forecasts.stream().anyMatch(f -> f.precipitationProbabilityPct() >= 50);
        boolean hot = forecasts.stream().anyMatch(f -> f.maxTempC() >= 35);
        boolean cold = forecasts.stream().anyMatch(f -> f.minTempC() <= 10);

        StringBuilder sb = new StringBuilder();
        if (rainLikely) sb.append("Rain is likely on at least one day — pack a light raincoat or umbrella. ");
        if (hot) sb.append("Expect hot conditions (35°C+) — stay hydrated and plan indoor activities midday. ");
        if (cold) sb.append("Nights/mornings may be cold (≤10°C) — pack a light jacket. ");
        if (sb.isEmpty()) sb.append("Conditions look generally mild and pleasant for travel.");
        return sb.toString().trim();
    }

    /** WMO weather codes used by Open-Meteo, mapped to short human descriptions. */
    private String decodeWeatherCode(int code) {
        return switch (code) {
            case 0 -> "Clear sky";
            case 1, 2, 3 -> "Partly cloudy";
            case 45, 48 -> "Foggy";
            case 51, 53, 55 -> "Light drizzle";
            case 56, 57 -> "Freezing drizzle";
            case 61, 63, 65 -> "Rain";
            case 66, 67 -> "Freezing rain";
            case 71, 73, 75 -> "Snow";
            case 77 -> "Snow grains";
            case 80, 81, 82 -> "Rain showers";
            case 85, 86 -> "Snow showers";
            case 95 -> "Thunderstorm";
            case 96, 99 -> "Thunderstorm with hail";
            default -> "Variable conditions";
        };
    }

    private List<String> toStringList(JsonNode arrayNode) {
        List<String> result = new ArrayList<>();
        arrayNode.forEach(n -> result.add(n.asText()));
        return result;
    }

    private List<Double> toDoubleList(JsonNode arrayNode) {
        List<Double> result = new ArrayList<>();
        arrayNode.forEach(n -> result.add(n.asDouble()));
        return result;
    }

    private List<Integer> toIntList(JsonNode arrayNode) {
        List<Integer> result = new ArrayList<>();
        arrayNode.forEach(n -> result.add(n.asInt()));
        return result;
    }
}
