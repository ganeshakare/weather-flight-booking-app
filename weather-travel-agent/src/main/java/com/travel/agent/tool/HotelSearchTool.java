package com.travel.agent.tool;

import com.travel.agent.model.HotelModels.CheapestHotelResult;
import com.travel.agent.model.HotelModels.HotelOffer;
import com.travel.agent.service.HotelProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * The "agentic" hotel-finding tool. It doesn't just sort by price — it fetches
 * candidate hotels for the city/dates, then applies a small decision policy to
 * separate "cheapest overall" from "best value" (factoring in rating, review
 * volume, and cancellation flexibility), and explains its reasoning. The LLM
 * orchestrating this tool can also re-reason over the full candidate list it
 * returns, e.g. if the user adds a constraint like "near the airport".
 */
@Slf4j
@Component
public class HotelSearchTool {

    private final HotelProvider hotelProvider;

    public HotelSearchTool(HotelProvider hotelProvider) {
        this.hotelProvider = hotelProvider;
    }

    @Tool(description = """
            Find the cheapest hotel in a given Indian city for specific check-in/check-out dates,
            using an agentic decision process: it gathers multiple hotel candidates, then reasons
            about price vs. rating vs. free cancellation to recommend both the absolute cheapest
            option and a 'best value' option (which may cost slightly more but have much better
            ratings or free cancellation). Use this after the user has picked a destination city
            and travel dates, ideally informed by the weather forecast and flight search.
            """)
    public CheapestHotelResult findCheapestHotel(
            @ToolParam(description = "City in India to search hotels in, e.g. 'Goa'") String city,
            @ToolParam(description = "Check-in date in yyyy-MM-dd format") String checkIn,
            @ToolParam(description = "Check-out date in yyyy-MM-dd format") String checkOut,
            @ToolParam(description = "Number of guests, default 2", required = false) Integer guests) {

        LocalDate checkInDate = LocalDate.parse(checkIn);
        LocalDate checkOutDate = LocalDate.parse(checkOut);
        int guestCount = (guests != null && guests > 0) ? guests : 2;

        if (!checkOutDate.isAfter(checkInDate)) {
            throw new IllegalArgumentException("checkOut date must be after checkIn date.");
        }

        long nights = ChronoUnit.DAYS.between(checkInDate, checkOutDate);

        log.info("Agentic hotel search: city={}, checkIn={}, checkOut={}, nights={}, guests={}",
                city, checkInDate, checkOutDate, nights, guestCount);

        List<HotelOffer> candidates = hotelProvider.searchHotels(city, checkInDate, checkOutDate, guestCount);

        if (candidates.isEmpty()) {
            throw new IllegalStateException("No hotel candidates found for " + city + " on these dates.");
        }

        // --- Step 1: absolute cheapest by price per night ---
        HotelOffer cheapest = candidates.stream()
                .min(Comparator.comparingDouble(HotelOffer::pricePerNightInr))
                .orElseThrow();

        // --- Step 2: agentic re-ranking for "best value" ---
        // Score = normalized rating weight - normalized price penalty + cancellation/review bonuses.
        // This is the "agent reasoning" step: it doesn't just pick min(price), it weighs trade-offs.
        double maxPrice = candidates.stream().mapToDouble(HotelOffer::pricePerNightInr).max().orElse(1);
        double minPrice = candidates.stream().mapToDouble(HotelOffer::pricePerNightInr).min().orElse(0);
        double priceRange = Math.max(1, maxPrice - minPrice);

        HotelOffer bestValue = candidates.stream()
                .max(Comparator.comparingDouble(h -> valueScore(h, minPrice, priceRange)))
                .orElseThrow();

        String reasoning = buildReasoning(cheapest, bestValue, candidates.size(), nights);

        return new CheapestHotelResult(
                city, checkInDate, checkOutDate, (int) nights, guestCount,
                cheapest, bestValue, candidates, reasoning
        );
    }

    private double valueScore(HotelOffer h, double minPrice, double priceRange) {
        double normalizedPriceScore = 1.0 - ((h.pricePerNightInr() - minPrice) / priceRange); // cheaper = higher
        double ratingScore = h.ratingOutOf5() / 5.0;
        double reviewConfidence = Math.min(1.0, h.numberOfReviews() / 1000.0); // more reviews = more trustworthy
        double cancellationBonus = h.freeCancellation() ? 0.1 : 0.0;

        // Weighted blend: price matters most, then rating, then review volume, then flexibility.
        return (0.45 * normalizedPriceScore) + (0.30 * ratingScore) + (0.15 * reviewConfidence) + (0.10 + cancellationBonus);
    }

    private String buildReasoning(HotelOffer cheapest, HotelOffer bestValue, int candidateCount, long nights) {
        StringBuilder sb = new StringBuilder();
        sb.append("Evaluated ").append(candidateCount).append(" hotel options for ").append(nights).append(" night(s). ");
        sb.append("'").append(cheapest.name()).append("' in ").append(cheapest.area())
                .append(" is the absolute cheapest at \u20b9").append((int) cheapest.pricePerNightInr()).append("/night");
        sb.append(" (rated ").append(cheapest.ratingOutOf5()).append("/5). ");

        if (cheapest.name().equals(bestValue.name())) {
            sb.append("It is also the best overall value - no better trade-off was found.");
        } else {
            sb.append("However, '").append(bestValue.name()).append("' in ").append(bestValue.area())
                    .append("' was flagged as better OVERALL VALUE at \u20b9").append((int) bestValue.pricePerNightInr())
                    .append("/night, rated ").append(bestValue.ratingOutOf5()).append("/5 with ")
                    .append(bestValue.numberOfReviews()).append(" reviews")
                    .append(bestValue.freeCancellation() ? " and free cancellation." : ".")
                    .append(" Recommend this if a slightly higher price is acceptable for better quality/flexibility.");
        }
        return sb.toString();
    }
}
