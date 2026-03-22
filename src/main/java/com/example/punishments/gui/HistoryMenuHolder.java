package com.example.punishments.gui;

import com.example.punishments.model.PunishmentRecord;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class HistoryMenuHolder implements InventoryHolder {
    private final UUID targetUuid;
    private final String targetName;
    private final List<PunishmentRecord> punishments;
    private final int page;
    private Inventory inventory;

    public HistoryMenuHolder(UUID targetUuid, String targetName, List<PunishmentRecord> punishments, int page) {
        this.targetUuid = Objects.requireNonNull(targetUuid, "targetUuid");
        this.targetName = Objects.requireNonNull(targetName, "targetName");
        this.punishments = List.copyOf(Objects.requireNonNull(punishments, "punishments"));
        this.page = page;
    }

    public UUID targetUuid() {
        return targetUuid;
    }

    public String targetName() {
        return targetName;
    }

    public List<PunishmentRecord> punishments() {
        return punishments;
    }

    public int page() {
        return page;
    }

    public void inventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
