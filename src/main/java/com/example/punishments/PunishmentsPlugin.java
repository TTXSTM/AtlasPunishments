package com.example.punishments;

import com.example.punishments.command.HistoryCommand;
import com.example.punishments.command.KickCommand;
import com.example.punishments.command.PunishmentCommand;
import com.example.punishments.command.RevokeCommand;
import com.example.punishments.config.ConfigManager;
import com.example.punishments.gui.HistoryMenu;
import com.example.punishments.listener.ChatMuteListener;
import com.example.punishments.listener.HistoryMenuListener;
import com.example.punishments.listener.PlayerConnectionListener;
import com.example.punishments.model.PunishmentType;
import com.example.punishments.service.MessageService;
import com.example.punishments.service.PlayerLookupService;
import com.example.punishments.service.PunishmentService;
import com.example.punishments.storage.PunishmentRepository;
import com.example.punishments.storage.StorageFactory;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class PunishmentsPlugin extends JavaPlugin {
    private volatile boolean storageReady;
    private ExecutorService databaseExecutor;
    private PunishmentRepository repository;
    private ConfigManager configManager;
    private MessageService messageService;
    private PunishmentService punishmentService;
    private PlayerLookupService playerLookupService;
    private HistoryMenu historyMenu;
    private BukkitTask cleanupTask;

    @Override
    public void onEnable() {
        this.configManager = new ConfigManager(this);
        configManager.load();

        int executorThreads = Math.max(2, configManager.mainConfig().getInt("settings.database-executor-threads", 4));
        this.databaseExecutor = Executors.newFixedThreadPool(
                executorThreads,
                Thread.ofPlatform().name("AtlasPunishments-DB-", 0).factory()
        );

        this.repository = StorageFactory.create(configManager, getDataFolder(), databaseExecutor, getLogger());
        this.messageService = new MessageService(configManager);
        this.punishmentService = new PunishmentService(
                this,
                repository,
                configManager.mainConfig().getLong("settings.chat-cache-ttl-seconds", 3L) * 1_000L,
                getLogger()
        );
        this.playerLookupService = new PlayerLookupService(this, repository);
        this.historyMenu = new HistoryMenu(configManager.parsedMenuConfig(), messageService);

        registerCommands();
        registerListeners();

        getLogger().info("Initializing punishment storage backend asynchronously...");
        repository.initializeSchemaIfNeeded().whenComplete((ignored, throwable) -> runSync(() -> {
            if (throwable != null) {
                getLogger().log(Level.SEVERE, "Failed to initialize punishment storage.", throwable);
                Bukkit.getPluginManager().disablePlugin(this);
                return;
            }

            storageReady = true;
            getLogger().info("Storage backend initialized successfully: " + repository.storageName());
            startCleanupTask();
        }));
    }

    @Override
    public void onDisable() {
        storageReady = false;

        if (cleanupTask != null) {
            cleanupTask.cancel();
            cleanupTask = null;
        }

        if (punishmentService != null) {
            punishmentService.clearCaches();
        }

        if (repository != null) {
            repository.close();
            repository = null;
        }

        if (databaseExecutor != null) {
            databaseExecutor.shutdown();
            try {
                if (!databaseExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                    databaseExecutor.shutdownNow();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                databaseExecutor.shutdownNow();
            }
            databaseExecutor = null;
        }
    }

    public boolean isStorageReady() {
        return storageReady;
    }

    public void runSync(Runnable runnable) {
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
            return;
        }
        Bukkit.getScheduler().runTask(this, runnable);
    }

    private void registerCommands() {
        registerCommand("ban", new PunishmentCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.ban", PunishmentType.BAN, "usage-ban", "ban-success", false
        ));
        registerCommand("tempban", new PunishmentCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.tempban", PunishmentType.TEMPBAN, "usage-tempban", "tempban-success", true
        ));
        registerCommand("mute", new PunishmentCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.mute", PunishmentType.MUTE, "usage-mute", "mute-success", false
        ));
        registerCommand("tempmute", new PunishmentCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.tempmute", PunishmentType.TEMPMUTE, "usage-tempmute", "tempmute-success", true
        ));
        registerCommand("ipban", new PunishmentCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.ipban", PunishmentType.IPBAN, "usage-ipban", "ipban-success", false
        ));
        registerCommand("kick", new KickCommand(this, messageService, playerLookupService, punishmentService));
        registerCommand("unban", new RevokeCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.unban",
                List.of(PunishmentType.BAN, PunishmentType.TEMPBAN, PunishmentType.IPBAN),
                "usage-unban",
                "unban-success",
                "not-banned"
        ));
        registerCommand("unmute", new RevokeCommand(
                this, messageService, playerLookupService, punishmentService,
                "atlaspunishments.unmute",
                List.of(PunishmentType.MUTE, PunishmentType.TEMPMUTE),
                "usage-unmute",
                "unmute-success",
                "not-muted"
        ));
        registerCommand("history", new HistoryCommand(
                this, messageService, playerLookupService, punishmentService, historyMenu
        ));
    }

    private void registerListeners() {
        var pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new PlayerConnectionListener(this, punishmentService, messageService), this);
        pluginManager.registerEvents(new ChatMuteListener(this, punishmentService, messageService), this);
        pluginManager.registerEvents(new HistoryMenuListener(historyMenu), this);
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {
        PluginCommand command = Objects.requireNonNull(getCommand(name), "Missing command registration for " + name);
        command.setExecutor(executor);
    }

    private void startCleanupTask() {
        long intervalSeconds = Math.max(60L, configManager.mainConfig().getLong("settings.cleanup-interval-seconds", 300L));
        long intervalTicks = intervalSeconds * 20L;
        cleanupTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () ->
                punishmentService.cleanupExpiredPunishments().whenComplete((updated, throwable) -> {
                    if (throwable != null) {
                        getLogger().log(Level.SEVERE, "Failed to clean up expired punishments.", throwable);
                        return;
                    }
                    if (updated != null && updated > 0) {
                        getLogger().info("Marked " + updated + " expired punishments as inactive.");
                    }
                }), intervalTicks, intervalTicks);
        getLogger().info("Scheduled punishment cleanup every " + intervalSeconds + " seconds.");
    }
}
