package eu.tango.scamscreener.lists;

import eu.tango.scamscreener.api.BlacklistAccess;
import eu.tango.scamscreener.api.event.BlacklistEvent;
import eu.tango.scamscreener.api.event.PlayerListChangeType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * In-memory blacklist for explicitly blocked players.
 */
public final class Blacklist implements BlacklistAccess {
    private final Map<UUID, BlacklistEntry> entriesByUuid = new LinkedHashMap<>();
    private final Map<String, BlacklistEntry> entriesByName = new LinkedHashMap<>();
    private final Runnable saveHook;
    private final Consumer<String> nameOnlyEntryHook;

    /**
     * Creates an in-memory blacklist without persistence hooks.
     */
    public Blacklist() {
        this(() -> {
        });
    }

    /**
     * Creates an in-memory blacklist with a persistence hook.
     *
     * @param saveHook callback triggered after mutating changes
     */
    public Blacklist(Runnable saveHook) {
        this(saveHook, playerName -> {
        });
    }

    /**
     * Creates an in-memory blacklist with persistence and name-only entry hooks.
     *
     * @param saveHook callback triggered after mutating changes
     * @param nameOnlyEntryHook callback triggered when an entry was added without a UUID
     */
    public Blacklist(Runnable saveHook, Consumer<String> nameOnlyEntryHook) {
        this.saveHook = saveHook == null ? () -> {
        } : saveHook;
        this.nameOnlyEntryHook = nameOnlyEntryHook == null ? playerName -> {
        } : nameOnlyEntryHook;
    }

    /**
     * Adds or updates a blacklist entry.
     *
     * @param playerUuid the player UUID, if available
     * @param playerName the player name, if available
     * @param score the score associated with the blacklist entry
     * @param reason the reason for the blacklist entry
     * @param source the origin of the blacklist entry
     * @return {@code true} when the entry was stored
     */
    public boolean add(UUID playerUuid, String playerName, int score, String reason, BlacklistSource source) {
        String normalizedName = normalizeName(playerName);
        if (playerUuid == null && normalizedName.isEmpty()) {
            return false;
        }

        Optional<BlacklistEntry> existing = find(playerUuid, playerName);
        existing.ifPresent(this::removeEntry);

        // Keep the identifier that was not given, for example the name when updating by UUID.
        BlacklistEntry entry = new BlacklistEntry(
            playerUuid == null ? existing.map(BlacklistEntry::playerUuid).orElse(null) : playerUuid,
            normalizedName.isEmpty() ? existing.map(BlacklistEntry::playerName).orElse("") : playerName,
            score,
            reason,
            source
        );
        storeEntry(entry);

        saveHook.run();
        PlayerListChangeType changeType = existing.isPresent() ? PlayerListChangeType.UPDATED : PlayerListChangeType.ADDED;
        BlacklistEvent.EVENT.invoker().onBlacklistChanged(changeType, entry);
        if (entry.playerUuid() == null) {
            nameOnlyEntryHook.accept(entry.playerName());
        }
        return true;
    }

    /**
     * Looks up a blacklist entry by UUID.
     *
     * @param playerUuid the player UUID to look up
     * @return the matching blacklist entry, when present
     */
    public Optional<BlacklistEntry> get(UUID playerUuid) {
        if (playerUuid == null) {
            return Optional.empty();
        }

        return Optional.ofNullable(entriesByUuid.get(playerUuid));
    }

    /**
     * Looks up a blacklist entry by player name.
     *
     * @param playerName the player name to look up
     * @return the matching blacklist entry, when present
     */
    public Optional<BlacklistEntry> findByName(String playerName) {
        String normalizedName = normalizeName(playerName);
        if (normalizedName.isEmpty()) {
            return Optional.empty();
        }

        return Optional.ofNullable(entriesByName.get(normalizedName));
    }

    /**
     * Looks up a blacklist entry by UUID or player name.
     *
     * @param playerUuid the player UUID, if available
     * @param playerName the player name, if available
     * @return the matching blacklist entry, when present
     */
    public Optional<BlacklistEntry> find(UUID playerUuid, String playerName) {
        Optional<BlacklistEntry> byUuid = get(playerUuid);
        if (byUuid.isPresent()) {
            return byUuid;
        }

        return findByName(playerName);
    }

    /**
     * Returns every unique blacklist entry.
     *
     * @return the stored blacklist entries in insertion order
     */
    public List<BlacklistEntry> entries() {
        Set<BlacklistEntry> unique = new LinkedHashSet<>();
        unique.addAll(entriesByUuid.values());
        unique.addAll(entriesByName.values());
        return new ArrayList<>(unique);
    }

    /**
     * Returns every unique blacklist entry.
     *
     * @return the stored blacklist entries in insertion order
     */
    public List<BlacklistEntry> allEntries() {
        return entries();
    }

    public boolean contains(UUID playerUuid, String playerName) {
        return find(playerUuid, playerName).isPresent();
    }

    /**
     * Checks whether the blacklist contains the given UUID.
     *
     * @param playerUuid the player UUID to check
     * @return {@code true} when a matching entry exists
     */
    public boolean contains(UUID playerUuid) {
        return get(playerUuid).isPresent();
    }

    /**
     * Checks whether the blacklist contains the given player name.
     *
     * @param playerName the player name to check
     * @return {@code true} when a matching entry exists
     */
    public boolean containsName(String playerName) {
        return findByName(playerName).isPresent();
    }

    public boolean remove(UUID playerUuid, String playerName) {
        Optional<BlacklistEntry> existing = find(playerUuid, playerName);
        if (existing.isEmpty()) {
            return false;
        }

        BlacklistEntry entry = existing.get();
        removeEntry(entry);
        saveHook.run();
        BlacklistEvent.EVENT.invoker().onBlacklistChanged(PlayerListChangeType.REMOVED, entry);
        return true;
    }

    /**
     * Removes a blacklist entry by UUID.
     *
     * @param playerUuid the player UUID to remove
     * @return {@code true} when an entry was removed
     */
    public boolean remove(UUID playerUuid) {
        return remove(playerUuid, null);
    }

    /**
     * Removes a blacklist entry by player name.
     *
     * @param playerName the player name to remove
     * @return {@code true} when an entry was removed
     */
    public boolean removeByName(String playerName) {
        return remove(null, playerName);
    }

    @Override
    public void clear() {
        if (isEmpty()) {
            return;
        }

        entriesByUuid.clear();
        entriesByName.clear();
        saveHook.run();
        BlacklistEvent.EVENT.invoker().onBlacklistChanged(PlayerListChangeType.CLEARED, null);
    }

    @Override
    public boolean isEmpty() {
        return entriesByUuid.isEmpty() && entriesByName.isEmpty();
    }

    /**
     * Replaces the current blacklist contents without triggering persistence.
     *
     * @param entries the entries to load
     */
    public void replaceAll(Iterable<BlacklistEntry> entries) {
        entriesByUuid.clear();
        entriesByName.clear();
        if (entries == null) {
            return;
        }

        for (BlacklistEntry entry : entries) {
            if (entry == null) {
                continue;
            }

            storeEntry(entry);
        }
    }

    private void storeEntry(BlacklistEntry entry) {
        if (entry.playerUuid() != null) {
            removeEntry(entriesByUuid.get(entry.playerUuid()));
            entriesByUuid.put(entry.playerUuid(), entry);
        }

        String normalizedName = normalizeName(entry.playerName());
        if (!normalizedName.isEmpty()) {
            entriesByName.put(normalizedName, entry);
        }
    }

    private void removeEntry(BlacklistEntry entry) {
        if (entry == null) {
            return;
        }

        if (entry.playerUuid() != null) {
            entriesByUuid.remove(entry.playerUuid(), entry);
        }

        String normalizedName = normalizeName(entry.playerName());
        if (!normalizedName.isEmpty() && entriesByName.remove(normalizedName, entry)) {
            // Another player with the same name stays findable.
            for (BlacklistEntry other : entriesByUuid.values()) {
                if (normalizedName.equals(normalizeName(other.playerName()))) {
                    entriesByName.put(normalizedName, other);
                }
            }
        }
    }

    private static String normalizeName(String playerName) {
        if (playerName == null) {
            return "";
        }

        return playerName.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
