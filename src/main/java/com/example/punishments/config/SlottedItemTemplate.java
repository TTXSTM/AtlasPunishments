package com.example.punishments.config;

import org.bukkit.Material;

import java.util.List;

public final class SlottedItemTemplate extends ItemTemplate {
    private final int slot;

    public SlottedItemTemplate(int slot, Material material, String name, List<String> lore) {
        super(material, name, lore, true);
        this.slot = slot;
    }

    public int slot() {
        return slot;
    }
}
