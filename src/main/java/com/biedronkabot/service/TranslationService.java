package com.biedronkabot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Translates Polish text to Ukrainian using the unofficial Google Translate
 * endpoint — no API key required.
 *
 * All names are batched into a single HTTP request using a sentinel separator
 * so we only make one network call per report regardless of offer count.
 */
public class TranslationService {

    private static final String URL =
            "https://translate.googleapis.com/translate_a/single" +
            "?client=gtx&sl=pl&tl=uk&dt=t&q=";

    // A separator that Google Translate leaves untouched
    private static final String SEP = " ||| ";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Translates a list of Polish strings to Ukrainian in one HTTP call.
     * On any failure the original Polish strings are returned as-is.
     */
    public List<String> translateAll(List<String> texts) {
        if (texts.isEmpty()) return List.of();
        try {
            String combined    = String.join(SEP, texts);
            String translated  = callApi(combined);
            String[] parts     = translated.split("\\s*\\|\\|\\|\\s*");

            List<String> result = new ArrayList<>();
            for (int i = 0; i < texts.size(); i++) {
                result.add(i < parts.length ? parts[i].trim() : texts.get(i));
            }
            return result;
        } catch (Exception e) {
            System.err.println("Translation failed: " + e.getMessage());
            return new ArrayList<>(texts);
        }
    }

    private String callApi(String text) throws Exception {
        String encoded = URLEncoder.encode(text, StandardCharsets.UTF_8);
        HttpResponse<String> resp = http.send(
                HttpRequest.newBuilder()
                        .uri(URI.create(URL + encoded))
                        .header("User-Agent", "Mozilla/5.0")
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        if (resp.statusCode() != 200)
            throw new Exception("HTTP " + resp.statusCode());

        // Response: [[["translatedChunk","originalChunk"],...],"pl",...]
        // Concatenate all translated chunks from index [0][n][0]
        JsonNode root = mapper.readTree(resp.body());
        StringBuilder sb = new StringBuilder();
        for (JsonNode sentence : root.get(0)) {
            JsonNode t = sentence.get(0);
            if (t != null && !t.isNull()) sb.append(t.asText());
        }
        return sb.toString().trim();
    }
}
