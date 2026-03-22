package com.example.punishments.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class CommandFlagParser {
    private CommandFlagParser() {
    }

    public static ParsedCommandInput parse(String[] args) {
        List<String> remaining = new ArrayList<>();
        boolean silentRequested = false;
        boolean stillReadingFlags = true;

        for (String arg : args) {
            if (stillReadingFlags && isSilentFlag(arg)) {
                silentRequested = true;
                continue;
            }

            stillReadingFlags = false;
            remaining.add(arg);
        }

        return new ParsedCommandInput(silentRequested, remaining);
    }

    public record ParsedCommandInput(boolean silentRequested, List<String> args) {
        public String joinedFrom(int startIndex) {
            if (startIndex >= args.size()) {
                return "";
            }
            return String.join(" ", args.subList(startIndex, args.size()));
        }

        public String[] toArray() {
            return args.toArray(String[]::new);
        }
    }

    private static boolean isSilentFlag(String arg) {
        return "-s".equalsIgnoreCase(arg) || "--silent".equalsIgnoreCase(arg);
    }
}
