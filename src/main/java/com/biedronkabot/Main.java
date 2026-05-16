package com.biedronkabot;

import com.biedronkabot.bot.BiedronkaBot;
import com.biedronkabot.scheduler.DailyScheduler;
import com.biedronkabot.service.BiedronkaService;
import com.biedronkabot.service.WeatherService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Properties;

public class Main {

    private static final int MAX_MSG_LEN = 4000;

    public static void main(String[] args) throws Exception {
        Properties cfg = loadConfig();

        String botToken    = required(cfg, "telegram.bot.token");
        String botUsername = cfg.getProperty("telegram.bot.username", "BiedronkaBot");
        String chatId      = required(cfg, "telegram.chat.id");
        String city        = cfg.getProperty("openweather.city", "Warsaw");

        boolean oneShot = args.length > 0 && "--once".equals(args[0]);

        if (oneShot) {
            System.out.println("One-shot mode: building report...");
            String report = new ReportBuilder(
                    new BiedronkaService(),
                    new WeatherService(city)
            ).build();
            sendViaHttp(botToken, chatId, report);
            System.out.println("Report sent. Exiting.");
        } else {
            BiedronkaBot bot = new BiedronkaBot(botToken, botUsername, chatId, city);
            try {
                new TelegramBotsApi(DefaultBotSession.class).registerBot(bot);
                System.out.println("Bot registered. Listening for /check commands.");
            } catch (TelegramApiException e) {
                System.err.println("Failed to register bot: " + e.getMessage());
                System.exit(1);
            }
            DailyScheduler scheduler = new DailyScheduler(bot);
            scheduler.start();
            Runtime.getRuntime().addShutdownHook(new Thread(scheduler::stop));
        }
    }

    // ── HTTP send (used by --once / GitHub Actions) ───────────────────────────

    private static void sendViaHttp(String token, String chatId, String text) throws Exception {
        if (text.length() > MAX_MSG_LEN) {
            int split = text.lastIndexOf('\n', MAX_MSG_LEN);
            if (split < 0) split = MAX_MSG_LEN;
            sendViaHttp(token, chatId, text.substring(0, split));
            sendViaHttp(token, chatId, text.substring(split).stripLeading());
            return;
        }

        ObjectMapper mapper = new ObjectMapper();
        ObjectNode body = mapper.createObjectNode();
        body.put("chat_id", chatId);
        body.put("text", text);
        body.put("parse_mode", "HTML");
        body.put("disable_web_page_preview", true);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.telegram.org/bot" + token + "/sendMessage"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new IOException("Telegram API error " + response.statusCode() + ": " + response.body());
        }
    }

    // ── Config loading ────────────────────────────────────────────────────────

    /**
     * Loads config.properties from the classpath, then overrides any key with
     * a matching environment variable (used by GitHub Actions secrets).
     *
     * Mapping:
     *   TELEGRAM_BOT_TOKEN     → telegram.bot.token
     *   TELEGRAM_CHAT_ID       → telegram.chat.id
     *   TELEGRAM_BOT_USERNAME  → telegram.bot.username
     *   WEATHER_CITY           → openweather.city
     */
    private static Properties loadConfig() {
        Properties props = new Properties();
        try (InputStream is = Main.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (is != null) props.load(is);
        } catch (IOException e) {
            System.err.println("Warning: could not read config.properties: " + e.getMessage());
        }
        overrideFromEnv(props, "telegram.bot.token",    "TELEGRAM_BOT_TOKEN");
        overrideFromEnv(props, "telegram.chat.id",      "TELEGRAM_CHAT_ID");
        overrideFromEnv(props, "telegram.bot.username", "TELEGRAM_BOT_USERNAME");
        overrideFromEnv(props, "openweather.city",      "WEATHER_CITY");
        return props;
    }

    private static void overrideFromEnv(Properties props, String key, String envVar) {
        String val = System.getenv(envVar);
        if (val != null && !val.isBlank()) props.setProperty(key, val);
    }

    private static String required(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank() || value.startsWith("YOUR_")) {
            System.err.println("Missing required config: " + key
                    + " (set via config.properties or env var)");
            System.exit(1);
        }
        return value.trim();
    }
}
