package com.example.punishments.model;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class PlayerProfile {
    private final UUID uuid;
    private final String lastKnownName;
    private final String nameLower;
    private final String lastKnownIp;
    private final Instant updatedAt;

    public PlayerProfile(UUID uuid, String lastKnownName, String lastKnownIp, Instant updatedAt) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
        this.nameLower = lastKnownName.toLowerCase(Locale.ROOT);
        this.lastKnownIp = lastKnownIp;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public UUID uuid() {
        return uuid;
    }

    public String lastKnownName() {
        return lastKnownName;
    }

    public String nameLower() {
        return nameLower;
    }

    public String lastKnownIp() {
        return lastKnownIp;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
