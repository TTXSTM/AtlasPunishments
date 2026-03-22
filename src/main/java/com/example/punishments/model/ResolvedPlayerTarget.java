package com.example.punishments.model;

import java.util.Objects;
import java.util.UUID;

public final class ResolvedPlayerTarget {
    private final UUID uuid;
    private final String lastKnownName;
    private final String lastKnownIp;
    private final boolean online;

    public ResolvedPlayerTarget(UUID uuid, String lastKnownName, String lastKnownIp, boolean online) {
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.lastKnownName = Objects.requireNonNull(lastKnownName, "lastKnownName");
        this.lastKnownIp = lastKnownIp;
        this.online = online;
    }

    public UUID uuid() {
        return uuid;
    }

    public String lastKnownName() {
        return lastKnownName;
    }

    public String lastKnownIp() {
        return lastKnownIp;
    }

    public boolean online() {
        return online;
    }
}
