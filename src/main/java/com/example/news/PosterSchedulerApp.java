package com.example.news;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class PosterSchedulerApp {
    private PosterSchedulerApp() {
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");

        PosterConfig config = PosterConfig.fromEnv();
        NewsPosterTask task = new NewsPosterTask(
                new JdbcNewsPosterRepository(config),
                new NewsPosterGenerator(config));

        if (isOnceMode(args)) {
            LocalDate date = parseOnceDate(args, config);
            GeneratedPoster poster = task.run(date);
            System.out.println("Poster generated: " + poster.posterUrl());
            return;
        }

        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "daily-news-poster-scheduler");
            thread.setDaemon(false);
            return thread;
        });
        scheduleNextRun(executor, task, config);
        new CountDownLatch(1).await();
    }

    private static void scheduleNextRun(
            ScheduledExecutorService executor,
            NewsPosterTask task,
            PosterConfig config) {
        ZonedDateTime now = ZonedDateTime.now(config.zoneId());
        ZonedDateTime nextRunAt = now.with(config.runAt());
        if (!nextRunAt.isAfter(now)) {
            nextRunAt = nextRunAt.plusDays(1);
        }

        long delayMillis = Duration.between(now, nextRunAt).toMillis();
        System.out.println("Next poster generation scheduled at " + nextRunAt);

        executor.schedule(() -> {
            LocalDate date = LocalDate.now(config.zoneId());
            try {
                GeneratedPoster poster = task.run(date);
                System.out.println("Poster generated for " + date + ": " + poster.posterUrl());
            } catch (Exception e) {
                System.err.println("Poster generation failed for " + date + ": " + e.getMessage());
                e.printStackTrace(System.err);
            } finally {
                scheduleNextRun(executor, task, config);
            }
        }, delayMillis, TimeUnit.MILLISECONDS);
    }

    private static boolean isOnceMode(String[] args) {
        return Arrays.asList(args).contains("--once") || Boolean.parseBoolean(System.getenv("POSTER_RUN_ONCE"));
    }

    private static LocalDate parseOnceDate(String[] args, PosterConfig config) {
        for (int i = 0; i < args.length - 1; i++) {
            if ("--date".equals(args[i])) {
                return LocalDate.parse(args[i + 1]);
            }
        }

        String envDate = System.getenv("POSTER_DATE");
        if (envDate != null && !envDate.isBlank()) {
            return LocalDate.parse(envDate);
        }
        return LocalDate.now(config.zoneId());
    }
}
