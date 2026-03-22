package com.example.punishments.util;

import com.example.punishments.config.ItemTemplate;
import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Map;

public final class InventoryItemUtil {
    private InventoryItemUtil() {
    }

    public static ItemStack createItem(ItemTemplate template, Map<String, String> placeholders) {
        ItemStack itemStack = new ItemStack(template.material());
        ItemMeta meta = itemStack.getItemMeta();
        if (meta == null) {
            return itemStack;
        }

        meta.setDisplayName(colorize(PlaceholderUtil.apply(template.name(), placeholders)));
        List<String> lore = PlaceholderUtil.apply(template.lore(), placeholders);
        if (!lore.isEmpty()) {
            meta.setLore(lore.stream().map(InventoryItemUtil::colorize).toList());
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        itemStack.setItemMeta(meta);
        return itemStack;
    }

    private static String colorize(String input) {
        return ChatColor.translateAlternateColorCodes('&', input);
    }
}
