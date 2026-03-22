package com.example.punishments.command;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.util.CommandFlagParser;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RevokeCommand extends AbstractCommand {
    private final String permission;
    private final Collection<PunishmentType> revokedTypes;
    private final String usageKey;
    private final String successKey;
    private final String notFoundKey;

    public RevokeCommand(
            PunishmentsPlugin plugin,
            MessageService messageService,
            PlayerLookupService lookupService,
            PunishmentService punishmentService,
            String permission,
            Collection<PunishmentType> revokedTypes,
            String usageKey,
            String successKey,
            String notFoundKey
    ) {
        super(plugin, messageService, lookupService, punishmentService);
        this.permission = permission;
        this.revokedTypes = revokedTypes;
        this.usageKey = usageKey;
        this.successKey = successKey;
        this.notFoundKey = notFoundKey;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!ensureReady(sender, permission)) {
            return true;
        }

        CommandFlagParser.ParsedCommandInput parsed = CommandFlagParser.parse(args);
        if (parsed.args().isEmpty()) {
            messageService.send(sender, usageKey);
            return true;
        }

        String targetInput = parsed.args().get(0);
        String reason = parsed.joinedFrom(1).trim();
        if (reason.isEmpty()) {
            reason = "No reason specified.";
        }

        String finalReason = reason;
        lookupService.resolvePunishmentTarget(targetInput).whenComplete((result, throwable) -> {
            if (throwable != null) {
                plugin.getLogger().severe("Failed to resolve revoke target: " + unwrap(throwable).getMessage());
                runSync(() -> messageService.send(sender, "generic-error"));
                return;
            }

            if (result.status() != ResolveResult.Status.FOUND) {
                runSync(() -> handleResolveFailure(sender, result.status()));
                return;
            }

            var target = result.target().orElseThrow();
            punishmentService.revokePunishments(target.uuid(), revokedTypes, actor(sender), finalReason)
                    .whenComplete((updated, revokeThrowable) -> runSync(() -> {
                        if (revokeThrowable != null) {
                            plugin.getLogger().severe("Failed to revoke punishment: " + unwrap(revokeThrowable).getMessage());
                            messageService.send(sender, "generic-error");
                            return;
                        }

                        Map<String, String> placeholders = new LinkedHashMap<>();
                        placeholders.put("player", target.lastKnownName());
                        messageService.send(sender, updated > 0 ? successKey : notFoundKey, placeholders);
                    }));
        });

        return true;
    }
}
