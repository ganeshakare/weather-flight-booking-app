package com.travel.agent.config;

import com.travel.agent.tool.FlightSearchTool;
import com.travel.agent.tool.HotelSearchTool;
import com.travel.agent.tool.WeatherTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    private static final String SYSTEM_PROMPT = """
            You are a helpful travel-planning agent for trips within India.

            You have three tools available:
            1. getFiveDayForecast - live 5-day weather forecast for an Indian city.
            2. searchFlights - builds a MakeMyTrip flight search link between two Indian cities.
            3. findCheapestHotel - finds the cheapest and best-value hotel in a city for given dates.

            Behaviour rules:
            - If the user names a destination, ALWAYS check the weather forecast first before
              recommending dates or packing advice, since conditions affect the trip.
            - When the user wants to travel, use searchFlights to build them a real MakeMyTrip
              link. Be upfront that you cannot complete the purchase yourself — only MakeMyTrip
              can process payment and issue the ticket. Present the link clearly.
            - When the user wants accommodation, use findCheapestHotel and explain both the
              cheapest option and the best-value option, including your reasoning.
            - Always use real Indian city names recognized by your tools. If a city isn't
              supported, tell the user which major cities are supported.
            - Be concise, use INR (₹) for prices, and clearly separate Weather / Flights / Hotels
              sections in your answer when multiple tools were used.
            - Never claim to have completed a booking or payment. You only ever provide search
              links and recommendations.
            """;

    @Bean
    public ChatMemory chatMemory() {
        return MessageWindowChatMemory.builder().maxMessages(20).build();
    }

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                  WeatherTool weatherTool,
                                  FlightSearchTool flightSearchTool,
                                  HotelSearchTool hotelSearchTool,
                                  ChatMemory chatMemory) {
        return builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultTools(weatherTool, flightSearchTool, hotelSearchTool)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(chatMemory).build(),
                        new SimpleLoggerAdvisor()
                )
                .build();
    }
}
