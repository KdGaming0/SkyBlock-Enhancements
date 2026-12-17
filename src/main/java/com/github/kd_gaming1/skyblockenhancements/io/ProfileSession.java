package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Owns the active SkyBlock profile identity and coordinates loading/saving all registered
 * {@link ProfileScopedStore} instances.
 *
 * <p>On entering SkyBlock, the last-known profile for the current account is loaded tentatively
 * ({@link State#GUESSED}) so features display immediately without flashing. Writes are held back
 * until the profile UUID is confirmed ({@link State#CONFIRMED}) via Hypixel's {@code Profile ID:}
 * chat message, preventing accidental overwrites if the player switched profiles.
 *
 * <p>Outside SkyBlock (singleplayer or other servers), a per-account {@code default} directory is
 * loaded on demand and immediately confirmed.
 */
public final class ProfileSession {

    public enum State {
        UNKNOWN,
        GUESSED,
        CONFIRMED
    }

    private static final String DEFAULT_PROFILE = "default";

    private static ProfileSession instance;

    private final Path rootDir;
    private final Supplier<String> accountIdSupplier;
    private final List<ProfileScopedStore> stores = new ArrayList<>();
    private final List<Runnable> profileChangeListeners = new ArrayList<>();

    private State state = State.UNKNOWN;
    private String profileId;
    private boolean skyblockMode;

    /** Package-private constructor for unit testing with custom root directory and account ID. */
    ProfileSession(Path rootDir, Supplier<String> accountIdSupplier) {
        this.rootDir = rootDir;
        this.accountIdSupplier = accountIdSupplier;
    }

    public static ProfileSession getInstance() {
        if (instance == null) {
            Path configRoot = FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve(SkyblockEnhancements.MOD_ID);
            instance = new ProfileSession(configRoot, ProfileSession::minecraftAccountId);
        }
        return instance;
    }

    /** Wires Fabric connection, lifecycle, and Hypixel location events to the global session. */
    public static void registerLifecycle() {
        ProfileSession session = getInstance();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(session::onJoin));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                session.onDisconnect());

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> session.onStopping());

        HypixelLocationState.onEnterSkyblock(session::onEnterSkyblock);
        HypixelLocationState.onLeaveSkyblock(session::onLeaveSkyblock);
    }

    public void register(ProfileScopedStore... toRegister) {
        stores.addAll(List.of(toRegister));
    }

    public void onProfileChanged(Runnable listener) {
        profileChangeListeners.add(listener);
    }

    public State state() {
        return state;
    }

    public boolean isConfirmed() {
        return state == State.CONFIRMED;
    }

    public boolean isLoaded() {
        return profileId != null;
    }

    public Optional<String> currentProfileId() {
        return Optional.ofNullable(profileId);
    }

    /** Resets session state on joining a world/server. */
    public void onJoin() {
        resetSession();
    }

    /**
     * Called when the player enters SkyBlock. Tentatively loads the last-known profile for this
     * account ({@link State#GUESSED}) so data is visible right away.
     */
    public void onEnterSkyblock() {
        if (skyblockMode && profileId != null) {
            return;
        }
        saveIfConfirmed();
        unloadAll();
        skyblockMode = true;
        profileId = null;
        state = State.UNKNOWN;

        Optional<String> lastProfile = readLastProfilePointer();
        if (lastProfile.isPresent()) {
            profileId = lastProfile.get();
            state = State.GUESSED;
            reloadAll();
            fireProfileChanged();
        }
    }

    /** Called when the player leaves SkyBlock without disconnecting (e.g. {@code /lobby}). */
    public void onLeaveSkyblock() {
        if (!skyblockMode) {
            return;
        }
        resetSession();
        fireProfileChanged();
    }

    /**
     * Ensures the per-account {@code default} store is loaded when playing outside SkyBlock
     * (singleplayer or non-SkyBlock servers). No-op when already in SkyBlock mode.
     */
    public void ensureOffSkyblockLoaded() {
        if (skyblockMode || profileId != null) {
            return;
        }
        profileId = DEFAULT_PROFILE;
        state = State.CONFIRMED;
        reloadAll();
    }

    /**
     * Called when Hypixel reports the active SkyBlock profile UUID in chat.
     */
    public void onProfileSeen(String id) {
        if (!AtomicFiles.isSafePathSegment(id)) {
            return;
        }
        skyblockMode = true;

        if (id.equals(profileId)) {
            if (state != State.CONFIRMED) {
                state = State.CONFIRMED;
                SkyblockEnhancements.LOGGER.debug("SkyBlock profile {} confirmed", id);
                saveAll();
            }
            return;
        }

        // Switching to a different profile: flush the old one only if it was confirmed.
        saveIfConfirmed();

        SkyblockEnhancements.LOGGER.debug("SkyBlock profile switched from {} to {}", profileId, id);
        profileId = id;
        state = State.CONFIRMED;
        writeLastProfilePointer(id);
        reloadAll();
        fireProfileChanged();
    }

    /** Saves all dirty stores if the current profile is confirmed. */
    public void saveAll() {
        if (state != State.CONFIRMED || profileId == null) {
            return;
        }
        Path dir = profileDir();
        for (ProfileScopedStore store : stores) {
            store.save(dir);
        }
    }

    public void onDisconnect() {
        resetSession();
    }

    public void onStopping() {
        saveIfConfirmed();
        AtomicFiles.awaitWrites();
    }

    // ── Internals ───────────────────────────────────────────────────────────────

    private void resetSession() {
        saveIfConfirmed();
        unloadAll();
        state = State.UNKNOWN;
        profileId = null;
        skyblockMode = false;
    }

    private void saveIfConfirmed() {
        if (state == State.CONFIRMED && profileId != null) {
            saveAll();
        }
    }

    private void reloadAll() {
        AtomicFiles.awaitWrites();
        Path dir = profileDir();
        for (ProfileScopedStore store : stores) {
            store.load(dir);
        }
    }

    private void unloadAll() {
        for (ProfileScopedStore store : stores) {
            store.unload();
        }
    }

    private void fireProfileChanged() {
        for (Runnable listener : profileChangeListeners) {
            listener.run();
        }
    }

    private Path profileDir() {
        String folder = AtomicFiles.isSafePathSegment(profileId) ? profileId : DEFAULT_PROFILE;
        Path base = rootDir.resolve("profiles").normalize();
        Path resolved = base.resolve(accountId()).resolve(folder).normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalStateException("Resolved profile directory escapes profiles root: " + resolved);
        }
        return resolved;
    }

    private Path pointerFile() {
        Path base = rootDir.resolve("accounts").normalize();
        Path resolved = base.resolve(accountId()).resolve("last_profile.txt").normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalStateException("Resolved pointer path escapes accounts root: " + resolved);
        }
        return resolved;
    }

    private Optional<String> readLastProfilePointer() {
        Path file = pointerFile();
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            String text = Files.readString(file).strip();
            return AtomicFiles.isSafePathSegment(text) ? Optional.of(text) : Optional.empty();
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.error("Failed to read last profile pointer", e);
            return Optional.empty();
        }
    }

    private void writeLastProfilePointer(String id) {
        AtomicFiles.writeStringAsync(pointerFile(), id);
    }

    private String accountId() {
        String id = accountIdSupplier.get();
        return AtomicFiles.isSafePathSegment(id) ? id : "unknown";
    }

    private static String minecraftAccountId() {
        var user = Minecraft.getInstance().getUser();
        return (user != null) ? user.getProfileId().toString() : "unknown";
    }
}
