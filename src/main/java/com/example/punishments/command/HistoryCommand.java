package com.example.punishments.command;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.gui.HistoryMenu;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.util.CommandFlagParser;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public final class HistoryCommand extends AbstractCommand {
    private static final String BASE_PERMISSION = "atlaspunishments.history";
    private static final String OTHERS_PERMISSION = "atlaspunishments.history.others";

    private final HistoryMenu historyMenu;

    public HistoryCommand(
            PunishmentsPlugin plugin,
            MessageService messageService,
            PlayerLookupService lookupService,
            PunishmentService punishmentService,
            HistoryMenu historyMenu
    ) {
        super(plugin, messageService, lookupService, punishmentService);
        this.historyMenu = historyMenu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!ensureReady(sender, BASE_PERMISSION)) {
            return true;
        }

        CommandFlagParser.ParsedCommandInput parsed = CommandFlagParser.parse(args);
        if (parsed.args().isEmpty()) {
            messageService.send(sender, "usage-history");
            return true;
        }

        String targetInput = parsed.args().get(0);
        lookupService.resolvePunishmentTarget(targetInput).whenComplete((result, throwable) -> {
            if (throwable != null) {
                plugin.getLogger().severe("Failed to resolve history target: " + unwrap(throwable).getMessage());
                runSync(() -> messageService.send(sender, "generic-error"));
                return;
            }

            if (result.status() != ResolveResult.Status.FOUND) {
                runSync(() -> handleResolveFailure(sender, result.status()));
                return;
            }

            var target = result.target().orElseThrow();
            if (sender instanceof Player player
                    && !player.getUniqueId().equals(target.uuid())
                    && !sender.hasPermission(OTHERS_PERMISSION)) {
                runSync(() -> messageService.send(sender, "no-permission"));
                return;
            }

            if (sender instanceof Player) {
                runSync(() -> messageService.send(sender, "history-loading", Map.of("player", target.lastKnownName())));
            }

            punishmentService.getHistory(target.uuid()).whenComplete((history, historyThrowable) -> runSync(() -> {
                if (historyThrowable != null) {
                    plugin.getLogger().severe("Failed to load punishment history: " + unwrap(historyThrowable).getMessage());
                    messageService.send(sender, "generic-error");
                    return;
                }

                if (sender instanceof Player player && player.isOnline()) {
                    historyMenu.open(player, target.uuid(), target.lastKnownName(), history, 0);
                    return;
                }

                if (history.isEmpty()) {
                    messageService.send(sender, "history-empty", Map.of("player", target.lastKnownName()));
                    return;
                }

                sender.sendMessage("Punishment history for " + target.lastKnownName() + ':');
                for (PunishmentRecord record : history) {
                    sender.sendMessage("- " + record.type().name()
                            + " | reason=" + record.reason()
                            + " | actor=" + record.actorName()
                            + " | created=" + messageService.formatInstant(record.createdAt())
                            + " | expires=" + messageService.formatInstant(record.expiresAt())
                            + " | status=" + messageService.statusLabel(record.getStatus(java.time.Instant.now())));
                }
            }));
        });

        return true;
    }
}
