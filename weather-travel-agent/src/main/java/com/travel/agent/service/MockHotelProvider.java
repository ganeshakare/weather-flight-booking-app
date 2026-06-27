package com.travel.agent.service;

import com.travel.agent.model.HotelModels.HotelOffer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Default hotel data source so this application runs immediately without any
 * paid hotel API key. Prices are realistic, randomised-but-seeded-by-city
 * placeholders, NOT live prices.
 *
 * To go live: implement HotelProvider against a real API (Amadeus Hotel Search,
 * Booking.com Demand API, etc.), annotate it @Primary or set
 * app.hotels.provider=real in application.yml, and delete/disable this class.
 */
@Slf4j
@Service
public class MockHotelProvider implements HotelProvider {

    @Value("${app.hotels.mock-enabled:true}")
    private boolean mockEnabled;

    // A small "inventory" of hotel name/area templates per city so results look plausible.
    private static final Map<String, List<String[]>> CITY_HOTEL_TEMPLATES = Map.ofEntries(
            Map.entry("Goa", List.of(
                    new String[]{"Sunset Sands Resort", "Calangute"},
                    new String[]{"Palm Grove Beach Hotel", "Baga"},
                    new String[]{"Riverside Backwaters Inn", "Candolim"},
                    new String[]{"Goa Heritage Villa", "Panjim"},
                    new String[]{"Anjuna Budget Stay", "Anjuna"}
            )),
            Map.entry("Jaipur", List.of(
                    new String[]{"Pink City Palace Hotel", "Civil Lines"},
                    new String[]{"Heritage Haveli Inn", "Old City"},
                    new String[]{"Jaipur Comfort Stay", "Malviya Nagar"},
                    new String[]{"Royal Rajputana Resort", "C-Scheme"},
                    new String[]{"Budget Backpackers Jaipur", "Bani Park"}
            ))
    );

    private static final List<String[]> GENERIC_TEMPLATES = List.of(
            new String[]{"City Comfort Inn", "Central Business District"},
            new String[]{"Grand Plaza Hotel", "City Center"},
            new String[]{"Budget Stay Lodge", "Railway Station Road"},
            new String[]{"Premium Suites", "Airport Road"},
            new String[]{"Heritage Residency", "Old Town"},
            new String[]{"Skyline Towers Hotel", "Business Park"}
    );

    @Override
    public List<HotelOffer> searchHotels(String city, LocalDate checkIn, LocalDate checkOut, int guests) {
        if (!mockEnabled) {
            throw new UnsupportedOperationException(
                    "Mock hotel provider is disabled and no real HotelProvider is configured. " +
                    "Set app.hotels.mock-enabled=true or wire a real implementation of HotelProvider.");
        }

        long nights = Math.max(1, ChronoUnit.DAYS.between(checkIn, checkOut));
        List<String[]> templates = CITY_HOTEL_TEMPLATES.getOrDefault(city, GENERIC_TEMPLATES);

        // Seed randomness by city + date so repeated calls for the same query are stable within a run.
        long seed = (city + checkIn).hashCode();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        return templates.stream().map(t -> {
            String name = t[0];
            String area = t[1];
            double basePricePerNight = 1500 + (Math.abs((name + city).hashCode()) % 6500); // INR 1500–8000
            double weekendBump = (checkIn.getDayOfWeek().getValue() >= 5) ? 1.15 : 1.0;
            double price = Math.round(basePricePerNight * weekendBump * nights / (double) nights); // per-night
            double rating = 3.0 + (Math.abs(name.hashCode()) % 20) / 10.0; // 3.0–5.0
            int reviews = 50 + (Math.abs((name + area).hashCode()) % 2000);
            boolean freeCancellation = (Math.abs(name.hashCode()) % 3) != 0;
            String bookingUrl = "https://www.makemytrip.com/hotels/hotel-listing/?city=" +
                    city.toLowerCase().replace(" ", "-") +
                    "&checkin=" + checkIn + "&checkout=" + checkOut + "&roomStayQualifier=" + guests + "e";

            return new HotelOffer(name, area, Math.round(price * 100.0) / 100.0, Math.round(rating * 10.0) / 10.0,
                    reviews, freeCancellation, bookingUrl);
        }).toList();
    }
}
