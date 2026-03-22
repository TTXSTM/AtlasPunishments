package com.example.punishments.command;

import com.example.punishments.PunishmentsPlugin;
import com.example.punishments.model.PunishmentCreationRequest;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.model.ResolvedPlayerTarget;
import com.example.punishments.service.DuplicatePunishmentException;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.util.CommandFlagParser;
import com.example.punishments.util.TimeUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PunishmentCommand extends AbstractCommand {
    private static final Pattern DURATION_PATTERN = Pattern.compile("(\\d+)([smhdw])", Pattern.CASE_INSENSITIVE);
    private final String permission;
    private final PunishmentType type;
    private final String usageKey;
    private final String successKey;
    private final boolean temporary;

    public PunishmentCommand(
            PunishmentsPlugin plugin,
            MessageService messageService,
            PlayerLookupService lookupService,
            PunishmentService punishmentService,
            String permission,
            PunishmentType type,
            String usageKey,
            String successKey,
            boolean temporary
    ) {
        super(plugin, messageService, lookupService, punishmentService);
        this.permission = permission;
        this.type = type;
        this.usageKey = usageKey;
        this.successKey = successKey;
        this.temporary = temporary;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!ensureReady(sender, permission)) {
            return true;
        }

        CommandFlagParser.ParsedCommandInput parsed = CommandFlagParser.parse(args);
        if (temporary ? parsed.args().size() < 3 : parsed.args().size() < 2) {
            messageService.send(sender, usageKey);
            return true;
        }

        String targetInput = parsed.args().get(0);
        Duration duration = null;
        Instant expiresAt = null;
        String durationText = "Permanent";
        int reasonStartIndex = 1;

        if (temporary) {
            try {
                duration = parseDuration(parsed.args().get(1));
            } catch (IllegalArgumentException exception) {
                messageService.send(sender, "invalid-duration");
                return true;
            }
            expiresAt = Instant.now().plus(duration);
            durationText = TimeUtil.formatDuration(duration);
            reasonStartIndex = 2;
        }

        String reason = parsed.joinedFrom(reasonStartIndex).trim();
        if (reason.isEmpty()) {
            messageService.send(sender, usageKey);
            return true;
        }

        Instant createdAt = Instant.now();
        String finalDurationText = durationText;
        Instant finalExpiresAt = expiresAt;

        lookupService.resolvePunishmentTarget(targetInput).whenComplete((result, throwable) -> {
            if (throwable != null) {
                plugin.getLogger().severe("Failed to resolve punishment target: " + unwrap(throwable).getMessage());
                runSync(() -> messageService.send(sender, "generic-error"));
                return;
            }

            if (result.status() != ResolveResult.Status.FOUND) {
                runSync(() -> handleResolveFailure(sender, result.status()));
                return;
            }

            ResolvedPlayerTarget target = result.target().orElseThrow();
            if (type == PunishmentType.IPBAN && (target.lastKnownIp() == null || target.lastKnownIp().isBlank())) {
                runSync(() -> messageService.send(sender, "player-ip-unavailable"));
                return;
            }

            PunishmentCreationRequest request = new PunishmentCreationRequest(
                    target,
                    actor(sender),
                    type,
                    reason,
                    createdAt,
                    finalExpiresAt,
                    parsed.silentRequested()
            );

            punishmentService.createPunishment(request).whenComplete((record, createThrowable) -> runSync(() -> {
                if (createThrowable != null) {
                    Throwable cause = unwrap(createThrowable);
                    if (cause instanceof DuplicatePunishmentException) {
                        messageService.send(sender, type.blocksChat() ? "already-muted" : "already-banned", Map.of("player", target.lastKnownName()));
                        return;
                    }
                    plugin.getLogger().severe("Failed to create punishment: " + cause.getMessage());
                    messageService.send(sender, "generic-error");
                    return;
                }

                if (type == PunishmentType.IPBAN) {
                    punishmentService.kickPlayersByIp(record.targetIp(), messageService.message("ban-screen-message", messageService.punishmentPlaceholders(record)));
                } else if (type.blocksJoin()) {
                    punishmentService.kickPlayer(record.targetUuid(), messageService.message("ban-screen-message", messageService.punishmentPlaceholders(record)));
                }

                Map<String, String> placeholders = new LinkedHashMap<>();
                placeholders.put("player", record.targetName());
                placeholders.put("reason", record.reason());
                placeholders.put("duration", finalDurationText);
                messageService.send(sender, successKey, placeholders);
            }));
        });

        return true;
    }

    private Duration parseDuration(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Duration is empty.");
        }

        Matcher matcher = DURATION_PATTERN.matcher(input);
        long totalSeconds = 0L;
        int consumed = 0;

        while (matcher.find()) {
            if (matcher.start() != consumed) {
                throw new IllegalArgumentException("Invalid duration.");
            }

            long amount = Long.parseLong(matcher.group(1));
            char unit = Character.toLowerCase(matcher.group(2).charAt(0));
            long multiplier = switch (unit) {
                case 's' -> 1L;
                case 'm' -> 60L;
                case 'h' -> 3_600L;
                case 'd' -> 86_400L;
                case 'w' -> 604_800L;
                default -> throw new IllegalArgumentException("Invalid duration unit.");
            };

            totalSeconds = Math.addExact(totalSeconds, Math.multiplyExact(amount, multiplier));
            consumed = matcher.end();
        }

        if (consumed != input.length() || totalSeconds <= 0L) {
            throw new IllegalArgumentException("Invalid duration.");
        }

        return Duration.ofSeconds(totalSeconds);
    }
}
