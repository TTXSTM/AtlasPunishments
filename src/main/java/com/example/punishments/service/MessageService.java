package com.example.punishments.service;

import com.example.punishments.config.ConfigManager;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.PunishmentStatus;
import com.example.punishments.util.ConfigUtil;
import com.example.punishments.util.PlaceholderUtil;
import com.example.punishments.util.TimeUtil;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MessageService {
    private final ConfigManager configManager;
    private final DateTimeFormatter formatter;
    private final ZoneId zoneId;

    public MessageService(ConfigManager configManager) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        String pattern = configManager.mainConfig().getString("settings.date-time-format", "yyyy-MM-dd HH:mm:ss");
        String zone = configManager.mainConfig().getString("settings.default-timezone", "UTC");
        this.formatter = DateTimeFormatter.ofPattern(pattern);
        this.zoneId = ZoneId.of(zone);
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        for (String line : lines(key, placeholders)) {
            sender.sendMessage(line);
        }
    }

    public String message(String key, Map<String, String> placeholders) {
        return String.join("\n", lines(key, placeholders));
    }

    public List<String> lines(String key, Map<String, String> placeholders) {
        ConfigurationSection messages = configManager.messagesConfig();
        List<String> rawLines = ConfigUtil.getStringListOrSingle(messages, key);
        Map<String, String> merged = mergeDefaults(placeholders);
        return rawLines.stream()
                .map(line -> ChatColor.translateAlternateColorCodes('&', PlaceholderUtil.apply(line, merged)))
                .toList();
    }

    public Map<String, String> punishmentPlaceholders(PunishmentRecord record) {
        Map<String, String> placeholders = new LinkedHashMap<>();
        placeholders.put("player", record.targetName());
        placeholders.put("type", record.type().name());
        placeholders.put("reason", record.reason());
        placeholders.put("actor", record.actorName());
        placeholders.put("created_at", TimeUtil.formatInstant(record.createdAt(), formatter, zoneId));
        placeholders.put("expires_at", TimeUtil.formatInstant(record.expiresAt(), formatter, zoneId));
        placeholders.put("status", statusLabel(record.getStatus(java.time.Instant.now())));
        placeholders.put("remove_reason", record.removeReason() == null ? "N/A" : record.removeReason());
        placeholders.put("removed_by", record.removedBy() == null ? "N/A" : record.removedBy());
        return mergeDefaults(placeholders);
    }

    public String formatInstant(java.time.Instant instant) {
        return TimeUtil.formatInstant(instant, formatter, zoneId);
    }

    public String statusLabel(PunishmentStatus status) {
        return switch (status) {
            case ACTIVE -> "Active";
            case EXPIRED -> "Expired";
            case REMOVED -> "Removed";
            case COMPLETED -> "Completed";
        };
    }

    private Map<String, String> mergeDefaults(Map<String, String> placeholders) {
        Map<String, String> merged = new LinkedHashMap<>(placeholders);
        String prefix = configManager.messagesConfig().getString("prefix", "");
        merged.putIfAbsent("prefix", prefix);
        return merged;
    }
}
