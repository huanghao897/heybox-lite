package com.ronan.heyboxlite;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Local civil dates, also on API 21. A day can be shorter or longer than 24 hours. */
final class ReadingCalendar {
    private ReadingCalendar() {}

    static Calendar local(long instant, TimeZone zone) {
        Calendar value = new GregorianCalendar(zone, Locale.US);
        value.setTimeInMillis(instant);
        return value;
    }

    static String stamp(Calendar day) {
        int y = day.get(Calendar.YEAR);
        int m = day.get(Calendar.MONTH) + 1;
        return Integer.toString((y * 100 + m) * 100 + day.get(Calendar.DAY_OF_MONTH));
    }

    static long nextDay(Calendar day) {
        Calendar midnight = (Calendar) day.clone();
        midnight.add(Calendar.DAY_OF_MONTH, 1);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 0);
        midnight.set(Calendar.MILLISECOND, 0);
        return midnight.getTimeInMillis();
    }

    // Duration always comes from elapsedRealtime, even if the user corrects the clock.
    static Map<String, Long> split(long start, long duration, TimeZone zone) {
        Map<String, Long> result = new LinkedHashMap<>();
        Calendar day = local(start, zone);
        while (duration > 0) {
            long part = Math.min(duration, nextDay(day) - start);
            if (part <= 0) part = duration;
            result.put(stamp(day), part);
            duration -= part;
            start += part;
            day.setTimeInMillis(start);
        }
        return result;
    }
}
