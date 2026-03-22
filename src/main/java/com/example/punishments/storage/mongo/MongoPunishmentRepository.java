package com.example.punishments.storage.mongo;

import com.example.punishments.model.PlayerProfile;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.storage.PunishmentRepository;
import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.Updates;
import org.bson.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class MongoPunishmentRepository implements PunishmentRepository {
    private final MongoClient client;
    private final MongoCollection<Document> punishmentsCollection;
    private final MongoCollection<Document> profilesCollection;
    private final ExecutorService executor;
    private final Logger logger;

    public MongoPunishmentRepository(String uri, String databaseName, String collectionName, ExecutorService executor, Logger logger) {
        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(uri))
                .build();
        this.client = MongoClients.create(settings);
        MongoDatabase database = client.getDatabase(databaseName);
        this.punishmentsCollection = database.getCollection(collectionName);
        this.profilesCollection = database.getCollection(collectionName + "_profiles");
        this.executor = executor;
        this.logger = logger;
    }

    @Override
    public CompletableFuture<Void> initializeSchemaIfNeeded() {
        return runAsync(() -> {
            punishmentsCollection.createIndex(Indexes.ascending("target_uuid"));
            punishmentsCollection.createIndex(Indexes.ascending("active", "type", "expires_at"));
            punishmentsCollection.createIndex(Indexes.ascending("target_ip", "active", "type"));
            profilesCollection.createIndex(Indexes.ascending("name_lower", "updated_at"));
        });
    }

    @Override
    public CompletableFuture<Void> createPunishment(PunishmentRecord record) {
        return runAsync(() -> punishmentsCollection.insertOne(toDocument(record)));
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getPunishmentHistory(UUID targetUuid) {
        return supplyAsync(() -> readPunishments(
                punishmentsCollection.find(Filters.eq("target_uuid", targetUuid.toString()))
                        .sort(Sorts.descending("created_at"))
        ));
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActivePunishments(UUID targetUuid) {
        long now = Instant.now().toEpochMilli();
        return supplyAsync(() -> readPunishments(
                punishmentsCollection.find(Filters.and(
                                Filters.eq("target_uuid", targetUuid.toString()),
                                Filters.eq("active", true),
                                Filters.or(Filters.eq("expires_at", null), Filters.gt("expires_at", now))
                        ))
                        .sort(Sorts.descending("created_at"))
        ));
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActiveMutes(UUID targetUuid) {
        long now = Instant.now().toEpochMilli();
        return supplyAsync(() -> readPunishments(
                punishmentsCollection.find(Filters.and(
                                Filters.eq("target_uuid", targetUuid.toString()),
                                Filters.eq("active", true),
                                Filters.in("type", PunishmentType.MUTE.name(), PunishmentType.TEMPMUTE.name()),
                                Filters.or(Filters.eq("expires_at", null), Filters.gt("expires_at", now))
                        ))
                        .sort(Sorts.descending("created_at"))
        ));
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActiveJoinBlockingPunishments(UUID targetUuid, String ip) {
        long now = Instant.now().toEpochMilli();
        var baseFilter = Filters.and(
                Filters.eq("active", true),
                Filters.in("type", PunishmentType.BAN.name(), PunishmentType.TEMPBAN.name(), PunishmentType.IPBAN.name()),
                Filters.or(Filters.eq("expires_at", null), Filters.gt("expires_at", now))
        );

        var targetFilter = Filters.eq("target_uuid", targetUuid.toString());
        var filter = (ip == null || ip.isBlank())
                ? Filters.and(baseFilter, targetFilter)
                : Filters.and(baseFilter, Filters.or(
                        targetFilter,
                        Filters.and(Filters.eq("type", PunishmentType.IPBAN.name()), Filters.eq("target_ip", ip))
                ));

        return supplyAsync(() -> readPunishments(
                punishmentsCollection.find(filter).sort(Sorts.descending("created_at"))
        ));
    }

    @Override
    public CompletableFuture<Integer> revokePunishment(String punishmentId, String removedBy, Instant removedAt, String removeReason) {
        return supplyAsync(() -> (int) punishmentsCollection.updateOne(
                Filters.and(Filters.eq("_id", punishmentId), Filters.eq("active", true)),
                Updates.combine(
                        Updates.set("active", false),
                        Updates.set("removed", true),
                        Updates.set("removed_by", removedBy),
                        Updates.set("removed_at", removedAt.toEpochMilli()),
                        Updates.set("remove_reason", removeReason)
                )
        ).getModifiedCount());
    }

    @Override
    public CompletableFuture<Integer> revokeActivePunishmentsByType(
            UUID targetUuid,
            Collection<PunishmentType> types,
            String removedBy,
            Instant removedAt,
            String removeReason
    ) {
        if (types.isEmpty()) {
            return CompletableFuture.completedFuture(0);
        }

        return supplyAsync(() -> {
            List<String> names = types.stream().map(Enum::name).toList();
            return (int) punishmentsCollection.updateMany(
                    Filters.and(
                            Filters.eq("target_uuid", targetUuid.toString()),
                            Filters.eq("active", true),
                            Filters.in("type", names)
                    ),
                    Updates.combine(
                            Updates.set("active", false),
                            Updates.set("removed", true),
                            Updates.set("removed_by", removedBy),
                            Updates.set("removed_at", removedAt.toEpochMilli()),
                            Updates.set("remove_reason", removeReason)
                    )
            ).getModifiedCount();
        });
    }

    @Override
    public CompletableFuture<Integer> cleanupExpiredPunishments(Instant now) {
        return supplyAsync(() -> (int) punishmentsCollection.updateMany(
                Filters.and(
                        Filters.eq("active", true),
                        Filters.ne("expires_at", null),
                        Filters.lte("expires_at", now.toEpochMilli())
                ),
                Updates.set("active", false)
        ).getModifiedCount());
    }

    @Override
    public CompletableFuture<Void> upsertPlayerProfile(PlayerProfile profile) {
        return runAsync(() -> profilesCollection.replaceOne(
                Filters.eq("_id", profile.uuid().toString()),
                toDocument(profile),
                new ReplaceOptions().upsert(true)
        ));
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> findProfileByName(String playerName) {
        return supplyAsync(() -> Optional.ofNullable(
                profilesCollection.find(Filters.eq("name_lower", playerName.toLowerCase()))
                        .sort(Sorts.descending("updated_at"))
                        .first()
        ).map(this::toPlayerProfile));
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> findProfileByUuid(UUID uuid) {
        return supplyAsync(() -> Optional.ofNullable(
                profilesCollection.find(Filters.eq("_id", uuid.toString())).first()
        ).map(this::toPlayerProfile));
    }

    @Override
    public String storageName() {
        return "MONGODB";
    }

    @Override
    public void close() {
        client.close();
    }

    private List<PunishmentRecord> readPunishments(Iterable<Document> documents) {
        List<PunishmentRecord> records = new ArrayList<>();
        for (Document document : documents) {
            records.add(toPunishmentRecord(document));
        }
        return records;
    }

    private Document toDocument(PunishmentRecord record) {
        return new Document("_id", record.id())
                .append("target_uuid", record.targetUuid().toString())
                .append("target_name", record.targetName())
                .append("target_ip", record.targetIp())
                .append("actor_uuid", record.actorUuid() == null ? null : record.actorUuid().toString())
                .append("actor_name", record.actorName())
                .append("type", record.type().name())
                .append("reason", record.reason())
                .append("created_at", record.createdAt().toEpochMilli())
                .append("expires_at", record.expiresAt() == null ? null : record.expiresAt().toEpochMilli())
                .append("active", record.active())
                .append("removed", record.removed())
                .append("removed_by", record.removedBy())
                .append("removed_at", record.removedAt() == null ? null : record.removedAt().toEpochMilli())
                .append("remove_reason", record.removeReason());
    }

    private Document toDocument(PlayerProfile profile) {
        return new Document("_id", profile.uuid().toString())
                .append("last_name", profile.lastKnownName())
                .append("name_lower", profile.nameLower())
                .append("last_ip", profile.lastKnownIp())
                .append("updated_at", profile.updatedAt().toEpochMilli());
    }

    private PunishmentRecord toPunishmentRecord(Document document) {
        String actorUuid = document.getString("actor_uuid");
        Long expiresAt = document.getLong("expires_at");
        Long removedAt = document.getLong("removed_at");

        return new PunishmentRecord(
                document.getString("_id"),
                UUID.fromString(document.getString("target_uuid")),
                document.getString("target_name"),
                document.getString("target_ip"),
                actorUuid == null ? null : UUID.fromString(actorUuid),
                document.getString("actor_name"),
                PunishmentType.valueOf(document.getString("type")),
                document.getString("reason"),
                Instant.ofEpochMilli(document.getLong("created_at")),
                expiresAt == null ? null : Instant.ofEpochMilli(expiresAt),
                document.getBoolean("active", false),
                document.getBoolean("removed", false),
                document.getString("removed_by"),
                removedAt == null ? null : Instant.ofEpochMilli(removedAt),
                document.getString("remove_reason")
        );
    }

    private PlayerProfile toPlayerProfile(Document document) {
        return new PlayerProfile(
                UUID.fromString(document.getString("_id")),
                document.getString("last_name"),
                document.getString("last_ip"),
                Instant.ofEpochMilli(document.getLong("updated_at"))
        );
    }

    private CompletableFuture<Void> runAsync(MongoRunnable runnable) {
        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "MongoDB operation failed.", exception);
                throw new CompletionException(exception);
            }
        }, executor);
    }

    private <T> CompletableFuture<T> supplyAsync(MongoSupplier<T> supplier) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "MongoDB operation failed.", exception);
                throw new CompletionException(exception);
            }
        }, executor);
    }

    @FunctionalInterface
    private interface MongoRunnable {
        void run();
    }

    @FunctionalInterface
    private interface MongoSupplier<T> {
        T get();
    }
}
