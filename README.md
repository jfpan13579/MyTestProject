# Daily News Poster Backend

This module generates the daily news poster on the backend and schedules it to
run every morning at 08:00 Asia/Shanghai by default.

The Java2D renderer mirrors the frontend poster settings from the uploaded
Vue component:

- poster size: `750 x 1624`
- base image: cover-filled background
- date: top `104px`, right `40px`, `28px` medium font, right aligned
- list: top `206px`, horizontal padding `40px`
- rows: height `44px`, gap `24px`
- index: `32px` medium font, two digits (`01`, `02`, ...)
- title: `28px` regular font, one line with ellipsis
- max poster items: `15`

## Required base image

Copy the same base image used by the frontend (`kx-bgi-001.png`) into:

```text
src/main/resources/poster/kx-bgi-001.png
```

Or configure an absolute path:

```bash
export POSTER_BASE_IMAGE=/path/to/kx-bgi-001.png
```

## Database contract

By default the task reads news titles with:

```sql
SELECT title
FROM news_hot
WHERE DATE(publish_time) = ?
ORDER BY sort_no ASC, id ASC
LIMIT ?
```

It saves the generated poster URL with:

```sql
INSERT INTO news_hot_poster(poster_date, poster_url, created_at, updated_at)
VALUES(?, ?, NOW(), NOW())
ON DUPLICATE KEY UPDATE poster_url = VALUES(poster_url), updated_at = NOW()
```

Override these queries when integrating with the real backend schema:

```bash
export POSTER_NEWS_QUERY_SQL='SELECT title FROM your_table WHERE poster_date = ? ORDER BY sort_no LIMIT ?'
export POSTER_SAVE_SQL='INSERT INTO your_poster_table(poster_date, poster_url, updated_at) VALUES(?, ?, NOW()) ON DUPLICATE KEY UPDATE poster_url = VALUES(poster_url), updated_at = NOW()'
```

`POSTER_SAVE_SQL` must accept two parameters in this order:

1. poster date
2. poster URL

## Runtime configuration

```bash
export DB_URL='jdbc:mysql://127.0.0.1:3306/test?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=UTF-8'
export DB_USER='root'
export DB_PASSWORD='root'

# Optional: URL prefix used to expose files written under POSTER_OUTPUT_DIR.
# If empty, the local file URI is saved.
export POSTER_PUBLIC_URL_PREFIX='https://static.example.com/news-poster'
export POSTER_OUTPUT_DIR='/data/static/news-poster'

# Optional: use the same PingFang font files as the frontend.
export POSTER_FONT_REGULAR='/path/to/PingFangSC-Regular.ttf'
export POSTER_FONT_MEDIUM='/path/to/PingFangSC-Medium.ttf'

# Optional schedule overrides.
export POSTER_TIME_ZONE='Asia/Shanghai'
export POSTER_RUN_AT='08:00'
```

## Run once

```bash
mvn -q exec:java -Dexec.args="--once --date 2026-06-03"
```

If `--date` is omitted, the task uses today's date in `POSTER_TIME_ZONE`.

## Run scheduled task

```bash
mvn -q exec:java
```

The process stays alive and generates a poster every day at the configured
`POSTER_RUN_AT` time.
