package com.example.punishments.model;

import java.util.Optional;

public final class ResolveResult {
    public enum Status {
        FOUND,
        NOT_ONLINE,
        NEVER_JOINED
    }

    private final Status status;
    private final ResolvedPlayerTarget target;

    private ResolveResult(Status status, ResolvedPlayerTarget target) {
        this.status = status;
        this.target = target;
    }

    public static ResolveResult found(ResolvedPlayerTarget target) {
        return new ResolveResult(Status.FOUND, target);
    }

    public static ResolveResult notOnline() {
        return new ResolveResult(Status.NOT_ONLINE, null);
    }

    public static ResolveResult neverJoined() {
        return new ResolveResult(Status.NEVER_JOINED, null);
    }

    public Status status() {
        return status;
    }

    public Optional<ResolvedPlayerTarget> target() {
        return Optional.ofNullable(target);
    }
}
