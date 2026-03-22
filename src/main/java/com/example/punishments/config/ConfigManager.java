package com.example.punishments.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Objects;

public final class ConfigManager {
    private final JavaPlugin plugin;
    private FileConfiguration messagesConfig;
    private FileConfiguration menuConfig;
    private MenuConfig parsedMenuConfig;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public void load() {
        plugin.saveDefaultConfig();
        saveResourceIfMissing("messages.yml");
        saveResourceIfMissing("menu.yml");
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        this.messagesConfig = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
        this.menuConfig = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "menu.yml"));
        this.parsedMenuConfig = MenuConfig.from(menuConfig);
    }

    private void saveResourceIfMissing(String name) {
        File target = new File(plugin.getDataFolder(), name);
        if (!target.exists()) {
            plugin.saveResource(name, false);
        }
    }

    public FileConfiguration mainConfig() {
        return plugin.getConfig();
    }

    public FileConfiguration messagesConfig() {
        return messagesConfig;
    }

    public FileConfiguration menuConfig() {
        return menuConfig;
    }

    public MenuConfig parsedMenuConfig() {
        return parsedMenuConfig;
    }
}
