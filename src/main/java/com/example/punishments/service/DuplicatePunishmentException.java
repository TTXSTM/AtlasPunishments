package com.example.punishments.service;

public final class DuplicatePunishmentException extends RuntimeException {
    public DuplicatePunishmentException(String message) {
        super(message);
    }
}
