package com.example.punishments.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PlaceholderUtil {
    private PlaceholderUtil() {
    }

    public static String apply(String input, Map<String, String> placeholders) {
        String output = input;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            output = output.replace('%' + entry.getKey() + '%', entry.getValue());
        }
        return output;
    }

    public static List<String> apply(List<String> lines, Map<String, String> placeholders) {
        return lines.stream().map(line -> apply(line, placeholders)).toList();
    }

    public static Map<String, String> of(String... values) {
        if (values.length % 2 != 0) {
            throw new IllegalArgumentException("Placeholders must be supplied as key/value pairs.");
        }
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2) {
            map.put(values[i], values[i + 1]);
        }
        return map;
    }
}
