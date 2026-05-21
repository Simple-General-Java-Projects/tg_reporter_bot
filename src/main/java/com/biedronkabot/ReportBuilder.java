package com.biedronkabot;

import com.biedronkabot.model.Offer;
import com.biedronkabot.model.WeatherForecast;
import com.biedronkabot.service.BiedronkaService;
import com.biedronkabot.service.TranslationService;
import com.biedronkabot.service.WeatherService;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class ReportBuilder {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd.MM.yyyy", new Locale("pl"));

    // Table column widths (chars). Cyrillic & Latin are same width in Telegram's monospace font.
    private static final int COL_UA   = 20;
    private static final int COL_PL   = 22;
    private static final int COL_COND = 14;
    private static final int LINE_LEN = COL_UA + 3 + COL_PL + 3 + COL_COND;

    private final BiedronkaService  biedronkaService;
    private final WeatherService    weatherService;
    private final TranslationService translationService;

    public ReportBuilder(BiedronkaService biedronkaService, WeatherService weatherService) {
        this.biedronkaService  = biedronkaService;
        this.weatherService    = weatherService;
        this.translationService = new TranslationService();
    }

    public String build() {
        StringBuilder sb    = new StringBuilder();
        LocalDate today     = LocalDate.now();
        DayOfWeek dow       = today.getDayOfWeek();
        boolean isFriday    = dow == DayOfWeek.FRIDAY;
        boolean isSunday    = dow == DayOfWeek.SUNDAY;

        // ── Biedronka offers ─────────────────────────────────────────────────
        sb.append("🛒 <b>Oferty Biedronka — ").append(today.format(DATE_FMT)).append("</b>\n\n");

        try {
            List<Offer> offers = biedronkaService.getCurrentOffers();
            if (offers.isEmpty()) sb.append("Brak ofert lub nie udało się pobrać danych.\n");
            else                  appendOffers(sb, offers);
        } catch (Exception e) {
            sb.append("⚠️ Błąd pobierania ofert: ").append(e.getMessage()).append("\n");
        }

        // Friday → preview weekend offers
        if (isFriday) {
            sb.append("\n🗓️ <b>Oferty na weekend (Sob–Ndz):</b>\n");
            try {
                List<Offer> weekend = biedronkaService.getWeekendOffers();
                if (weekend.isEmpty()) sb.append("Brak dodatkowych ofert weekendowych.\n");
                else                   appendOffers(sb, weekend);
            } catch (Exception e) {
                sb.append("⚠️ ").append(e.getMessage()).append("\n");
            }
        }

        // Sunday → preview Monday offers
        if (isSunday) {
            sb.append("\n📅 <b>Oferty na poniedziałek:</b>\n");
            try {
                List<Offer> monday = biedronkaService.getMondayOffers();
                if (monday.isEmpty()) sb.append("Brak znanych ofert na poniedziałek.\n");
                else                  appendOffers(sb, monday);
            } catch (Exception e) {
                sb.append("⚠️ ").append(e.getMessage()).append("\n");
            }
        }

        // Source link
        sb.append("\n🔗 <a href=\"").append(BiedronkaService.OFFERS_URL)
          .append("\">Wszystkie oferty Biedronka</a>\n");

        // ── Weather ──────────────────────────────────────────────────────────
        sb.append("\n──────────────────────\n");
        sb.append("🌤️ <b>Prognoza pogody</b>\n\n");

        try {
            for (WeatherForecast f : weatherService.getTodayAndTomorrow()) {
                sb.append(f.getEmoji()).append(" <b>").append(f.getLabel()).append("</b>\n");
                sb.append("   🌡️ ").append(f.getTempMin()).append("°C – ")
                  .append(f.getTempMax()).append("°C\n");
                sb.append("   ☁️ ").append(f.getDescription()).append("\n");
                sb.append("   🌧️ Opady: ").append(f.getPrecipitationMm()).append(" mm\n");
                sb.append("   💨 Wiatr: ").append(f.getWindSpeedMs()).append(" m/s\n\n");
            }
        } catch (Exception e) {
            sb.append("⚠️ Błąd pobierania pogody: ").append(e.getMessage()).append("\n");
        }

        return sb.toString();
    }

    // ── Offer rendering ───────────────────────────────────────────────────────

    private void appendOffers(StringBuilder sb, List<Offer> offers) {
        boolean hasLinks = offers.stream().anyMatch(o -> o.getUrl() != null);
        if (hasLinks) appendLinkedOffers(sb, offers);
        else          appendOffersTable(sb, offers);
    }

    private void appendLinkedOffers(StringBuilder sb, List<Offer> offers) {
        for (Offer o : offers) {
            if (o.getValidUntil() != null && !o.getValidUntil().isBlank()) {
                sb.append("📅 <b>").append(o.getValidUntil()).append("</b>\n");
            }
            if (o.getUrl() != null) {
                sb.append("🔗 <a href=\"").append(o.getUrl()).append("\">")
                  .append(o.getName()).append("</a>\n");
            } else {
                sb.append("📌 ").append(o.getName()).append("\n");
            }
            sb.append("\n");
        }
    }

    private void appendOffersTable(StringBuilder sb, List<Offer> offers) {
        List<String> names        = offers.stream().map(Offer::getName).toList();
        List<String> translations = translationService.translateAll(names);

        sb.append("<pre>");
        // Header
        sb.append(pad("UA переклад", COL_UA)).append(" | ")
          .append(pad("PL Produkt",  COL_PL)).append(" | ")
          .append("Warunki").append("\n");
        sb.append("─".repeat(LINE_LEN)).append("\n");

        for (int i = 0; i < offers.size(); i++) {
            Offer  o    = offers.get(i);
            String ua   = i < translations.size() ? translations.get(i) : o.getName();
            String cond = buildConditions(o);
            sb.append(pad(ua,           COL_UA)).append(" | ")
              .append(pad(o.getName(),  COL_PL)).append(" | ")
              .append(pad(cond,         COL_COND)).append("\n");
        }
        sb.append("</pre>\n");
    }

    private static String buildConditions(Offer o) {
        StringBuilder sb = new StringBuilder();
        if (o.getPrice() != null && !o.getPrice().isBlank())
            sb.append(o.getPrice());
        if (o.getDiscount() != null && !o.getDiscount().isBlank() && !o.getDiscount().equals("—"))
            sb.append(sb.length() > 0 ? " " : "").append(o.getDiscount());
        if (o.getValidUntil() != null && !o.getValidUntil().isBlank() && !o.getValidUntil().equals("—"))
            sb.append(sb.length() > 0 ? " " : "").append(o.getValidUntil());
        return sb.toString();
    }

    private static String pad(String s, int width) {
        if (s == null) s = "";
        if (s.length() > width) s = s.substring(0, width - 1) + "…";
        return String.format("%-" + width + "s", s);
    }
}
