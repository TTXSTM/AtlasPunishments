package com.example.punishments.model;

import java.util.Objects;
import java.util.UUID;

public final class CommandActor {
    private final UUID uuid;
    private final String name;

    public CommandActor(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = Objects.requireNonNull(name, "name");
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }
}
