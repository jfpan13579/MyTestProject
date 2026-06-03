package com.example.news;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class JdbcNewsPosterRepository implements NewsPosterRepository {
    private final PosterConfig config;

    JdbcNewsPosterRepository(PosterConfig config) {
        this.config = config;
    }

    @Override
    public List<String> findTitles(LocalDate date) throws Exception {
        List<String> titles = new ArrayList<>(PosterConfig.MAX_ITEMS);
        try (Connection connection = newConnection();
             PreparedStatement ps = connection.prepareStatement(config.newsQuerySql())) {
            ps.setObject(1, date);
            ps.setInt(2, PosterConfig.MAX_ITEMS);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next() && titles.size() < PosterConfig.MAX_ITEMS) {
                    String title = rs.getString(1);
                    if (title != null && !title.isBlank()) {
                        titles.add(title.trim());
                    }
                }
            }
        }
        return titles;
    }

    @Override
    public void savePoster(GeneratedPoster poster) throws Exception {
        try (Connection connection = newConnection();
             PreparedStatement ps = connection.prepareStatement(config.savePosterSql())) {
            ps.setObject(1, poster.date());
            ps.setString(2, poster.posterUrl());
            ps.executeUpdate();
        }
    }

    private Connection newConnection() throws Exception {
        return DriverManager.getConnection(config.jdbcUrl(), config.jdbcUser(), config.jdbcPassword());
    }
}
