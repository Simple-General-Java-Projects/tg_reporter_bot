package com.biedronkabot.service;

import com.biedronkabot.model.Offer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BiedronkaService {

    public static final String OFFERS_URL = "https://www.biedronka.pl/pl/nowa-oferta";

    private static final String FALLBACK_URL = "https://blix.pl/sklep/biedronka/";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final int TIMEOUT_MS = 15_000;
    private static final int MAX_OFFERS = 10;

    // Matches date ranges like "21.05 - 27.05.2026 r." or "18.05–23.05.2026"
    private static final Pattern DATE_RANGE =
            Pattern.compile("\\d{1,2}\\.\\d{2}(?:\\.\\d{2,4})?\\s*[-–—]\\s*\\d{1,2}\\.\\d{2}(?:\\.\\d{2,4})?(?:\\s*r\\.)?");

    public List<Offer> getCurrentOffers() throws IOException {
        try {
            List<Offer> offers = scrapeOfficialSite();
            if (!offers.isEmpty()) return offers;
            System.err.println("No offers found on official site, trying fallback...");
        } catch (IOException e) {
            System.err.println("Official site scraping failed (" + e.getMessage() + "), trying fallback...");
        }
        return scrapeFallback();
    }

    // Weekend and Monday offers: return the same active leaflets;
    // individual day-level product filtering is not supported without a leaflet parser.
    public List<Offer> getWeekendOffers() throws IOException {
        return getCurrentOffers();
    }

    public List<Offer> getMondayOffers() throws IOException {
        return getCurrentOffers();
    }

    // ── Official biedronka.pl scraping ────────────────────────────────────────

    private List<Offer> scrapeOfficialSite() throws IOException {
        Document doc = Jsoup.connect(OFFERS_URL)
                .userAgent(USER_AGENT)
                .timeout(TIMEOUT_MS)
                .header("Accept-Language", "pl-PL,pl;q=0.9,en;q=0.8")
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Upgrade-Insecure-Requests", "1")
                .referrer("https://www.google.pl/")
                .followRedirects(true)
                .get();

        return parsePressLinks(doc);
    }

    private List<Offer> parsePressLinks(Document doc) {
        List<Offer> offers = new ArrayList<>();
        Set<String> seenUrls = new LinkedHashSet<>();

        Elements links = doc.select("a[href*=\"press,id\"], a[href*=\"/pl/press\"]");

        for (Element link : links) {
            if (offers.size() >= MAX_OFFERS) break;

            String href = link.attr("href");
            if (href.isEmpty()) continue;
            if (!href.startsWith("http")) href = "https://www.biedronka.pl" + href;

            // Deduplicate — ignore fragment (#page=1)
            String baseHref = href.contains("#") ? href.substring(0, href.indexOf('#')) : href;
            if (!seenUrls.add(baseHref)) continue;

            String title = extractLinkTitle(link);
            String dateRange = findDateRange(link);

            if (title.isEmpty() && dateRange == null) continue;
            if (title.isEmpty()) title = "Gazetka Biedronka";

            offers.add(new Offer(title, null, null, null, dateRange, href));
        }

        return offers;
    }

    private String extractLinkTitle(Element link) {
        String text = link.ownText().trim();
        if (!text.isEmpty()) return text;

        text = link.text().trim();
        if (!text.isEmpty() && text.length() <= 120) return text;

        Element img = link.selectFirst("img[alt]");
        if (img != null && !img.attr("alt").isBlank()) return img.attr("alt").trim();

        return "";
    }

    private String findDateRange(Element link) {
        // 1. Link text itself
        Matcher m = DATE_RANGE.matcher(link.text());
        if (m.find()) return m.group().trim();

        // 2. Parent element text + siblings
        Element parent = link.parent();
        if (parent != null) {
            for (Element sibling : parent.children()) {
                m = DATE_RANGE.matcher(sibling.text());
                if (m.find()) return m.group().trim();
            }

            // 3. Grandparent
            Element grandParent = parent.parent();
            if (grandParent != null) {
                m = DATE_RANGE.matcher(grandParent.text());
                if (m.find()) return m.group().trim();
            }
        }

        return null;
    }

    // ── Fallback: blix.pl (product-level data) ────────────────────────────────

    private List<Offer> scrapeFallback() {
        try {
            Document doc = Jsoup.connect(FALLBACK_URL)
                    .userAgent(USER_AGENT)
                    .timeout(TIMEOUT_MS)
                    .header("Accept-Language", "pl-PL,pl;q=0.9")
                    .get();
            return parseFallbackDoc(doc);
        } catch (IOException e) {
            System.err.println("Fallback scraping also failed: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<Offer> parseFallbackDoc(Document doc) {
        List<Offer> offers = new ArrayList<>();
        String[] selectors = {
            ".product", ".offer", "article",
            "[class*='product']", "[class*='offer']", "[class*='deal']"
        };
        for (String selector : selectors) {
            Elements items = doc.select(selector);
            for (Element item : items) {
                if (offers.size() >= MAX_OFFERS) break;
                String name  = first(item, "h3", "h2", ".name", ".title", "[class*='name']");
                String price = first(item, ".price", "[class*='price']");
                if (name == null || name.length() < 3) continue;
                offers.add(new Offer(name, price, null, null, null));
            }
            if (!offers.isEmpty()) return offers;
        }
        return offers;
    }

    private String first(Element element, String... selectors) {
        for (String selector : selectors) {
            Element found = element.selectFirst(selector);
            if (found != null) {
                String text = found.text().trim();
                if (!text.isEmpty()) return text;
            }
        }
        return null;
    }
}
