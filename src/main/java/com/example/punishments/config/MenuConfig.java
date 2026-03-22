package com.example.punishments.config;

import com.example.punishments.util.ConfigUtil;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.Objects;

public final class MenuConfig {
    private final String title;
    private final int size;
    private final ItemTemplate filler;
    private final ItemTemplate historyItem;
    private final SlottedItemTemplate previousPage;
    private final SlottedItemTemplate nextPage;
    private final SlottedItemTemplate closeButton;

    public MenuConfig(
            String title,
            int size,
            ItemTemplate filler,
            ItemTemplate historyItem,
            SlottedItemTemplate previousPage,
            SlottedItemTemplate nextPage,
            SlottedItemTemplate closeButton
    ) {
        this.title = Objects.requireNonNull(title, "title");
        this.size = size;
        this.filler = Objects.requireNonNull(filler, "filler");
        this.historyItem = Objects.requireNonNull(historyItem, "historyItem");
        this.previousPage = Objects.requireNonNull(previousPage, "previousPage");
        this.nextPage = Objects.requireNonNull(nextPage, "nextPage");
        this.closeButton = Objects.requireNonNull(closeButton, "closeButton");
    }

    public static MenuConfig from(FileConfiguration config) {
        String title = config.getString("title", "&8Punishment History");
        int rawSize = config.getInt("size", 54);
        int size = Math.max(9, Math.min(54, rawSize));
        if (size % 9 != 0) {
            size = Math.min(54, size + (9 - (size % 9)));
        }

        return new MenuConfig(
                title,
                size,
                readItem(config.getConfigurationSection("filler"), Material.GRAY_STAINED_GLASS_PANE, true),
                readItem(config.getConfigurationSection("history-item"), Material.PAPER, true),
                readSlottedItem(config.getConfigurationSection("previous-page"), Material.ARROW, 45),
                readSlottedItem(config.getConfigurationSection("next-page"), Material.ARROW, 53),
                readSlottedItem(config.getConfigurationSection("close-button"), Material.BARRIER, 49)
        );
    }

    private static ItemTemplate readItem(ConfigurationSection section, Material fallback, boolean defaultEnabled) {
        if (section == null) {
            return new ItemTemplate(fallback, " ", List.of(), defaultEnabled);
        }
        Material material = ConfigUtil.readMaterial(section.getString("material"), fallback);
        String name = readDisplayName(section);
        List<String> lore = ConfigUtil.getStringListOrSingle(section, "lore");
        boolean enabled = section.getBoolean("enabled", defaultEnabled);
        return new ItemTemplate(material, name, lore, enabled);
    }

    private static SlottedItemTemplate readSlottedItem(ConfigurationSection section, Material fallback, int defaultSlot) {
        if (section == null) {
            return new SlottedItemTemplate(defaultSlot, fallback, " ", List.of());
        }
        Material material = ConfigUtil.readMaterial(section.getString("material"), fallback);
        String name = readDisplayName(section);
        List<String> lore = ConfigUtil.getStringListOrSingle(section, "lore");
        return new SlottedItemTemplate(section.getInt("slot", defaultSlot), material, name, lore);
    }

    private static String readDisplayName(ConfigurationSection section) {
        String displayName = section.getString("display-name");
        if (displayName != null) {
            return displayName;
        }
        return section.getString("name", " ");
    }

    public String title() {
        return title;
    }

    public int size() {
        return size;
    }

    public ItemTemplate filler() {
        return filler;
    }

    public ItemTemplate historyItem() {
        return historyItem;
    }

    public SlottedItemTemplate previousPage() {
        return previousPage;
    }

    public SlottedItemTemplate nextPage() {
        return nextPage;
    }

    public SlottedItemTemplate closeButton() {
        return closeButton;
    }
}
