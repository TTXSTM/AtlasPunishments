package com.example.punishments.service;

import com.example.punishments.model.CommandActor;
import com.example.punishments.model.PlayerProfile;
import com.example.punishments.model.PunishmentCreationRequest;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.storage.PunishmentRepository;
import com.example.punishments.util.NetworkUtil;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class PunishmentService {
    private final JavaPlugin plugin;
    private final PunishmentRepository repository;
    private final long muteCacheTtlMillis;
    private final Logger logger;
    private final Map<UUID, Optional<PunishmentRecord>> muteCache;
    private final Map<UUID, Long> muteCacheExpiry;

    public PunishmentService(JavaPlugin plugin, PunishmentRepository repository, long muteCacheTtlMillis, Logger logger) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.muteCacheTtlMillis = muteCacheTtlMillis;
        this.logger = Objects.requireNonNull(logger, "logger");
        this.muteCache = new ConcurrentHashMap<>();
        this.muteCacheExpiry = new ConcurrentHashMap<>();
    }

    public CompletableFuture<PunishmentRecord> createPunishment(PunishmentCreationRequest request) {
        CompletableFuture<List<PunishmentRecord>> duplicateCheck = switch (request.type()) {
            case BAN, TEMPBAN, IPBAN -> repository.getActiveJoinBlockingPunishments(
                    request.target().uuid(),
                    request.target().lastKnownIp()
            );
            case MUTE, TEMPMUTE -> repository.getActiveMutes(request.target().uuid());
            case KICK -> CompletableFuture.completedFuture(List.of());
        };

        return duplicateCheck.thenCompose(existing -> {
            if (!existing.isEmpty()) {
                throw new CompletionException(new DuplicatePunishmentException("Target already has an active punishment of this class."));
            }

            PunishmentRecord record = new PunishmentRecord(
                    UUID.randomUUID().toString(),
                    request.target().uuid(),
                    request.target().lastKnownName(),
                    request.target().lastKnownIp(),
                    request.actor().uuid(),
                    request.actor().name(),
                    request.type(),
                    request.reason(),
                    request.createdAt(),
                    request.expiresAt(),
                    request.type() != PunishmentType.KICK,
                    false,
                    null,
                    null,
                    null
            );

            return repository.createPunishment(record).thenApply(ignored -> {
                invalidate(record.targetUuid());
                return record;
            });
        });
    }

    public CompletableFuture<Integer> revokePunishments(
            UUID targetUuid,
            Collection<PunishmentType> types,
            CommandActor actor,
            String reason
    ) {
        return repository.revokeActivePunishmentsByType(targetUuid, types, actor.name(), Instant.now(), reason)
                .thenApply(updated -> {
                    invalidate(targetUuid);
                    return updated;
                });
    }

    public CompletableFuture<List<PunishmentRecord>> getHistory(UUID targetUuid) {
        return repository.getPunishmentHistory(targetUuid);
    }

    public Optional<PunishmentRecord> findActiveMuteBlocking(UUID targetUuid) {
        long now = System.currentTimeMillis();
        Optional<PunishmentRecord> cachedPunishment = muteCache.get(targetUuid);
        Long cachedUntil = muteCacheExpiry.get(targetUuid);
        if (cachedPunishment != null && cachedUntil != null && cachedUntil > now) {
            return cachedPunishment;
        }

        List<PunishmentRecord> punishments = repository.getActiveMutes(targetUuid).join();
        Optional<PunishmentRecord> result = punishments.stream().findFirst();
        muteCache.put(targetUuid, result);
        muteCacheExpiry.put(targetUuid, now + muteCacheTtlMillis);
        return result;
    }

    public Optional<PunishmentRecord> findJoinBlockingPunishmentBlocking(UUID targetUuid, String ip) {
        List<PunishmentRecord> punishments = repository.getActiveJoinBlockingPunishments(targetUuid, ip).join();
        return punishments.stream().findFirst();
    }

    public CompletableFuture<Integer> cleanupExpiredPunishments() {
        return repository.cleanupExpiredPunishments(Instant.now());
    }

    public void recordSeenPlayer(UUID uuid, String name, String ip) {
        repository.upsertPlayerProfile(new PlayerProfile(uuid, name, ip, Instant.now()))
                .exceptionally(throwable -> {
                    logger.log(Level.SEVERE, "Failed to save player profile for " + name + ".", throwable);
                    return null;
                });
    }

    public void kickPlayer(UUID targetUuid, String message) {
        Player player = plugin.getServer().getPlayer(targetUuid);
        if (player != null && player.isOnline()) {
            player.kickPlayer(message);
        }
    }

    public void kickPlayersByIp(String ip, String message) {
        if (ip == null || ip.isBlank()) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            String playerIp = NetworkUtil.toIpString(player.getAddress() == null ? null : player.getAddress().getAddress());
            if (ip.equals(playerIp)) {
                player.kickPlayer(message);
            }
        }
    }

    public void invalidate(UUID targetUuid) {
        muteCache.remove(targetUuid);
        muteCacheExpiry.remove(targetUuid);
    }

    public void clearCaches() {
        muteCache.clear();
        muteCacheExpiry.clear();
    }
}
