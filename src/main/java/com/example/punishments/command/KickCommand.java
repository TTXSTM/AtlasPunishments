package com.example.punishments.command;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.model.PunishmentCreationRequest;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.model.ResolvedPlayerTarget;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.util.CommandFlagParser;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public final class KickCommand extends AbstractCommand {
    private static final String PERMISSION = "atlaspunishments.kick";

    public KickCommand(
            PunishmentsPlugin plugin,
            MessageService messageService,
            PlayerLookupService lookupService,
            PunishmentService punishmentService
    ) {
        super(plugin, messageService, lookupService, punishmentService);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!ensureReady(sender, PERMISSION)) {
            return true;
        }

        CommandFlagParser.ParsedCommandInput parsed = CommandFlagParser.parse(args);
        if (parsed.args().size() < 2) {
            messageService.send(sender, "usage-kick");
            return true;
        }

        String targetInput = parsed.args().get(0);
        String reason = parsed.joinedFrom(1).trim();
        if (reason.isEmpty()) {
            messageService.send(sender, "usage-kick");
            return true;
        }

        ResolveResult result = lookupService.resolveOnlineTarget(targetInput);
        if (result.status() != ResolveResult.Status.FOUND) {
            handleResolveFailure(sender, result.status());
            return true;
        }

        ResolvedPlayerTarget target = result.target().orElseThrow();
        PunishmentCreationRequest request = new PunishmentCreationRequest(
                target,
                actor(sender),
                PunishmentType.KICK,
                reason,
                Instant.now(),
                null,
                parsed.silentRequested()
        );

        punishmentService.createPunishment(request).whenComplete((record, throwable) -> runSync(() -> {
            if (throwable != null) {
                plugin.getLogger().severe("Failed to create kick punishment: " + unwrap(throwable).getMessage());
                messageService.send(sender, "generic-error");
                return;
            }

            punishmentService.kickPlayer(record.targetUuid(), messageService.message("kick-message", messageService.punishmentPlaceholders(record)));
            Map<String, String> placeholders = new LinkedHashMap<>();
            placeholders.put("player", record.targetName());
            placeholders.put("reason", record.reason());
            messageService.send(sender, "kick-success", placeholders);
        }));

        return true;
    }
}
