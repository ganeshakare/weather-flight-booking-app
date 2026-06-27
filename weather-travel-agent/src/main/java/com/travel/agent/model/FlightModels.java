package com.travel.agent.model;

import java.time.LocalDate;

public class FlightModels {

    /**
     * We cannot complete a real booking through MakeMyTrip without their
     * official partner API and credentials (none exist publicly), so this
     * tool's contract is honest: it returns a correctly pre-filled deep link
     * to MakeMyTrip's flight search results page, plus the parsed trip
     * details, so the user can complete the booking themselves in 1 click.
     */
    public record FlightSearchLink(
            String originCity,
            String originIata,
            String destinationCity,
            String destinationIata,
            LocalDate departureDate,
            LocalDate returnDate,
            int travellers,
            String cabinClass,
            String makeMyTripUrl,
            String note
    ) {}

    private FlightModels() {}
}
