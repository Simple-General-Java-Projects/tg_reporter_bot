package com.biedronkabot.scheduler;

import com.biedronkabot.bot.BiedronkaBot;

import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class DailyScheduler {

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");
    private static final int    HOUR   = 8;

    private final BiedronkaBot bot;
    private final ScheduledExecutorService executor =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "daily-report");
                t.setDaemon(false);
                return t;
            });

    public DailyScheduler(BiedronkaBot bot) {
        this.bot = bot;
    }

    public void start() {
        scheduleNext();
        System.out.println("Scheduler started. Next report at 08:00 Warsaw time ("
                + humanDelay(nextRunDelay()) + " from now).");
    }

    private void scheduleNext() {
        long delay = nextRunDelay();
        executor.schedule(() -> {
            try {
                System.out.println("Sending daily report...");
                bot.sendDailyReport();
            } catch (Exception e) {
                System.err.println("Daily report error: " + e.getMessage());
            }
            scheduleNext(); // self-reschedule handles DST shifts correctly
        }, delay, TimeUnit.MILLISECONDS);
    }

    private long nextRunDelay() {
        ZonedDateTime now     = ZonedDateTime.now(WARSAW);
        ZonedDateTime nextRun = now.toLocalDate().atTime(HOUR, 0).atZone(WARSAW);
        if (!now.isBefore(nextRun)) nextRun = nextRun.plusDays(1);
        return Duration.between(now, nextRun).toMillis();
    }

    private String humanDelay(long ms) {
        long h = TimeUnit.MILLISECONDS.toHours(ms);
        long m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60;
        return h + "h " + m + "m";
    }

    public void stop() {
        executor.shutdownNow();
    }
}
