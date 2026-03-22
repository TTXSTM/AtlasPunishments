package com.example.punishments.listener;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PunishmentService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Objects;

public final class ChatMuteListener implements Listener {
    private final PunishmentsPlugin plugin;
    private final PunishmentService punishmentService;
    private final MessageService messageService;

    public ChatMuteListener(PunishmentsPlugin plugin, PunishmentService punishmentService, MessageService messageService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.punishmentService = Objects.requireNonNull(punishmentService, "punishmentService");
        this.messageService = Objects.requireNonNull(messageService, "messageService");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncPlayerChatEvent event) {
        if (!plugin.isStorageReady()) {
            return;
        }

        try {
            punishmentService.findActiveMuteBlocking(event.getPlayer().getUniqueId()).ifPresent(record -> {
                event.setCancelled(true);
                plugin.runSync(() -> event.getPlayer().sendMessage(
                        messageService.message("mute-chat-message", messageService.punishmentPlaceholders(record))
                ));
            });
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Mute lookup failed: " + rootCauseMessage(exception));
        }
    }

    private String rootCauseMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getMessage() == null ? current.getClass().getSimpleName() : current.getMessage();
    }
}
