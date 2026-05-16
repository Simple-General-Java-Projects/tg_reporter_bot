package com.biedronkabot.service;

import com.biedronkabot.model.Offer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class BiedronkaService {

    public static final String OFFERS_URL = "https://www.biedronka.pl/pl/nowa-oferta";

    private static final String PRIMARY_URL  = "https://biedronka.gazetkapromocyjna.com.pl/";
    private static final String FALLBACK_URL = "https://blix.pl/sklep/biedronka/";
    private static final String USER_AGENT   =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final int TIMEOUT_MS = 15_000;
    private static final int MAX_OFFERS  = 30;

    private static final String[] CONTAINER_SELECTORS = {
        ".product-tile", ".offer-tile", ".product-card", ".offer-card",
        ".product-item", ".offer-item", ".promo-item",
        "[class*='product-tile']", "[class*='offer-tile']",
        "article.product", "article.offer",
        "[data-product]", "[data-offer]",
        "table tr"
    };

    private static final String[] WEEKEND_KEYWORDS = {
        "sobota", "niedziela", "weekend", "sob-ndz", "najtańsza sob", "tani weekend"
    };

    private static final String[] MONDAY_KEYWORDS = {
        "poniedziałek", "pon.", "nowy tydzień", "od poniedziałku", "od pon"
    };

    public List<Offer> getCurrentOffers() throws IOException {
        return scrape(null);
    }

    public List<Offer> getWeekendOffers() throws IOException {
        return scrape(WEEKEND_KEYWORDS);
    }

    public List<Offer> getMondayOffers() throws IOException {
        return scrape(MONDAY_KEYWORDS);
    }

    // ── internals ─────────────────────────────────────────────────────────────

    private List<Offer> scrape(String[] keywords) throws IOException {
        try {
            return doScrape(PRIMARY_URL, keywords);
        } catch (IOException e) {
            System.err.println("Primary source failed (" + e.getMessage() + "), trying fallback...");
            return doScrape(FALLBACK_URL, keywords);
        }
    }

    private List<Offer> doScrape(String url, String[] keywords) throws IOException {
        Document doc = Jsoup.connect(url)
                .userAgent(USER_AGENT)
                .timeout(TIMEOUT_MS)
                .header("Accept-Language", "pl-PL,pl;q=0.9,en;q=0.8")
                .get();

        List<Offer> offers = parseWithSelectors(doc, keywords);

        if (offers.isEmpty() && keywords == null) {
            offers = fallbackPriceElements(doc);
        }

        return offers;
    }

    private List<Offer> parseWithSelectors(Document doc, String[] keywords) {
        for (String selector : CONTAINER_SELECTORS) {
            Elements items = doc.select(selector);
            if (items.isEmpty()) continue;

            List<Offer> result = new ArrayList<>();
            for (Element item : items) {
                if (result.size() >= MAX_OFFERS) break;

                String name     = first(item, ".product-name", ".offer-name", ".name", "h3", "h2", ".title", "td:first-child");
                String price    = first(item, ".price", ".current-price", ".offer-price", "[class*=price]", "td:nth-child(2)");
                String oldPrice = first(item, ".old-price", ".before-price", "[class*=old-price]", "[class*=before]");
                String discount = first(item, ".discount", "[class*=discount]", "[class*=save]", ".badge", ".label");
                String validity = first(item, ".validity", ".date", "[class*=date]", "[class*=valid]", ".period", "td:last-child");

                if (name == null || name.length() < 3) continue;
                if (name.equalsIgnoreCase("produkt") || name.equalsIgnoreCase("nazwa")) continue;

                if (keywords != null && !matchesAny(name, validity, item.text(), keywords)) continue;

                result.add(new Offer(name, price, oldPrice, discount, validity));
            }

            if (!result.isEmpty()) return result;
        }
        return new ArrayList<>();
    }

    private List<Offer> fallbackPriceElements(Document doc) {
        List<Offer> offers = new ArrayList<>();
        Elements priceEls = doc.select("[class*=price], [class*=Price]");
        for (Element el : priceEls) {
            if (offers.size() >= MAX_OFFERS) break;
            Element parent = el.parent();
            if (parent == null) continue;
            String fullText  = parent.text().trim();
            if (fullText.length() < 3 || fullText.length() > 200) continue;
            String priceText = el.text().trim();
            String nameText  = fullText.replace(priceText, "").trim();
            if (nameText.isEmpty() || priceText.isEmpty()) continue;
            offers.add(new Offer(nameText, priceText, null, null, null));
        }
        return offers;
    }

    private boolean matchesAny(String name, String validity, String fullText, String[] keywords) {
        String combined = ((name     == null ? "" : name)
                + " " + (validity == null ? "" : validity)
                + " " + fullText).toLowerCase();
        for (String kw : keywords) {
            if (combined.contains(kw)) return true;
        }
        return false;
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
