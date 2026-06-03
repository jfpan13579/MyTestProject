package com.example.news;

import java.time.LocalDate;
import java.util.List;

interface NewsPosterRepository {
    List<String> findTitles(LocalDate date) throws Exception;

    void savePoster(GeneratedPoster poster) throws Exception;
}
