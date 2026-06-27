package com.travel.agent.tool;

import com.travel.agent.model.FlightModels.FlightSearchLink;
import com.travel.agent.model.IndianCities;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * MakeMyTrip has no public partner/booking API, so completing an actual purchase
 * from server-side code isn't something any legitimate integration can do — that
 * would require their credentials and would also bypass the user's own payment
 * and identity verification on their site.
 *
 * What this tool DOES do, honestly and usefully: builds a correctly parameterised
 * MakeMyTrip flight-search URL (origin, destination, dates, travellers, cabin class)
 * so the agent can hand the user a single link that lands them straight on live
 * search results for their trip, ready to pick a flight and pay on MakeMyTrip itself.
 */
@Slf4j
@Component
public class FlightSearchTool {

    private static final DateTimeFormatter MMT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Tool(description = """
            Generate a MakeMyTrip flight search link for a trip between two Indian cities.
            This does NOT complete a booking (no third-party site can be booked on directly
            by an AI agent without that site's own login/payment) — it returns a ready,
            pre-filled MakeMyTrip search URL so the user can pick a flight and pay themselves.
            Use this after the user has decided on travel dates, ideally after checking the
            weather forecast for the destination first.
            """)
    public FlightSearchLink searchFlights(
            @ToolParam(description = "City the traveller departs from, e.g. 'Mumbai'") String originCity,
            @ToolParam(description = "Destination city in India, e.g. 'Goa'") String destinationCity,
            @ToolParam(description = "Departure date in yyyy-MM-dd format") String departureDate,
            @ToolParam(description = "Return date in yyyy-MM-dd format, omit or leave blank for one-way", required = false) String returnDate,
            @ToolParam(description = "Number of travellers, default 1", required = false) Integer travellers,
            @ToolParam(description = "Cabin class: economy, premium_economy, business. Default economy", required = false) String cabinClass) {

        IndianCities.CityInfo origin = IndianCities.lookup(originCity);
        IndianCities.CityInfo destination = IndianCities.lookup(destinationCity);

        if (origin == null) {
            throw new IllegalArgumentException("Unknown origin city '" + originCity + "'. Use a major Indian city name.");
        }
        if (destination == null) {
            throw new IllegalArgumentException("Unknown destination city '" + destinationCity + "'. Use a major Indian city name.");
        }

        LocalDate depDate = LocalDate.parse(departureDate);
        LocalDate retDate = (returnDate != null && !returnDate.isBlank()) ? LocalDate.parse(returnDate) : null;
        int paxCount = (travellers != null && travellers > 0) ? travellers : 1;
        String cabin = (cabinClass != null && !cabinClass.isBlank()) ? cabinClass.toUpperCase() : "ECONOMY";

        boolean roundTrip = retDate != null;

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString("https://www.makemytrip.com/flight/search")
                .queryParam("tripType", roundTrip ? "R" : "O")
                .queryParam("itinerary", origin.iataCode() + "-" + destination.iataCode() + "-" + depDate.format(MMT_DATE_FORMAT))
                .queryParam("paxType", "A-" + paxCount + "_C-0_I-0")
                .queryParam("cabinClass", cabin)
                .queryParam("intl", "false");

        if (roundTrip) {
            builder.queryParam("itinerary2", destination.iataCode() + "-" + origin.iataCode() + "-" + retDate.format(MMT_DATE_FORMAT));
        }

        String url = builder.build().toUriString();

        log.info("Built MakeMyTrip search link: {}", url);

        String note = "This link opens MakeMyTrip's live search results for your route and dates. "
                + "Pick a flight and complete payment directly on MakeMyTrip — no AI agent can finish a "
                + "real purchase on a third-party site on your behalf, since that requires your own "
                + "login, payment details, and identity verification.";

        return new FlightSearchLink(
                origin.displayName(), origin.iataCode(),
                destination.displayName(), destination.iataCode(),
                depDate, retDate, paxCount, cabin, url, note
        );
    }
}
