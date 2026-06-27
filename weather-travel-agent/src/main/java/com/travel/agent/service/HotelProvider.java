package com.travel.agent.service;

import com.travel.agent.model.HotelModels.HotelOffer;

import java.time.LocalDate;
import java.util.List;

/**
 * Abstraction over "wherever hotel price data actually comes from".
 * Swap MockHotelProvider for a real implementation (Amadeus Hotel Search API,
 * Booking.com affiliate API, etc.) without touching the agent tool or its prompt.
 */
public interface HotelProvider {

    List<HotelOffer> searchHotels(String city, LocalDate checkIn, LocalDate checkOut, int guests);
}
