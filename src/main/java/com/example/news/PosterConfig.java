package com.example.news;

import java.nio.file.Path;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;

final class PosterConfig {
    static final int POSTER_WIDTH = 750;
    static final int POSTER_HEIGHT = 1624;
    static final int DATE_TOP = 104;
    static final int DATE_RIGHT = 40;
    static final int CONTENT_TOP = 206;
    static final int CONTENT_PADDING_X = 40;
    static final int ROW_HEIGHT = 44;
    static final int ROW_GAP = 24;
    static final int MAX_ITEMS = 15;

    private final String jdbcUrl;
    private final String jdbcUser;
    private final String jdbcPassword;
    private final String newsQuerySql;
    private final String savePosterSql;
    private final Path baseImagePath;
    private final Path outputDirectory;
    private final String publicUrlPrefix;
    private final Path regularFontPath;
    private final Path mediumFontPath;
    private final ZoneId zoneId;
    private final LocalTime runAt;

    private PosterConfig(
            String jdbcUrl,
            String jdbcUser,
            String jdbcPassword,
            String newsQuerySql,
            String savePosterSql,
            Path baseImagePath,
            Path outputDirectory,
            String publicUrlPrefix,
            Path regularFontPath,
            Path mediumFontPath,
            ZoneId zoneId,
            LocalTime runAt) {
        this.jdbcUrl = jdbcUrl;
        this.jdbcUser = jdbcUser;
        this.jdbcPassword = jdbcPassword;
        this.newsQuerySql = newsQuerySql;
        this.savePosterSql = savePosterSql;
        this.baseImagePath = baseImagePath;
        this.outputDirectory = outputDirectory;
        this.publicUrlPrefix = publicUrlPrefix;
        this.regularFontPath = regularFontPath;
        this.mediumFontPath = mediumFontPath;
        this.zoneId = zoneId;
        this.runAt = runAt;
    }

    static PosterConfig fromEnv() {
        return new PosterConfig(
                env("DB_URL", "jdbc:mysql://127.0.0.1:3306/test?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=UTF-8"),
                env("DB_USER", "root"),
                env("DB_PASSWORD", "root"),
                env("POSTER_NEWS_QUERY_SQL",
                        "SELECT title FROM news_hot WHERE DATE(publish_time) = ? ORDER BY sort_no ASC, id ASC LIMIT ?"),
                env("POSTER_SAVE_SQL",
                        "INSERT INTO news_hot_poster(poster_date, poster_url, created_at, updated_at) VALUES(?, ?, NOW(), NOW()) "
                                + "ON DUPLICATE KEY UPDATE poster_url = VALUES(poster_url), updated_at = NOW()"),
                pathEnv("POSTER_BASE_IMAGE", "src/main/resources/poster/kx-bgi-001.png"),
                pathEnv("POSTER_OUTPUT_DIR", "build/generated-posters"),
                normalizeUrlPrefix(env("POSTER_PUBLIC_URL_PREFIX", "")),
                optionalPathEnv("POSTER_FONT_REGULAR"),
                optionalPathEnv("POSTER_FONT_MEDIUM"),
                ZoneId.of(env("POSTER_TIME_ZONE", "Asia/Shanghai")),
                LocalTime.parse(env("POSTER_RUN_AT", "08:00")));
    }

    String jdbcUrl() {
        return jdbcUrl;
    }

    String jdbcUser() {
        return jdbcUser;
    }

    String jdbcPassword() {
        return jdbcPassword;
    }

    String newsQuerySql() {
        return newsQuerySql;
    }

    String savePosterSql() {
        return savePosterSql;
    }

    Path baseImagePath() {
        return baseImagePath;
    }

    Path outputDirectory() {
        return outputDirectory;
    }

    String publicUrlPrefix() {
        return publicUrlPrefix;
    }

    Path regularFontPath() {
        return regularFontPath;
    }

    Path mediumFontPath() {
        return mediumFontPath;
    }

    ZoneId zoneId() {
        return zoneId;
    }

    LocalTime runAt() {
        return runAt;
    }

    private static String env(String key, String defaultValue) {
        return Objects.toString(System.getenv(key), defaultValue);
    }

    private static Path pathEnv(String key, String defaultValue) {
        return Path.of(env(key, defaultValue)).toAbsolutePath().normalize();
    }

    private static Path optionalPathEnv(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return Path.of(value).toAbsolutePath().normalize();
    }

    private static String normalizeUrlPrefix(String rawPrefix) {
        if (rawPrefix == null || rawPrefix.isBlank()) {
            return "";
        }
        return rawPrefix.endsWith("/") ? rawPrefix.substring(0, rawPrefix.length() - 1) : rawPrefix;
    }
}
