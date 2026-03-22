package com.example.punishments.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class PunishmentRecord {
    private final String id;
    private final UUID targetUuid;
    private final String targetName;
    private final String targetIp;
    private final UUID actorUuid;
    private final String actorName;
    private final PunishmentType type;
    private final String reason;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final boolean active;
    private final boolean removed;
    private final String removedBy;
    private final Instant removedAt;
    private final String removeReason;

    public PunishmentRecord(
            String id,
            UUID targetUuid,
            String targetName,
            String targetIp,
            UUID actorUuid,
            String actorName,
            PunishmentType type,
            String reason,
            Instant createdAt,
            Instant expiresAt,
            boolean active,
            boolean removed,
            String removedBy,
            Instant removedAt,
            String removeReason
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.targetUuid = Objects.requireNonNull(targetUuid, "targetUuid");
        this.targetName = Objects.requireNonNull(targetName, "targetName");
        this.targetIp = targetIp;
        this.actorUuid = actorUuid;
        this.actorName = Objects.requireNonNull(actorName, "actorName");
        this.type = Objects.requireNonNull(type, "type");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = expiresAt;
        this.active = active;
        this.removed = removed;
        this.removedBy = removedBy;
        this.removedAt = removedAt;
        this.removeReason = removeReason;
    }

    public String id() {
        return id;
    }

    public UUID targetUuid() {
        return targetUuid;
    }

    public String targetName() {
        return targetName;
    }

    public String targetIp() {
        return targetIp;
    }

    public UUID actorUuid() {
        return actorUuid;
    }

    public String actorName() {
        return actorName;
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

    public boolean active() {
        return active;
    }

    public boolean removed() {
        return removed;
    }

    public String removedBy() {
        return removedBy;
    }

    public Instant removedAt() {
        return removedAt;
    }

    public String removeReason() {
        return removeReason;
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }

    public PunishmentStatus getStatus(Instant now) {
        if (type == PunishmentType.KICK) {
            return PunishmentStatus.COMPLETED;
        }
        if (removed) {
            return PunishmentStatus.REMOVED;
        }
        if (isExpired(now) || !active) {
            return PunishmentStatus.EXPIRED;
        }
        return PunishmentStatus.ACTIVE;
    }
}
