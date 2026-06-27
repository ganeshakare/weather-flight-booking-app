package com.travel.agent.model;

import java.time.LocalDate;
import java.util.List;

public class HotelModels {

    public record HotelOffer(
            String name,
            String area,
            double pricePerNightInr,
            double ratingOutOf5,
            int numberOfReviews,
            boolean freeCancellation,
            String bookingUrl
    ) {}

    public record CheapestHotelResult(
            String city,
            LocalDate checkIn,
            LocalDate checkOut,
            int nights,
            int guests,
            HotelOffer cheapestOverall,
            HotelOffer bestValue,
            List<HotelOffer> allCandidates,
            String reasoning
    ) {}

    private HotelModels() {}
}
