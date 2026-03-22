package com.example.punishments.storage;

import com.example.punishments.model.PlayerProfile;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.PunishmentType;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface PunishmentRepository extends AutoCloseable {
    CompletableFuture<Void> initializeSchemaIfNeeded();

    CompletableFuture<Void> createPunishment(PunishmentRecord record);

    CompletableFuture<List<PunishmentRecord>> getPunishmentHistory(UUID targetUuid);

    CompletableFuture<List<PunishmentRecord>> getActivePunishments(UUID targetUuid);

    CompletableFuture<List<PunishmentRecord>> getActiveMutes(UUID targetUuid);

    CompletableFuture<List<PunishmentRecord>> getActiveJoinBlockingPunishments(UUID targetUuid, String ip);

    CompletableFuture<Integer> revokePunishment(String punishmentId, String removedBy, Instant removedAt, String removeReason);

    CompletableFuture<Integer> revokeActivePunishmentsByType(
            UUID targetUuid,
            Collection<PunishmentType> types,
            String removedBy,
            Instant removedAt,
            String removeReason
    );

    CompletableFuture<Integer> cleanupExpiredPunishments(Instant now);

    CompletableFuture<Void> upsertPlayerProfile(PlayerProfile profile);

    CompletableFuture<Optional<PlayerProfile>> findProfileByName(String playerName);

    CompletableFuture<Optional<PlayerProfile>> findProfileByUuid(UUID uuid);

    String storageName();

    @Override
    void close();
}
