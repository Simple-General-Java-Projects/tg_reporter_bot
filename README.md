# Biedronka Daily Bot

A Java Telegram bot that sends you every morning at **08:00 Warsaw time**:
- Current Biedronka special offers in a table with Ukrainian translation
- On **Fridays**: also weekend (Sat–Sun) offers
- On **Sundays**: preview of Monday offers
- Weather forecast for today and tomorrow (via Open-Meteo, no API key needed)

---

## Setup

### 1. Create a Telegram Bot
1. Open Telegram → message **@BotFather** → send `/newbot`
2. Copy the **bot token**
3. Find your **chat ID** by messaging **@userinfobot**
4. Add the bot to your chat/group and send it `/start`

### 2. Configure
Edit `src/main/resources/config.properties`:

```properties
telegram.bot.token=YOUR_BOT_TOKEN
telegram.chat.id=YOUR_CHAT_ID
telegram.bot.username=YourBotUsername
openweather.city=Warsaw
```

> `config.properties` is gitignored — safe to put real values here locally.
> For CI, set the equivalent environment variables (see GitHub Actions section).

### 3. Build & Run

**Requirements:** Java 17+, Maven 3.6+

```bash
mvn package -q

# Send report once and exit (also used by GitHub Actions)
java -jar target/biedronka-bot-1.0-SNAPSHOT-jar-with-dependencies.jar --once

# Daemon mode: long-polling bot + daily 08:00 scheduler
java -jar target/biedronka-bot-1.0-SNAPSHOT-jar-with-dependencies.jar
```

---

## GitHub Actions

The workflow in `.github/workflows/daily-report.yml` runs daily at 06:00 UTC (= 08:00 Warsaw summer time).

Add these secrets in **Settings → Secrets and variables → Actions**:

| Secret | Value |
|---|---|
| `TELEGRAM_BOT_TOKEN` | from @BotFather |
| `TELEGRAM_CHAT_ID` | your chat ID |
| `TELEGRAM_BOT_USERNAME` | your bot's username |
| `WEATHER_CITY` | e.g. `Warsaw` (optional) |

Trigger manually anytime via **Actions → Daily Biedronka Report → Run workflow**.

---

## Commands

| Command  | Description              |
|----------|--------------------------|
| `/start` | Trigger a report now     |
| `/check` | Same as `/start`         |

---

## Example Message

```
🛒 Oferty Biedronka — 17.05.2026

UA переклад           | PL Produkt             | Warunki
──────────────────────────────────────────────────────────
Крила курки           | Skrzydełka z kurczaka  | 7,99 zł
Копчений лосось       | Łosoś wędzony          | 6,50 zł
Питний йогурт Skyr    | Jogurt pitny Skyr      | 2,75 zł

🔗 Wszystkie oferty Biedronka

──────────────────────
🌤️ Prognoza pogody

☀️ Dziś (17 maja)
   🌡️ 18°C – 24°C
   ☁️ Bezchmurnie
   🌧️ Opady: 0.0 mm
   💨 Wiatr: 3.2 m/s
```

---

## Notes

- Weather data comes from [Open-Meteo](https://open-meteo.com) — free, no API key.
- Offers are scraped from `biedronka.gazetkapromocyjna.com.pl` (fallback: `blix.pl/sklep/biedronka/`).
  If the site changes its HTML, update the CSS selectors in `BiedronkaService.java`.
- Ukrainian translations use a single batched call to Google Translate (unofficial endpoint, no key).
- The scheduler self-reschedules daily, so DST shifts are handled correctly.
