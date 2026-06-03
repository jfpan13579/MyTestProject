package com.example.news;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

final class NewsPosterGenerator {
    private static final Color TEXT_COLOR = new Color(0x30, 0x31, 0x33);
    private static final String ELLIPSIS = "…";

    private final PosterConfig config;
    private final Font regularFont;
    private final Font mediumFont;

    NewsPosterGenerator(PosterConfig config) {
        this.config = config;
        this.regularFont = loadFont(config.regularFontPath(), Font.PLAIN);
        this.mediumFont = loadFont(config.mediumFontPath(), Font.PLAIN);
    }

    GeneratedPoster generate(LocalDate date, List<String> rawTitles) throws IOException {
        if (rawTitles == null || rawTitles.isEmpty()) {
            throw new IllegalArgumentException("No news titles found for " + date);
        }
        if (!Files.isRegularFile(config.baseImagePath())) {
            throw new IOException("Poster base image not found: " + config.baseImagePath());
        }

        List<String> titles = rawTitles.stream()
                .filter(title -> title != null && !title.isBlank())
                .map(String::trim)
                .limit(PosterConfig.MAX_ITEMS)
                .toList();
        if (titles.isEmpty()) {
            throw new IllegalArgumentException("No valid news titles found for " + date);
        }

        Files.createDirectories(config.outputDirectory());
        String fileName = date + "_daily-news-poster.png";
        Path outputPath = config.outputDirectory().resolve(fileName);

        BufferedImage canvas = new BufferedImage(
                PosterConfig.POSTER_WIDTH,
                PosterConfig.POSTER_HEIGHT,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            applyRenderingHints(graphics);
            drawBackground(graphics);
            drawDate(graphics, date);
            drawTitles(graphics, titles);
        } finally {
            graphics.dispose();
        }

        ImageIO.write(canvas, "png", outputPath.toFile());
        return new GeneratedPoster(date, outputPath, buildPosterUrl(fileName, outputPath));
    }

    private void drawBackground(Graphics2D graphics) throws IOException {
        BufferedImage baseImage = ImageIO.read(config.baseImagePath().toFile());
        if (baseImage == null) {
            throw new IOException("Poster base image cannot be decoded: " + config.baseImagePath());
        }

        double scale = Math.max(
                PosterConfig.POSTER_WIDTH / (double) baseImage.getWidth(),
                PosterConfig.POSTER_HEIGHT / (double) baseImage.getHeight());
        int drawWidth = (int) Math.round(baseImage.getWidth() * scale);
        int drawHeight = (int) Math.round(baseImage.getHeight() * scale);
        int drawX = (PosterConfig.POSTER_WIDTH - drawWidth) / 2;
        int drawY = (PosterConfig.POSTER_HEIGHT - drawHeight) / 2;

        graphics.drawImage(baseImage, drawX, drawY, drawWidth, drawHeight, null);
    }

    private void drawDate(Graphics2D graphics, LocalDate date) {
        Font font = fontOf(mediumFont, 28f);
        graphics.setFont(font);
        graphics.setColor(TEXT_COLOR);

        String dateText = date.getMonthValue() + "月" + date.getDayOfMonth() + "日 " + weekday(date.getDayOfWeek());
        FontMetrics metrics = graphics.getFontMetrics(font);
        int textWidth = metrics.stringWidth(dateText);
        int x = PosterConfig.POSTER_WIDTH - PosterConfig.DATE_RIGHT - textWidth;
        int baseline = centeredBaseline(metrics, PosterConfig.DATE_TOP, PosterConfig.ROW_HEIGHT);
        graphics.drawString(dateText, x, baseline);
    }

    private void drawTitles(Graphics2D graphics, List<String> titles) {
        Font indexFont = fontOf(mediumFont, 32f);
        Font titleFont = fontOf(regularFont, 28f);
        FontMetrics indexMetrics = graphics.getFontMetrics(indexFont);
        FontMetrics titleMetrics = graphics.getFontMetrics(titleFont);
        int rowWidth = PosterConfig.POSTER_WIDTH - PosterConfig.CONTENT_PADDING_X * 2;

        for (int i = 0; i < titles.size(); i++) {
            int rowTop = PosterConfig.CONTENT_TOP + i * (PosterConfig.ROW_HEIGHT + PosterConfig.ROW_GAP);
            int x = PosterConfig.CONTENT_PADDING_X;
            String index = String.format("%02d", i + 1);

            graphics.setColor(TEXT_COLOR);
            graphics.setFont(indexFont);
            graphics.drawString(index, x, centeredBaseline(indexMetrics, rowTop, PosterConfig.ROW_HEIGHT));

            int titleX = x + indexMetrics.stringWidth(index) + 16;
            int titleMaxWidth = rowWidth - indexMetrics.stringWidth(index) - 16;
            String title = ellipsize(titles.get(i), titleMetrics, titleMaxWidth);

            graphics.setFont(titleFont);
            graphics.drawString(title, titleX, centeredBaseline(titleMetrics, rowTop, PosterConfig.ROW_HEIGHT));
        }
    }

    private static int centeredBaseline(FontMetrics metrics, int top, int lineHeight) {
        return top + (lineHeight - metrics.getHeight()) / 2 + metrics.getAscent();
    }

    private static String ellipsize(String value, FontMetrics metrics, int maxWidth) {
        if (metrics.stringWidth(value) <= maxWidth) {
            return value;
        }
        int ellipsisWidth = metrics.stringWidth(ELLIPSIS);
        if (ellipsisWidth > maxWidth) {
            return "";
        }

        int low = 0;
        int high = value.length();
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            String candidate = value.substring(0, mid);
            if (metrics.stringWidth(candidate) + ellipsisWidth <= maxWidth) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return value.substring(0, low) + ELLIPSIS;
    }

    private static String weekday(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "星期一";
            case TUESDAY -> "星期二";
            case WEDNESDAY -> "星期三";
            case THURSDAY -> "星期四";
            case FRIDAY -> "星期五";
            case SATURDAY -> "星期六";
            case SUNDAY -> "星期日";
        };
    }

    private static void applyRenderingHints(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    private static Font loadFont(Path fontPath, int style) {
        if (fontPath != null && Files.isRegularFile(fontPath)) {
            try (InputStream inputStream = Files.newInputStream(fontPath)) {
                return Font.createFont(Font.TRUETYPE_FONT, inputStream);
            } catch (FontFormatException | IOException e) {
                System.err.println("Failed to load font " + fontPath + ", using system fallback: " + e.getMessage());
            }
        }
        return new Font("SansSerif", style, 12);
    }

    private static Font fontOf(Font font, float size) {
        return font.deriveFont(size);
    }

    private String buildPosterUrl(String fileName, Path outputPath) {
        if (!config.publicUrlPrefix().isBlank()) {
            return config.publicUrlPrefix() + "/" + fileName;
        }
        return outputPath.toUri().toString();
    }
}
