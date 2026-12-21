package com.ronan.heyboxlite;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** One foreground detail session. Only persisted positive dates consume space. */
final class ReadingTimeTracker {
    private static final String PREFS = "heybox_reading_time";
    private static final String OWNER = "original_owner";
    private static final String SINCE = "recording_since";
    private static final String DAY = "day";
    private static final String TODAY_ARTICLE = "today_article_ms";
    private static final String TODAY_POST = "today_post_ms";
    private static final String TOTAL_ARTICLE = "total_article_ms";
    private static final String TOTAL_POST = "total_post_ms";
    private static final String TODAY_COUNT = "today_count";
    private static final String TOTAL_COUNT = "total_count";
    private static final String DAY_MS_PREFIX = "day_ms_";
    private static final String TOPIC_MS_PREFIX = "topic_ms_";
    private static final String LAST_LINK = "last_link";
    private static final String LAST_READ = "last_read";

    interface WallClock { long now(); }

    private final WallClock wall;
    private final Context app;
    private final SessionStore session;
    private SharedPreferences prefs;
    private String owner;
    private boolean interactive = true;
    private boolean active;
    private boolean article;
    private long startedAt;
    private long startedWall;
    private TimeZone startedZone;
    private String currentLink = "";
    private String currentTopic = "";
    private String lastCountedLink = "";

    ReadingTimeTracker(Context context) {
        this(context, null);
    }

    ReadingTimeTracker(Context context, SessionStore session) {
        this(context, session, System::currentTimeMillis);
    }

    ReadingTimeTracker(Context context, SessionStore session, WallClock wall) {
        this.wall = wall;
        this.app = context.getApplicationContext();
        this.session = session;
        selectAccount();
    }

    // Leave the original device ledger in place. Never copy its totals or last post
    // to another login. A session already in progress belongs to its original owner.
    private void selectAccount() {
        String id = session == null ? "" : session.userId();
        if (id.equals(owner)) return;
        pause();
        SharedPreferences legacy = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        synchronized (legacy) {
            if (!legacy.contains(OWNER)) legacy.edit().putString(OWNER, id).apply();
            prefs = id.equals(legacy.getString(OWNER, null)) ? legacy
                    : app.getSharedPreferences(PREFS + "_" + Uri.encode(id), Context.MODE_PRIVATE);
        }
        owner = id;
        lastCountedLink = "";
        if (!prefs.contains(SINCE)) {
            String today = ReadingCalendar.stamp(ReadingCalendar.local(wall.now(), TimeZone.getDefault()));
            String first = prefs.getString(DAY, today);
            prefs.edit().putString(SINCE, first.compareTo(today) > 0 ? today : first).apply();
        }
    }

    synchronized void setInteractive(boolean value) {
        interactive = value;
        if (!value) pause();
    }

    synchronized void start(boolean isArticle, String linkId) {
        if (!interactive) return;
        selectAccount();
        String id = linkId == null ? "" : linkId;
        if (active && article == isArticle && id.equals(currentLink)) return;
        pause();
        startedAt = SystemClock.elapsedRealtime();
        startedWall = wall.now();
        startedZone = TimeZone.getDefault();
        String today = ReadingCalendar.stamp(ReadingCalendar.local(startedWall, startedZone));
        SharedPreferences.Editor edit = prefs.edit();
        boolean changed = resetDay(edit, today);
        if (!id.isEmpty() && !id.equals(lastCountedLink)) {
            lastCountedLink = id;
            edit.putInt(TODAY_COUNT, (changed ? 0 : prefs.getInt(TODAY_COUNT, 0)) + 1)
                    .putInt(TOTAL_COUNT, prefs.getInt(TOTAL_COUNT, 0) + 1);
        }
        edit.apply();
        active = true;
        article = isArticle;
        currentLink = id;
        currentTopic = "";
    }

    synchronized void tagTopic(String name) {
        if (active && name != null && !name.isEmpty()) currentTopic = name;
    }

    private long elapsed() {
        return active ? Math.max(0L, SystemClock.elapsedRealtime() - startedAt) : 0L;
    }

    synchronized void pause() {
        long duration = elapsed();
        active = false;
        if (duration == 0L) return;
        String today = ReadingCalendar.stamp(ReadingCalendar.local(wall.now(), TimeZone.getDefault()));
        SharedPreferences.Editor edit = prefs.edit();
        boolean changed = resetDay(edit, today);
        String todayKey = article ? TODAY_ARTICLE : TODAY_POST;
        String totalKey = article ? TOTAL_ARTICLE : TOTAL_POST;
        for (Map.Entry<String, Long> part : ReadingCalendar.split(startedWall, duration, startedZone).entrySet()) {
            String key = DAY_MS_PREFIX + part.getKey();
            edit.putLong(key, plus(prefs.getLong(key, 0L), part.getValue()));
            if (part.getKey().equals(today)) {
                edit.putLong(todayKey, plus(changed ? 0L : prefs.getLong(todayKey, 0L), part.getValue()));
            }
        }
        edit.putLong(totalKey, plus(prefs.getLong(totalKey, 0L), duration));
        if (!currentLink.isEmpty()) {
            edit.putString(LAST_LINK, currentLink).putLong(LAST_READ, wall.now());
        }
        if (!currentTopic.isEmpty()) {
            String key = TOPIC_MS_PREFIX + currentTopic;
            edit.putLong(key, plus(prefs.getLong(key, 0L), duration));
        }
        edit.apply();
    }

    private boolean resetDay(SharedPreferences.Editor edit, String today) {
        if (today.equals(prefs.getString(DAY, ""))) return false;
        edit.putString(DAY, today).putLong(TODAY_ARTICLE, 0L).putLong(TODAY_POST, 0L).putInt(TODAY_COUNT, 0);
        lastCountedLink = "";
        return true;
    }

    // Presence and the native summary don't need the calendar or the topic ranking.
    synchronized long totalMs() {
        selectAccount();
        return plus(plus(prefs.getLong(TOTAL_ARTICLE, 0L), prefs.getLong(TOTAL_POST, 0L)), elapsed());
    }

    synchronized String todaySummary() {
        selectAccount();
        String date = ReadingCalendar.stamp(ReadingCalendar.local(wall.now(), TimeZone.getDefault()));
        long ms = prefs.getLong(DAY_MS_PREFIX + date, 0L);
        int count = date.equals(prefs.getString(DAY, "")) ? prefs.getInt(TODAY_COUNT, 0) : 0;
        return "今天 " + Format.readingDuration(ms) + " · " + count + " 篇";
    }

    /** Take one atomic snapshot. Sort and aggregate on the caller's worker, outside the lock. */
    Stats stats() {
        final Map<String, ?> data;
        final long now;
        final TimeZone zone;
        final long live;
        final boolean liveArticle;
        final String topic;
        final Map<String, Long> parts;
        final String account;
        synchronized (this) {
            selectAccount();
            now = wall.now();
            zone = TimeZone.getDefault();
            live = elapsed();
            liveArticle = article;
            topic = currentTopic;
            parts = live == 0 ? Collections.emptyMap() : ReadingCalendar.split(startedWall, live, startedZone);
            data = prefs.getAll();
            account = owner;
        }
        return new Stats(data, account, now, zone, parts, live, liveArticle, topic);
    }

    private static long plus(long a, long b) {
        return a + Math.min(Long.MAX_VALUE - a, b);
    }

    private static long number(Map<String, ?> data, String key) {
        Object raw = data.get(key);
        return raw instanceof Number ? Math.max(0L, ((Number) raw).longValue()) : 0L;
    }

    static final class TopicStat {
        final String name;
        final long ms;

        TopicStat(String name, long ms) {
            this.name = name;
            this.ms = ms;
        }
    }

    static final class Stats {
        final String account;
        final String lastLink;
        final long lastRead;
        final boolean originalLedger;
        final long now;
        final TimeZone zone;
        final String since;
        final Map<String, Long> days = new HashMap<>();
        final long totalArticleMs;
        final long totalPostMs;
        final int todayCount;
        final int totalCount;
        final long[] weekMs = new long[7];
        final List<TopicStat> topics = new ArrayList<>();

        Stats(Map<String, ?> data, String account, long now, TimeZone zone, Map<String, Long> liveDays,
              long live, boolean article, String currentTopic) {
            this.account = account;
            this.now = now;
            this.zone = zone;
            originalLedger = data.containsKey(OWNER);
            lastLink = data.containsKey(LAST_LINK) ? (String) data.get(LAST_LINK) : "";
            lastRead = number(data, LAST_READ);
            Calendar date = ReadingCalendar.local(now, zone);
            String today = ReadingCalendar.stamp(date);
            String first = (String) data.get(SINCE);
            if (first == null || first.length() != 8 || first.compareTo(today) > 0) first = today;
            totalArticleMs = plus(number(data, TOTAL_ARTICLE), article ? live : 0L);
            totalPostMs = plus(number(data, TOTAL_POST), article ? 0L : live);
            totalCount = (int) number(data, TOTAL_COUNT);
            todayCount = today.equals(data.get(DAY)) ? (int) number(data, TODAY_COUNT) : 0;
            for (String key : data.keySet()) {
                if (key.startsWith(DAY_MS_PREFIX)) {
                    String stamp = key.substring(DAY_MS_PREFIX.length());
                    if (stamp.length() != 8 || stamp.compareTo(today) > 0) continue;
                    days.put(stamp, number(data, key));
                    if (stamp.compareTo(first) < 0) first = stamp;
                } else if (key.startsWith(TOPIC_MS_PREFIX)) {
                    String name = key.substring(TOPIC_MS_PREFIX.length());
                    long ms = plus(number(data, key), name.equals(currentTopic) ? live : 0L);
                    if (!name.isEmpty() && ms > 0L) topics.add(new TopicStat(name, ms));
                }
            }
            if (live > 0 && !currentTopic.isEmpty() && !data.containsKey(TOPIC_MS_PREFIX + currentTopic)) {
                topics.add(new TopicStat(currentTopic, live));
            }
            Collections.sort(topics, (a, b) -> a.ms == b.ms ? a.name.compareTo(b.name) : Long.compare(b.ms, a.ms));
            for (Map.Entry<String, Long> entry : liveDays.entrySet()) {
                days.put(entry.getKey(), plus(number(days, entry.getKey()), entry.getValue()));
            }
            since = first;
            for (int i = 6; i >= 0; i--) {
                weekMs[i] = number(days, ReadingCalendar.stamp(date));
                date.add(Calendar.DAY_OF_MONTH, -1);
            }
        }

        long todayMs() { return weekMs[6]; }
        long totalMs() { return plus(totalArticleMs, totalPostMs); }
        long weekTotalMs() {
            long sum = 0L;
            for (long value : weekMs) sum = plus(sum, value);
            return sum;
        }
    }
}
