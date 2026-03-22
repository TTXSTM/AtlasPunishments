package com.example.punishments.listener;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.util.NetworkUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.util.Objects;

public final class PlayerConnectionListener implements Listener {
    private final PunishmentsPlugin plugin;
    private final PunishmentService punishmentService;
    private final MessageService messageService;

    public PlayerConnectionListener(PunishmentsPlugin plugin, PunishmentService punishmentService, MessageService messageService) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.punishmentService = Objects.requireNonNull(punishmentService, "punishmentService");
        this.messageService = Objects.requireNonNull(messageService, "messageService");
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (!plugin.isStorageReady()) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, messageService.message("storage-not-ready", java.util.Map.of()));
            return;
        }

        String ip = NetworkUtil.toIpString(event.getAddress());
        punishmentService.recordSeenPlayer(event.getUniqueId(), event.getName(), ip);

        try {
            punishmentService.findJoinBlockingPunishmentBlocking(event.getUniqueId(), ip)
                    .ifPresent(record -> event.disallow(
                            AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                            messageService.message("ban-screen-message", messageService.punishmentPlaceholders(record))
                    ));
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Join punishment lookup failed: " + rootCauseMessage(exception));
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, messageService.message("generic-error", java.util.Map.of()));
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
