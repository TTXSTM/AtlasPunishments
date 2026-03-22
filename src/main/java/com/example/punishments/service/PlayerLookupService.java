package com.example.punishments.service;

import com.example.punishments.model.PlayerProfile;
import com.example.punishments.model.ResolveResult;
import com.example.punishments.model.ResolvedPlayerTarget;
import com.example.punishments.storage.PunishmentRepository;
import com.example.punishments.util.NetworkUtil;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class PlayerLookupService {
    private final JavaPlugin plugin;
    private final PunishmentRepository repository;

    public PlayerLookupService(JavaPlugin plugin, PunishmentRepository repository) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public CompletableFuture<ResolveResult> resolvePunishmentTarget(String input) {
        ResolveResult local = resolveLocal(input, false);
        if (local.status() == ResolveResult.Status.FOUND) {
            return enrich(local.target().orElseThrow());
        }

        UUID uuid = parseUuid(input);
        if (uuid != null) {
            return repository.findProfileByUuid(uuid)
                    .thenApply(optional -> optional
                            .<ResolveResult>map(this::fromProfile)
                            .orElse(ResolveResult.neverJoined()));
        }

        return repository.findProfileByName(input)
                .thenApply(optional -> optional
                        .<ResolveResult>map(this::fromProfile)
                        .orElse(ResolveResult.neverJoined()));
    }

    public ResolveResult resolveOnlineTarget(String input) {
        return resolveLocal(input, true);
    }

    private ResolveResult resolveLocal(String input, boolean onlineOnly) {
        Player onlinePlayer = plugin.getServer().getPlayerExact(input);
        if (onlinePlayer == null) {
            onlinePlayer = plugin.getServer().getOnlinePlayers().stream()
                    .filter(player -> player.getName().equalsIgnoreCase(input))
                    .findFirst()
                    .orElse(null);
        }

        if (onlinePlayer != null) {
            return ResolveResult.found(new ResolvedPlayerTarget(
                    onlinePlayer.getUniqueId(),
                    onlinePlayer.getName(),
                    NetworkUtil.toIpString(onlinePlayer.getAddress() == null ? null : onlinePlayer.getAddress().getAddress()),
                    true
            ));
        }

        if (onlineOnly) {
            return ResolveResult.notOnline();
        }

        UUID uuid = parseUuid(input);
        if (uuid != null) {
            OfflinePlayer offlinePlayer = plugin.getServer().getOfflinePlayer(uuid);
            if (offlinePlayer.hasPlayedBefore()) {
                return ResolveResult.found(new ResolvedPlayerTarget(
                        offlinePlayer.getUniqueId(),
                        Optional.ofNullable(offlinePlayer.getName()).orElse(uuid.toString()),
                        null,
                        false
                ));
            }
        }

        OfflinePlayer cached = findCachedOfflinePlayer(input);
        if (cached != null && (cached.isOnline() || cached.hasPlayedBefore())) {
            return ResolveResult.found(new ResolvedPlayerTarget(
                    cached.getUniqueId(),
                    Optional.ofNullable(cached.getName()).orElse(input),
                    null,
                    false
            ));
        }

        return ResolveResult.neverJoined();
    }

    private CompletableFuture<ResolveResult> enrich(ResolvedPlayerTarget target) {
        if (target.lastKnownIp() != null && !target.lastKnownIp().isBlank()) {
            return CompletableFuture.completedFuture(ResolveResult.found(target));
        }

        return repository.findProfileByUuid(target.uuid())
                .thenApply(optional -> optional
                        .map(profile -> ResolveResult.found(new ResolvedPlayerTarget(
                                target.uuid(),
                                profile.lastKnownName(),
                                profile.lastKnownIp(),
                                target.online()
                        )))
                        .orElse(ResolveResult.found(target)));
    }

    private ResolveResult fromProfile(PlayerProfile profile) {
        return ResolveResult.found(new ResolvedPlayerTarget(
                profile.uuid(),
                profile.lastKnownName(),
                profile.lastKnownIp(),
                false
        ));
    }

    private UUID parseUuid(String input) {
        try {
            return UUID.fromString(input);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private OfflinePlayer findCachedOfflinePlayer(String input) {
        for (OfflinePlayer offlinePlayer : plugin.getServer().getOfflinePlayers()) {
            if (offlinePlayer.getName() != null && offlinePlayer.getName().equalsIgnoreCase(input)) {
                return offlinePlayer;
            }
        }
        return null;
    }
}
