package com.example.news;

import java.time.LocalDate;
import java.util.List;

final class NewsPosterTask {
    private final NewsPosterRepository repository;
    private final NewsPosterGenerator generator;

    NewsPosterTask(NewsPosterRepository repository, NewsPosterGenerator generator) {
        this.repository = repository;
        this.generator = generator;
    }

    GeneratedPoster run(LocalDate date) throws Exception {
        List<String> titles = repository.findTitles(date);
        GeneratedPoster poster = generator.generate(date, titles);
        repository.savePoster(poster);
        return poster;
    }
}
