package com.example.punishments.listener;

import com.example.punishments.gui.HistoryMenu;
import com.example.punishments.gui.HistoryMenuHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Objects;

public final class HistoryMenuListener implements Listener {
    private final HistoryMenu historyMenu;

    public HistoryMenuListener(HistoryMenu historyMenu) {
        this.historyMenu = Objects.requireNonNull(historyMenu, "historyMenu");
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof HistoryMenuHolder holder)) {
            return;
        }

        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        int slot = event.getRawSlot();
        if (historyMenu.isCloseSlot(slot)) {
            player.closeInventory();
            return;
        }
        if (historyMenu.isPreviousSlot(slot)) {
            historyMenu.open(player, holder.targetUuid(), holder.targetName(), holder.punishments(), holder.page() - 1);
            return;
        }
        if (historyMenu.isNextSlot(slot)) {
            historyMenu.open(player, holder.targetUuid(), holder.targetName(), holder.punishments(), holder.page() + 1);
        }
    }
}
