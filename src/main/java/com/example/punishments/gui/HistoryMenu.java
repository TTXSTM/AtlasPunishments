package com.example.punishments.gui;

import com.example.punishments.config.ItemTemplate;
import com.example.punishments.config.MenuConfig;
import com.example.punishments.config.SlottedItemTemplate;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.service.MessageService;
import com.example.punishments.util.InventoryItemUtil;
import com.example.punishments.util.PlaceholderUtil;
import org.bukkit.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class HistoryMenu {
    private final MenuConfig menuConfig;
    private final MessageService messageService;

    public HistoryMenu(MenuConfig menuConfig, MessageService messageService) {
        this.menuConfig = Objects.requireNonNull(menuConfig, "menuConfig");
        this.messageService = Objects.requireNonNull(messageService, "messageService");
    }

    public void open(Player viewer, UUID targetUuid, String targetName, List<PunishmentRecord> punishments, int page) {
        List<Integer> contentSlots = getContentSlots();
        int maxPage = Math.max(0, (int) Math.ceil((double) punishments.size() / Math.max(1, contentSlots.size())) - 1);
        int effectivePage = Math.min(Math.max(0, page), maxPage);
        HistoryMenuHolder holder = new HistoryMenuHolder(targetUuid, targetName, punishments, effectivePage);
        Inventory inventory = Bukkit.createInventory(
                holder,
                menuConfig.size(),
                ChatColor.translateAlternateColorCodes('&', PlaceholderUtil.apply(menuConfig.title(), Map.of("player", targetName)))
        );
        holder.inventory(inventory);

        if (menuConfig.filler().enabled()) {
            fill(inventory, menuConfig.filler());
        }

        int startIndex = effectivePage * contentSlots.size();

        for (int slotIndex = 0; slotIndex < contentSlots.size(); slotIndex++) {
            int punishmentIndex = startIndex + slotIndex;
            if (punishmentIndex >= punishments.size()) {
                break;
            }

            PunishmentRecord punishment = punishments.get(punishmentIndex);
            Map<String, String> placeholders = new LinkedHashMap<>(messageService.punishmentPlaceholders(punishment));
            placeholders.put("page", Integer.toString(effectivePage + 1));
            placeholders.put("max_page", Integer.toString(maxPage + 1));
            inventory.setItem(contentSlots.get(slotIndex), InventoryItemUtil.createItem(menuConfig.historyItem(), placeholders));
        }

        addNavigationButton(inventory, menuConfig.closeButton(), Map.of("page", Integer.toString(effectivePage + 1)));
        if (effectivePage > 0) {
            addNavigationButton(inventory, menuConfig.previousPage(), Map.of("page", Integer.toString(effectivePage)));
        }
        if (effectivePage < maxPage) {
            addNavigationButton(inventory, menuConfig.nextPage(), Map.of("page", Integer.toString(effectivePage + 2)));
        }

        viewer.openInventory(inventory);
    }

    public boolean isPreviousSlot(int slot) {
        return slot == menuConfig.previousPage().slot();
    }

    public boolean isNextSlot(int slot) {
        return slot == menuConfig.nextPage().slot();
    }

    public boolean isCloseSlot(int slot) {
        return slot == menuConfig.closeButton().slot();
    }

    private void fill(Inventory inventory, ItemTemplate template) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, InventoryItemUtil.createItem(template, Map.of()));
        }
    }

    private void addNavigationButton(Inventory inventory, SlottedItemTemplate template, Map<String, String> placeholders) {
        if (template.slot() < 0 || template.slot() >= inventory.getSize()) {
            return;
        }
        inventory.setItem(template.slot(), InventoryItemUtil.createItem(template, placeholders));
    }

    private List<Integer> getContentSlots() {
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < menuConfig.size(); slot++) {
            if (slot == menuConfig.previousPage().slot()
                    || slot == menuConfig.nextPage().slot()
                    || slot == menuConfig.closeButton().slot()) {
                continue;
            }
            slots.add(slot);
        }
        return slots;
    }
}
