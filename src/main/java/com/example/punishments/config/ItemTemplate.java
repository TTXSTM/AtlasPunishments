package com.example.punishments.config;

import org.bukkit.Material;

import java.util.List;
import java.util.Objects;

public class ItemTemplate {
    private final Material material;
    private final String name;
    private final List<String> lore;
    private final boolean enabled;

    public ItemTemplate(Material material, String name, List<String> lore, boolean enabled) {
        this.material = Objects.requireNonNull(material, "material");
        this.name = Objects.requireNonNull(name, "name");
        this.lore = List.copyOf(Objects.requireNonNull(lore, "lore"));
        this.enabled = enabled;
    }

    public Material material() {
        return material;
    }

    public String name() {
        return name;
    }

    public List<String> lore() {
        return lore;
    }

    public boolean enabled() {
        return enabled;
    }
}
