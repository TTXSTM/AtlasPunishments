package com.example.punishments.model;

import java.time.Instant;
import java.util.Objects;

public final class PunishmentCreationRequest {
    private final ResolvedPlayerTarget target;
    private final CommandActor actor;
    private final PunishmentType type;
    private final String reason;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final boolean silentRequested;

    public PunishmentCreationRequest(
            ResolvedPlayerTarget target,
            CommandActor actor,
            PunishmentType type,
            String reason,
            Instant createdAt,
            Instant expiresAt,
            boolean silentRequested
    ) {
        this.target = Objects.requireNonNull(target, "target");
        this.actor = Objects.requireNonNull(actor, "actor");
        this.type = Objects.requireNonNull(type, "type");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = expiresAt;
        this.silentRequested = silentRequested;
    }

    public ResolvedPlayerTarget target() {
        return target;
    }

    public CommandActor actor() {
        return actor;
    }

    public PunishmentType type() {
        return type;
    }

    public String reason() {
        return reason;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean silentRequested() {
        return silentRequested;
    }
}
