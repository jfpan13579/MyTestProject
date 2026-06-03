package com.example.news;

import java.nio.file.Path;
import java.time.LocalDate;

record GeneratedPoster(LocalDate date, Path filePath, String posterUrl) {
}
