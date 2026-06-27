# Trip-Maker Agent — Spring AI Travel Planner (Weather + Flights + Hotels, India)

An agentic Spring AI application that, from a single natural-language chat message, can:

1. **Check the live 5-day weather forecast** for an Indian city (real data, no API key needed — [Open-Meteo](https://open-meteo.com)).
2. **Build a ready-to-use MakeMyTrip flight search link** between two Indian cities for given dates.
3. **Find the cheapest hotel** in a city for given dates using an agentic scoring process (price vs. rating vs. cancellation flexibility).

The LLM (via Spring AI's `ChatClient` + `@Tool` methods) decides which of these to call and in what order, based on what you ask.

---

## ⚠️ Important — read this before using

**This was built and carefully reviewed, but not run end-to-end against a live Maven build**, because the sandbox I built it in has no network access to Maven Central (only a small dev-tool allowlist: npm/pypi/crates/GitHub). I verified what I could without that access:

- ✅ Every Spring AI class/package/method I used was checked against the **current GA (1.0.x) documentation** via live web search (not just training memory) — `@Tool`, `@ToolParam(required=false)`, `ChatClient.Builder.defaultTools()`, `MessageWindowChatMemory`, `MessageChatMemoryAdvisor.builder()`, etc.
- ✅ The **Open-Meteo API response shape** was confirmed against their live docs — it returns a `daily` object with parallel arrays (`time`, `temperature_2m_max`, `weathercode`, ...), which is exactly what `WeatherTool.parseForecast()` expects.
- ✅ The **date-formatting and scoring math** (MakeMyTrip URL date format, hotel value-score blend, weather-code decoding) was extracted and run standalone with plain `java` — all outputs checked by hand and passed.
- ❌ I could **not** run `mvn spring-boot:run` or a full compile in this environment, since it can't reach `repo.maven.apache.org`.

**What this means for you:** run `mvn clean compile` yourself as the first step (see below) before anything else. It's a standard Spring Boot 3.4 + Spring AI 1.0.0 project, so I'd expect it to compile cleanly, but you should verify on your machine, not take my word for it.

---

## Architecture

```
User chat message
        │
        ▼
ChatClient (Spring AI) ── system prompt describes the 3 tools & rules
        │
        ├─→ WeatherTool.getFiveDayForecast()      → Open-Meteo (live, free)
        ├─→ FlightSearchTool.searchFlights()       → builds MakeMyTrip deep link
        └─→ HotelSearchTool.findCheapestHotel()    → HotelProvider (pluggable)
                                                          └─ MockHotelProvider (default)
```

### Why flights and hotels don't "complete a booking"

MakeMyTrip has **no public booking API**. No legitimate integration — agentic or otherwise — can submit a real payment and issue a ticket on a third-party site without that site's own credentials, login, and payment flow. Claiming otherwise would be dishonest about what the code actually does.

What this app does instead, **and does well**:
- `FlightSearchTool` builds a **correct, pre-filled MakeMyTrip search URL** (origin/destination IATA codes, dates in `dd/MM/yyyy`, traveller count, cabin class, one-way vs round-trip) so you land directly on live search results and finish the booking yourself in a couple of clicks.
- `HotelSearchTool` is the "agentic" piece: it gathers multiple hotel candidates and applies a weighted decision policy (45% price, 30% rating, 15% review-volume confidence, 10%+ cancellation-flexibility bonus) to recommend both the **absolute cheapest** option and a **best-value** option, with reasoning explaining the trade-off — not just a `sort()` by price.

### Hotel data: mock by default, pluggable for production

There's no free, keyless hotel price API, so `MockHotelProvider` ships realistic placeholder pricing for Indian cities so the app runs immediately. Swap in real data with zero changes to the tool or prompt:

```java
@Service
@Primary
public class AmadeusHotelProvider implements HotelProvider {
    public List<HotelOffer> searchHotels(String city, LocalDate checkIn, LocalDate checkOut, int guests) {
        // call Amadeus Hotel Search API / Booking.com Demand API / etc.
    }
}
```
Then set `app.hotels.mock-enabled=false` in `application.yml`.

---

## Project layout

```
weather-travel-agent/
├── pom.xml
├── src/main/java/com/travel/agent/
│   ├── WeatherTravelAgentApplication.java
│   ├── config/AiConfig.java              ← ChatClient + system prompt + tool wiring
│   ├── controller/
│   │   ├── HomeController.java           ← serves the chat UI
│   │   ├── TravelAgentController.java    ← POST /api/chat
│   │   └── GlobalExceptionHandler.java
│   ├── tool/
│   │   ├── WeatherTool.java              ← @Tool: live 5-day forecast (Open-Meteo)
│   │   ├── FlightSearchTool.java         ← @Tool: MakeMyTrip search link builder
│   │   └── HotelSearchTool.java          ← @Tool: agentic cheapest/best-value hotel
│   ├── service/
│   │   ├── HotelProvider.java            ← interface, swap for a real API
│   │   └── MockHotelProvider.java        ← default sample data
│   └── model/                            ← DTOs (records) + IndianCities directory
├── src/main/resources/
│   ├── application.yml
│   └── templates/index.html              ← chat UI (vanilla JS, no build step)
```

---

## Setup

### 1. Prerequisites
- Java 17+ (the pom targets 17; bump `<java.version>` if you want 21)
- Maven 3.8+
- An OpenAI API key (or swap the starter — see below)

### 2. Get an API key and set it
```bash
export OPENAI_API_KEY=sk-...
```
(Spring AI reads `spring.ai.openai.api-key`, which `application.yml` maps from this env var.)

### 3. Build and run
```bash
cd weather-travel-agent
mvn clean install
mvn spring-boot:run
```

### 4. Open the app
Go to **http://localhost:8080**. Try:
> "I want to travel from Mumbai to Goa on 10 July for 3 nights, 2 people — check the weather, find me a flight, and the cheapest hotel."

Or call the API directly:
```bash
curl -X POST http://localhost:8080/api/chat \
  -H "Content-Type: application/json" \
  -d '{"message": "What is the weather like in Jaipur this week?"}'
```

---

## Using a different model provider

Swap `spring-ai-starter-model-openai` in `pom.xml` for any other Spring AI starter (Anthropic, Bedrock, Vertex AI, Azure OpenAI, Ollama) — the `ChatClient`/`@Tool` code in `AiConfig.java` and the tool classes don't change at all; only the dependency and `application.yml` provider block change. See the [Spring AI model docs](https://docs.spring.io/spring-ai/reference/api/chatmodel.html) for the exact property keys per provider.

---

## Supported cities

A static directory (`IndianCities.java`) currently covers: Delhi, Mumbai, Bangalore, Hyderabad, Chennai, Kolkata, Pune, Ahmedabad, Jaipur, Goa, Kochi, Lucknow, Chandigarh, Guwahati, Varanasi, Udaipur, Amritsar, Indore, Nagpur. Add more entries to the `CITIES` map as needed — each just needs a display name, IATA code, and lat/lon.

## Known limitations

- Hotel prices are **illustrative sample data**, not live, until you wire a real `HotelProvider`.
- City coverage is a fixed list (20 cities) rather than a full geocoding lookup — extend `IndianCities.java` or swap in a geocoding API for full coverage.
- No persistence: chat memory is in-process (`MessageWindowChatMemory`) and resets on restart. Swap in `JdbcChatMemoryRepository` for production.
- No retry/circuit-breaker around the Open-Meteo call; add Resilience4j if you need production hardening.
