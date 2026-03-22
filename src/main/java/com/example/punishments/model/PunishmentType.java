package com.example.punishments.model;

public enum PunishmentType {
    BAN,
    TEMPBAN,
    MUTE,
    TEMPMUTE,
    IPBAN,
    KICK;

    public boolean blocksJoin() {
        return this == BAN || this == TEMPBAN || this == IPBAN;
    }

    public boolean blocksChat() {
        return this == MUTE || this == TEMPMUTE;
    }

    public boolean isTemporary() {
        return this == TEMPBAN || this == TEMPMUTE;
    }
}
