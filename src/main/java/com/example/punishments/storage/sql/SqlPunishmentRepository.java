package com.example.punishments.storage.sql;

import com.example.punishments.model.PlayerProfile;
import com.example.punishments.model.PunishmentRecord;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.storage.PunishmentRepository;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.Types;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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

public final class SqlPunishmentRepository implements PunishmentRepository {
    private static final String CREATE_PUNISHMENTS_TABLE = """
            CREATE TABLE IF NOT EXISTS punishments (
                id VARCHAR(64) PRIMARY KEY,
                target_uuid VARCHAR(36) NOT NULL,
                target_name VARCHAR(64) NOT NULL,
                target_ip VARCHAR(64),
                actor_uuid VARCHAR(36),
                actor_name VARCHAR(64) NOT NULL,
                type VARCHAR(16) NOT NULL,
                reason TEXT NOT NULL,
                created_at BIGINT NOT NULL,
                expires_at BIGINT NULL,
                active BOOLEAN NOT NULL,
                removed BOOLEAN NOT NULL,
                removed_by VARCHAR(64),
                removed_at BIGINT NULL,
                remove_reason TEXT
            )
            """;

    private static final String CREATE_PLAYER_PROFILES_TABLE = """
            CREATE TABLE IF NOT EXISTS player_profiles (
                uuid VARCHAR(36) PRIMARY KEY,
                last_name VARCHAR(64) NOT NULL,
                name_lower VARCHAR(64) NOT NULL,
                last_ip VARCHAR(64),
                updated_at BIGINT NOT NULL
            )
            """;

    private final HikariDataSource dataSource;
    private final SqlDialect dialect;
    private final ExecutorService executor;
    private final Logger logger;

    public SqlPunishmentRepository(HikariDataSource dataSource, SqlDialect dialect, ExecutorService executor, Logger logger) {
        this.dataSource = dataSource;
        this.dialect = dialect;
        this.executor = executor;
        this.logger = logger;
    }

    @Override
    public CompletableFuture<Void> initializeSchemaIfNeeded() {
        return runAsync(() -> {
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement()) {
                if (dialect.sqlite()) {
                    statement.execute("PRAGMA foreign_keys = ON");
                    statement.execute("PRAGMA journal_mode = WAL");
                    statement.execute("PRAGMA synchronous = NORMAL");
                }

                statement.execute(CREATE_PUNISHMENTS_TABLE);
                statement.execute(CREATE_PLAYER_PROFILES_TABLE);
                statement.execute("CREATE INDEX IF NOT EXISTS idx_punishments_target_uuid ON punishments (target_uuid)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_punishments_active_type ON punishments (active, type)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_punishments_expires_at ON punishments (expires_at)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_punishments_target_ip ON punishments (target_ip)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_profiles_name_lower ON player_profiles (name_lower)");
                statement.execute("CREATE INDEX IF NOT EXISTS idx_profiles_updated_at ON player_profiles (updated_at)");
            }
        });
    }

    @Override
    public CompletableFuture<Void> createPunishment(PunishmentRecord record) {
        return runAsync(() -> {
            String sql = """
                    INSERT INTO punishments (
                        id, target_uuid, target_name, target_ip, actor_uuid, actor_name, type, reason,
                        created_at, expires_at, active, removed, removed_by, removed_at, remove_reason
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                bindPunishmentInsert(statement, record);
                statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getPunishmentHistory(UUID targetUuid) {
        return supplyAsync(() -> {
            String sql = "SELECT * FROM punishments WHERE target_uuid = ? ORDER BY created_at DESC";
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, targetUuid.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    return readPunishments(resultSet);
                }
            }
        });
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActivePunishments(UUID targetUuid) {
        return supplyAsync(() -> {
            String sql = """
                    SELECT * FROM punishments
                    WHERE target_uuid = ? AND active = ? AND (expires_at IS NULL OR expires_at > ?)
                    ORDER BY created_at DESC
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, targetUuid.toString());
                statement.setBoolean(2, true);
                statement.setLong(3, Instant.now().toEpochMilli());
                try (ResultSet resultSet = statement.executeQuery()) {
                    return readPunishments(resultSet);
                }
            }
        });
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActiveMutes(UUID targetUuid) {
        return supplyAsync(() -> {
            String sql = """
                    SELECT * FROM punishments
                    WHERE target_uuid = ? AND active = ? AND type IN (?, ?)
                    AND (expires_at IS NULL OR expires_at > ?)
                    ORDER BY created_at DESC
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, targetUuid.toString());
                statement.setBoolean(2, true);
                statement.setString(3, PunishmentType.MUTE.name());
                statement.setString(4, PunishmentType.TEMPMUTE.name());
                statement.setLong(5, Instant.now().toEpochMilli());
                try (ResultSet resultSet = statement.executeQuery()) {
                    return readPunishments(resultSet);
                }
            }
        });
    }

    @Override
    public CompletableFuture<List<PunishmentRecord>> getActiveJoinBlockingPunishments(UUID targetUuid, String ip) {
        return supplyAsync(() -> {
            String sql = """
                    SELECT * FROM punishments
                    WHERE active = ? AND type IN (?, ?, ?)
                    AND (expires_at IS NULL OR expires_at > ?)
                    AND (target_uuid = ? OR (type = ? AND target_ip = ?))
                    ORDER BY created_at DESC
                    """;

            String sqlWithoutIp = """
                    SELECT * FROM punishments
                    WHERE active = ? AND type IN (?, ?, ?)
                    AND (expires_at IS NULL OR expires_at > ?)
                    AND target_uuid = ?
                    ORDER BY created_at DESC
                    """;

            boolean withIp = ip != null && !ip.isBlank();
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(withIp ? sql : sqlWithoutIp)) {
                statement.setBoolean(1, true);
                statement.setString(2, PunishmentType.BAN.name());
                statement.setString(3, PunishmentType.TEMPBAN.name());
                statement.setString(4, PunishmentType.IPBAN.name());
                statement.setLong(5, Instant.now().toEpochMilli());
                statement.setString(6, targetUuid.toString());
                if (withIp) {
                    statement.setString(7, PunishmentType.IPBAN.name());
                    statement.setString(8, ip);
                }

                try (ResultSet resultSet = statement.executeQuery()) {
                    return readPunishments(resultSet);
                }
            }
        });
    }

    @Override
    public CompletableFuture<Integer> revokePunishment(String punishmentId, String removedBy, Instant removedAt, String removeReason) {
        return supplyAsync(() -> {
            String sql = """
                    UPDATE punishments
                    SET active = ?, removed = ?, removed_by = ?, removed_at = ?, remove_reason = ?
                    WHERE id = ? AND active = ?
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setBoolean(1, false);
                statement.setBoolean(2, true);
                statement.setString(3, removedBy);
                statement.setLong(4, removedAt.toEpochMilli());
                statement.setString(5, removeReason);
                statement.setString(6, punishmentId);
                statement.setBoolean(7, true);
                return statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Integer> revokeActivePunishmentsByType(
            UUID targetUuid,
            Collection<PunishmentType> types,
            String removedBy,
            Instant removedAt,
            String removeReason
    ) {
        return supplyAsync(() -> {
            if (types.isEmpty()) {
                return 0;
            }

            StringBuilder placeholders = new StringBuilder();
            for (int i = 0; i < types.size(); i++) {
                if (i > 0) {
                    placeholders.append(", ");
                }
                placeholders.append('?');
            }

            String sql = """
                    UPDATE punishments
                    SET active = ?, removed = ?, removed_by = ?, removed_at = ?, remove_reason = ?
                    WHERE target_uuid = ? AND active = ? AND type IN (%s)
                    """.formatted(placeholders);

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                int index = 1;
                statement.setBoolean(index++, false);
                statement.setBoolean(index++, true);
                statement.setString(index++, removedBy);
                statement.setLong(index++, removedAt.toEpochMilli());
                statement.setString(index++, removeReason);
                statement.setString(index++, targetUuid.toString());
                statement.setBoolean(index++, true);
                for (PunishmentType type : types) {
                    statement.setString(index++, type.name());
                }
                return statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Integer> cleanupExpiredPunishments(Instant now) {
        return supplyAsync(() -> {
            String sql = """
                    UPDATE punishments
                    SET active = ?
                    WHERE active = ? AND expires_at IS NOT NULL AND expires_at <= ?
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setBoolean(1, false);
                statement.setBoolean(2, true);
                statement.setLong(3, now.toEpochMilli());
                return statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Void> upsertPlayerProfile(PlayerProfile profile) {
        return runAsync(() -> {
            String sql = switch (dialect) {
                case MYSQL -> """
                        INSERT INTO player_profiles (uuid, last_name, name_lower, last_ip, updated_at)
                        VALUES (?, ?, ?, ?, ?)
                        ON DUPLICATE KEY UPDATE
                            last_name = VALUES(last_name),
                            name_lower = VALUES(name_lower),
                            last_ip = VALUES(last_ip),
                            updated_at = VALUES(updated_at)
                        """;
                case SQLITE -> """
                        INSERT INTO player_profiles (uuid, last_name, name_lower, last_ip, updated_at)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT(uuid) DO UPDATE SET
                            last_name = excluded.last_name,
                            name_lower = excluded.name_lower,
                            last_ip = excluded.last_ip,
                            updated_at = excluded.updated_at
                        """;
            };

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, profile.uuid().toString());
                statement.setString(2, profile.lastKnownName());
                statement.setString(3, profile.nameLower());
                statement.setString(4, profile.lastKnownIp());
                statement.setLong(5, profile.updatedAt().toEpochMilli());
                statement.executeUpdate();
            }
        });
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> findProfileByName(String playerName) {
        return supplyAsync(() -> {
            String sql = """
                    SELECT * FROM player_profiles
                    WHERE name_lower = ?
                    ORDER BY updated_at DESC
                    LIMIT 1
                    """;

            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, playerName.toLowerCase());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return Optional.of(readProfile(resultSet));
                    }
                    return Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletableFuture<Optional<PlayerProfile>> findProfileByUuid(UUID uuid) {
        return supplyAsync(() -> {
            String sql = "SELECT * FROM player_profiles WHERE uuid = ? LIMIT 1";
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, uuid.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return Optional.of(readProfile(resultSet));
                    }
                    return Optional.empty();
                }
            }
        });
    }

    @Override
    public String storageName() {
        return dialect.name();
    }

    @Override
    public void close() {
        dataSource.close();
    }

    private void bindPunishmentInsert(PreparedStatement statement, PunishmentRecord record) throws SQLException {
        statement.setString(1, record.id());
        statement.setString(2, record.targetUuid().toString());
        statement.setString(3, record.targetName());
        statement.setString(4, record.targetIp());
        statement.setString(5, record.actorUuid() == null ? null : record.actorUuid().toString());
        statement.setString(6, record.actorName());
        statement.setString(7, record.type().name());
        statement.setString(8, record.reason());
        statement.setLong(9, record.createdAt().toEpochMilli());
        bindNullableLong(statement, 10, record.expiresAt() == null ? null : record.expiresAt().toEpochMilli());
        statement.setBoolean(11, record.active());
        statement.setBoolean(12, record.removed());
        statement.setString(13, record.removedBy());
        bindNullableLong(statement, 14, record.removedAt() == null ? null : record.removedAt().toEpochMilli());
        statement.setString(15, record.removeReason());
    }

    private List<PunishmentRecord> readPunishments(ResultSet resultSet) throws SQLException {
        List<PunishmentRecord> punishments = new ArrayList<>();
        while (resultSet.next()) {
            punishments.add(readPunishment(resultSet));
        }
        return punishments;
    }

    private PunishmentRecord readPunishment(ResultSet resultSet) throws SQLException {
        String actorUuid = resultSet.getString("actor_uuid");
        Long expiresAt = readNullableLong(resultSet, "expires_at");
        Long removedAt = readNullableLong(resultSet, "removed_at");

        return new PunishmentRecord(
                resultSet.getString("id"),
                UUID.fromString(resultSet.getString("target_uuid")),
                resultSet.getString("target_name"),
                resultSet.getString("target_ip"),
                actorUuid == null ? null : UUID.fromString(actorUuid),
                resultSet.getString("actor_name"),
                PunishmentType.valueOf(resultSet.getString("type")),
                resultSet.getString("reason"),
                Instant.ofEpochMilli(resultSet.getLong("created_at")),
                expiresAt == null ? null : Instant.ofEpochMilli(expiresAt),
                resultSet.getBoolean("active"),
                resultSet.getBoolean("removed"),
                resultSet.getString("removed_by"),
                removedAt == null ? null : Instant.ofEpochMilli(removedAt),
                resultSet.getString("remove_reason")
        );
    }

    private void bindNullableLong(PreparedStatement statement, int parameterIndex, Long value) throws SQLException {
        if (value == null) {
            statement.setNull(parameterIndex, Types.BIGINT);
            return;
        }
        statement.setLong(parameterIndex, value);
    }

    private Long readNullableLong(ResultSet resultSet, String column) throws SQLException {
        long value = resultSet.getLong(column);
        return resultSet.wasNull() ? null : value;
    }

    private PlayerProfile readProfile(ResultSet resultSet) throws SQLException {
        return new PlayerProfile(
                UUID.fromString(resultSet.getString("uuid")),
                resultSet.getString("last_name"),
                resultSet.getString("last_ip"),
                Instant.ofEpochMilli(resultSet.getLong("updated_at"))
        );
    }

    private CompletableFuture<Void> runAsync(SqlRunnable runnable) {
        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            } catch (SQLException exception) {
                logger.log(Level.SEVERE, "Database operation failed.", exception);
                throw new CompletionException(exception);
            }
        }, executor);
    }

    private <T> CompletableFuture<T> supplyAsync(SqlSupplier<T> supplier) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (SQLException exception) {
                logger.log(Level.SEVERE, "Database operation failed.", exception);
                throw new CompletionException(exception);
            }
        }, executor);
    }

    @FunctionalInterface
    private interface SqlRunnable {
        void run() throws SQLException;
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws SQLException;
    }
}
