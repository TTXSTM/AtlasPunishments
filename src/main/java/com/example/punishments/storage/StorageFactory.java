package com.example.punishments.storage;

import com.example.punishments.config.ConfigManager;
import com.example.punishments.storage.mongo.MongoPunishmentRepository;
import com.example.punishments.storage.sql.SqlDialect;
import com.example.punishments.storage.sql.SqlPunishmentRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.logging.Logger;

public final class StorageFactory {
    private StorageFactory() {
    }

    public static PunishmentRepository create(
            ConfigManager configManager,
            File dataFolder,
            ExecutorService executor,
            Logger logger
    ) {
        Objects.requireNonNull(configManager, "configManager");
        Objects.requireNonNull(dataFolder, "dataFolder");
        Objects.requireNonNull(executor, "executor");
        Objects.requireNonNull(logger, "logger");

        FileConfiguration config = configManager.mainConfig();
        StorageType type = StorageType.fromConfig(config.getString("storage.type", "sqlite"));
        logger.info("Selected storage backend: " + type.name());

        return switch (type) {
            case MONGODB -> createMongo(config, executor, logger);
            case MYSQL -> createMySql(config, executor, logger);
            case SQLITE -> createSqlite(config, dataFolder, executor, logger);
        };
    }

    private static PunishmentRepository createMongo(FileConfiguration config, ExecutorService executor, Logger logger) {
        String uri = config.getString("storage.mongodb.uri", "mongodb://localhost:27017");
        String database = config.getString("storage.mongodb.database", "atlaspunishments");
        String collection = config.getString("storage.mongodb.collection", "punishments");
        return new MongoPunishmentRepository(uri, database, collection, executor, logger);
    }

    private static PunishmentRepository createMySql(FileConfiguration config, ExecutorService executor, Logger logger) {
        String host = config.getString("storage.mysql.host", "127.0.0.1");
        int port = config.getInt("storage.mysql.port", 3306);
        String database = config.getString("storage.mysql.database", "atlaspunishments");
        String username = config.getString("storage.mysql.username", "root");
        String password = config.getString("storage.mysql.password", "");

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl("jdbc:mysql://" + host + ':' + port + '/' + database + "?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8");
        hikari.setUsername(username);
        hikari.setPassword(password);
        hikari.setDriverClassName("com.mysql.cj.jdbc.Driver");
        hikari.setPoolName("AtlasPunishments-MySQL");
        applyPoolSettings(hikari, config.getConfigurationSection("storage.mysql.pool"));

        return new SqlPunishmentRepository(new HikariDataSource(hikari), SqlDialect.MYSQL, executor, logger);
    }

    private static PunishmentRepository createSqlite(
            FileConfiguration config,
            File dataFolder,
            ExecutorService executor,
            Logger logger
    ) {
        String configuredFile = config.getString("storage.sqlite.file", "atlaspunishments.db");
        File databaseFile = new File(configuredFile);
        if (!databaseFile.isAbsolute()) {
            databaseFile = new File(dataFolder, configuredFile);
        }

        File parent = databaseFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        hikari.setDriverClassName("org.sqlite.JDBC");
        hikari.setPoolName("AtlasPunishments-SQLite");
        hikari.setConnectionTestQuery("SELECT 1");
        applyPoolSettings(hikari, config.getConfigurationSection("storage.sqlite.pool"));

        return new SqlPunishmentRepository(new HikariDataSource(hikari), SqlDialect.SQLITE, executor, logger);
    }

    private static void applyPoolSettings(HikariConfig hikari, ConfigurationSection section) {
        if (section == null) {
            return;
        }
        hikari.setMaximumPoolSize(section.getInt("maximum-pool-size", 10));
        hikari.setMinimumIdle(section.getInt("minimum-idle", 2));
        hikari.setConnectionTimeout(section.getLong("connection-timeout-ms", 10_000L));
        hikari.setIdleTimeout(section.getLong("idle-timeout-ms", 600_000L));
        hikari.setMaxLifetime(section.getLong("max-lifetime-ms", 1_800_000L));
    }
}
