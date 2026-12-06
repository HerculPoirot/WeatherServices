# WeatherServices

Spring Boot web service + web frontend that shows the weather for any location over a chosen
time frame — from 1940 up to 14 days ahead. Past days come from the historical archive, recent
and future days from the forecast; both are combined into one report with a summary, chart and
day-by-day table.

- **Backend:** Java 25+, Spring Boot 4.2 (Web MVC, Data MongoDB, Validation), Maven
- **Database:** MongoDB — caches every fetched day and stores saved locations
- **Frontend:** plain HTML/CSS/JS + Chart.js, served by the same app at `http://localhost:8081`
- **Weather data:** [Open-Meteo](https://open-meteo.com) (free, no API key)

## Running

1. **Start MongoDB** (any one of):
   ```bash
   docker compose up -d                                  # uses compose.yaml
   # or
   brew tap mongodb/brew && brew install mongodb-community && brew services start mongodb-community
   ```
   A different server can be used via `MONGODB_URI`, e.g.
   `MONGODB_URI=mongodb+srv://user:pass@cluster/weather`.

2. **Start the app**
   - IntelliJ: open `pom.xml` → *Load Maven Project*, then run `WeatherApplication`.
   - Command line: `mvn spring-boot:run`

3. Open <http://localhost:8081>.

Run the tests with `mvn test` (they don't need MongoDB or network access).

## REST API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/weather?lat=52.52&lon=13.41&start=2026-07-01&end=2026-07-31&units=metric` | Daily weather + summary for the time frame (`units`: `metric` or `imperial`) |
| `GET` | `/api/locations/search?q=Berlin` | Find places by name |
| `GET` | `/api/locations/saved` | List saved locations |
| `POST` | `/api/locations/saved` | Save a location `{"name","region","country","latitude","longitude"}` |
| `DELETE` | `/api/locations/saved/{id}` | Remove a saved location |

Rules for the time frame: `start <= end`, at most 366 days, not before 1940-01-01, not later than
today + 14 days. Errors are returned as RFC 9457 problem JSON, e.g.
`{"status":400,"detail":"end date must not be before start date"}`.

## How caching works

Each day is stored in the `daily_weather` collection, keyed by location (rounded to ~1 km),
units and date.

- Days older than 5 days are **historical** and never change, so they are fetched only once.
- Newer days are **forecasts** and are refreshed after `weather.forecast-cache-ttl` (1 hour).
- The archive lags a few days behind; days it can't provide yet are filled from the forecast
  API and upgraded to historical data later.

All settings live in `src/main/resources/application.properties`.
