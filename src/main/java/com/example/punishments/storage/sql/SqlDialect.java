package com.example.punishments.storage.sql;

public enum SqlDialect {
    MYSQL,
    SQLITE;

    public boolean sqlite() {
        return this == SQLITE;
    }
}
