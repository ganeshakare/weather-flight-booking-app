package com.travel.agent.model;

import java.time.LocalDate;
import java.util.List;

public class WeatherModels {

    public record DailyForecast(
            LocalDate date,
            double minTempC,
            double maxTempC,
            String condition,
            double precipitationProbabilityPct,
            double windSpeedKph,
            int humidityPct
    ) {}

    public record FiveDayForecastResponse(
            String city,
            double latitude,
            double longitude,
            List<DailyForecast> forecasts,
            String advisory
    ) {}

    private WeatherModels() {}
}
