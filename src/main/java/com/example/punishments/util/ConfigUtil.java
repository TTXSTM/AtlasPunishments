package com.example.punishments.util;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

public final class ConfigUtil {
    private ConfigUtil() {
    }

    public static List<String> getStringListOrSingle(ConfigurationSection section, String path) {
        if (section.isList(path)) {
            return section.getStringList(path);
        }
        String single = section.getString(path);
        return single == null ? List.of() : List.of(single);
    }

    public static Material readMaterial(String value, Material fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(value);
        return material == null ? fallback : material;
    }
}
