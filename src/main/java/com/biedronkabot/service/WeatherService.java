package com.biedronkabot.service;

import com.biedronkabot.model.WeatherForecast;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Uses Open-Meteo (https://open-meteo.com) — free, no API key required.
 */
public class WeatherService {

    private static final String GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL  = "https://api.open-meteo.com/v1/forecast";
    private static final Locale PL = new Locale("pl", "PL");

    private final String city;
    private final HttpClient http;
    private final ObjectMapper mapper;

    public WeatherService(String city) {
        this.city   = city;
        this.http   = HttpClient.newHttpClient();
        this.mapper = new ObjectMapper();
    }

    public List<WeatherForecast> getTodayAndTomorrow() throws IOException, InterruptedException {
        double[] coords = geocode(city);
        return fetchForecast(coords[0], coords[1]);
    }

    private double[] geocode(String cityName) throws IOException, InterruptedException {
        String url = GEOCODING_URL + "?name="
                + URLEncoder.encode(cityName, StandardCharsets.UTF_8)
                + "&count=1&language=pl&format=json";
        JsonNode results = fetch(url).get("results");
        if (results == null || results.isEmpty()) {
            throw new IOException("City not found: " + cityName);
        }
        JsonNode loc = results.get(0);
        return new double[]{ loc.get("latitude").asDouble(), loc.get("longitude").asDouble() };
    }

    private List<WeatherForecast> fetchForecast(double lat, double lon)
            throws IOException, InterruptedException {

        String url = FORECAST_URL
                + "?latitude=" + lat
                + "&longitude=" + lon
                + "&daily=temperature_2m_max,temperature_2m_min,weathercode"
                + ",windspeed_10m_max,precipitation_sum"
                + "&timezone=Europe%2FWarsaw"
                + "&forecast_days=2";

        JsonNode daily = fetch(url).get("daily");

        JsonNode times   = daily.get("time");
        JsonNode maxTemp = daily.get("temperature_2m_max");
        JsonNode minTemp = daily.get("temperature_2m_min");
        JsonNode wcodes  = daily.get("weathercode");
        JsonNode wind    = daily.get("windspeed_10m_max");
        JsonNode precip  = daily.get("precipitation_sum");

        List<WeatherForecast> result = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            LocalDate date  = LocalDate.parse(times.get(i).asText());
            int       code  = wcodes.get(i).asInt();
            String    month = date.getMonth().getDisplayName(TextStyle.FULL, PL);
            String    label = (i == 0 ? "Dziś" : "Jutro")
                            + " (" + date.getDayOfMonth() + " " + month + ")";

            // Open-Meteo wind is in km/h — convert to m/s
            double windMs = Math.round(wind.get(i).asDouble() / 3.6 * 10.0) / 10.0;
            double rain   = Math.round(precip.get(i).asDouble() * 10.0) / 10.0;

            result.add(new WeatherForecast(label,
                    (int) Math.round(minTemp.get(i).asDouble()),
                    (int) Math.round(maxTemp.get(i).asDouble()),
                    wmoDescription(code), rain, windMs, wmoEmoji(code)));
        }
        return result;
    }

    private JsonNode fetch(String url) throws IOException, InterruptedException {
        HttpResponse<String> resp = http.send(
                HttpRequest.newBuilder().uri(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("HTTP " + resp.statusCode() + ": " + resp.body());
        }
        return mapper.readTree(resp.body());
    }

    private static String wmoDescription(int code) {
        return switch (code) {
            case 0       -> "Bezchmurnie";
            case 1       -> "Głównie bezchmurnie";
            case 2       -> "Częściowe zachmurzenie";
            case 3       -> "Zachmurzenie";
            case 45, 48  -> "Mgła";
            case 51      -> "Lekka mżawka";
            case 53      -> "Umiarkowana mżawka";
            case 55      -> "Intensywna mżawka";
            case 61      -> "Lekki deszcz";
            case 63      -> "Umiarkowany deszcz";
            case 65      -> "Intensywny deszcz";
            case 71      -> "Lekkie opady śniegu";
            case 73      -> "Umiarkowane opady śniegu";
            case 75      -> "Intensywne opady śniegu";
            case 77      -> "Ziarna śniegu";
            case 80      -> "Lekkie przelotne opady";
            case 81      -> "Umiarkowane przelotne opady";
            case 82      -> "Intensywne przelotne opady";
            case 85      -> "Przelotne opady śniegu";
            case 86      -> "Intensywne przelotne opady śniegu";
            case 95      -> "Burza";
            case 96, 99  -> "Burza z gradem";
            default      -> "Zróżnicowane warunki";
        };
    }

    private static String wmoEmoji(int code) {
        if (code == 0)                return "☀️";
        if (code == 1)                return "🌤️";
        if (code == 2)                return "⛅";
        if (code == 3)                return "☁️";
        if (code >= 45 && code <= 48) return "🌫️";
        if (code >= 51 && code <= 55) return "🌦️";
        if (code >= 61 && code <= 65) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌧️";
        if (code >= 85 && code <= 86) return "🌨️";
        if (code >= 95 && code <= 99) return "⛈️";
        return "🌡️";
    }
}
