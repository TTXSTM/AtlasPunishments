package com.example.punishments.util;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class TimeUtil {
    private TimeUtil() {
    }

    public static String formatInstant(Instant instant, DateTimeFormatter formatter, ZoneId zoneId) {
        if (instant == null) {
            return "Never";
        }
        return formatter.withZone(zoneId).format(instant);
    }

    public static String formatDuration(Duration duration) {
        long seconds = duration.getSeconds();
        long weeks = seconds / 604_800;
        seconds %= 604_800;
        long days = seconds / 86_400;
        seconds %= 86_400;
        long hours = seconds / 3_600;
        seconds %= 3_600;
        long minutes = seconds / 60;
        seconds %= 60;

        StringBuilder builder = new StringBuilder();
        append(builder, weeks, "w");
        append(builder, days, "d");
        append(builder, hours, "h");
        append(builder, minutes, "m");
        append(builder, seconds, "s");
        return builder.isEmpty() ? "0s" : builder.toString();
    }

    private static void append(StringBuilder builder, long value, String suffix) {
        if (value <= 0) {
            return;
        }
        if (!builder.isEmpty()) {
            builder.append(' ');
        }
        builder.append(value).append(suffix);
    }
}
