package com.travel.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class WeatherTravelAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(WeatherTravelAgentApplication.class, args);
    }
}
