package com.example.punishments.util;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DurationParser {
    private static final Pattern TOKEN_PATTERN = Pattern.compile("(\\d+)([smhdw])", Pattern.CASE_INSENSITIVE);

    private DurationParser() {
    }

    public static Duration parse(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Duration is empty.");
        }

        String normalized = input.toLowerCase(Locale.ROOT);
        Matcher matcher = TOKEN_PATTERN.matcher(normalized);

        long totalSeconds = 0L;
        int consumed = 0;
        while (matcher.find()) {
            if (matcher.start() != consumed) {
                throw new IllegalArgumentException("Invalid duration.");
            }
            long amount = Long.parseLong(matcher.group(1));
            char unit = matcher.group(2).charAt(0);
            long multiplier = switch (unit) {
                case 's' -> 1L;
                case 'm' -> 60L;
                case 'h' -> 3_600L;
                case 'd' -> 86_400L;
                case 'w' -> 604_800L;
                default -> throw new IllegalArgumentException("Unsupported duration unit.");
            };

            totalSeconds = Math.addExact(totalSeconds, Math.multiplyExact(amount, multiplier));
            consumed = matcher.end();
        }

        if (consumed != normalized.length() || totalSeconds <= 0L) {
            throw new IllegalArgumentException("Invalid duration.");
        }

        return Duration.ofSeconds(totalSeconds);
    }
}
