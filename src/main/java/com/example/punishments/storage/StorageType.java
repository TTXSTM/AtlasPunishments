package com.example.punishments.storage;

import java.util.Locale;

public enum StorageType {
    MONGODB,
    MYSQL,
    SQLITE;

    public static StorageType fromConfig(String value) {
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "mongodb" -> MONGODB;
            case "mysql" -> MYSQL;
            case "sqlite" -> SQLITE;
            default -> throw new IllegalArgumentException("Unsupported storage type: " + value);
        };
    }
}
