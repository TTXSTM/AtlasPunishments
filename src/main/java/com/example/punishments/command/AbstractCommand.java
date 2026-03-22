package com.example.punishments.command;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.model.CommandActor;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.concurrent.CompletionException;

public abstract class AbstractCommand implements CommandExecutor {
    protected final PunishmentsPlugin plugin;
    protected final MessageService messageService;
    protected final PlayerLookupService lookupService;
    protected final PunishmentService punishmentService;

    protected AbstractCommand(
            PunishmentsPlugin plugin,
            MessageService messageService,
            PlayerLookupService lookupService,
            PunishmentService punishmentService
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.messageService = Objects.requireNonNull(messageService, "messageService");
        this.lookupService = Objects.requireNonNull(lookupService, "lookupService");
        this.punishmentService = Objects.requireNonNull(punishmentService, "punishmentService");
    }

    protected boolean ensureReady(CommandSender sender, String permission) {
        if (!sender.hasPermission(permission)) {
            messageService.send(sender, "no-permission");
            return false;
        }
        if (!plugin.isStorageReady()) {
            messageService.send(sender, "storage-not-ready");
            return false;
        }
        return true;
    }

    protected CommandActor actor(CommandSender sender) {
        if (sender instanceof Player player) {
            return new CommandActor(player.getUniqueId(), player.getName());
        }
        return new CommandActor(null, "Console");
    }

    protected void handleResolveFailure(CommandSender sender, ResolveResult.Status status) {
        switch (status) {
            case NOT_ONLINE -> messageService.send(sender, "player-not-found");
            case NEVER_JOINED -> messageService.send(sender, "player-never-joined");
            default -> {
            }
        }
    }

    protected Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while (current instanceof CompletionException completionException && completionException.getCause() != null) {
            current = completionException.getCause();
        }
        return current;
    }

    protected void runSync(Runnable runnable) {
        plugin.runSync(runnable);
    }

    @Override
    public abstract boolean onCommand(CommandSender sender, Command command, String label, String[] args);
}
