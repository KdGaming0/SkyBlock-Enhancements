package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Owns the active SkyBlock profile identity and coordinates loading/saving all registered
 * {@link ProfileScopedStore} instances.
 *
 * <p>Disk reads are scheduled onto {@link AtomicFiles#executeAsync(Runnable)} (the same FIFO
 * single-threaded executor used for writes) and applied back on the client thread, so profile
 * transitions never block the render thread waiting on disk I/O.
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
    private final Executor ioExecutor;
    private final Executor clientExecutor;
    private final List<ProfileScopedStore> stores = new ArrayList<>();
    private final List<Runnable> profileChangeListeners = new ArrayList<>();
    private final List<Consumer<ProfileScopedStore>> loadFailureListeners = new ArrayList<>();

    private State state = State.UNKNOWN;
    private String profileId;
    private boolean skyblockMode;
    private long sessionEpoch;
    private boolean loading;

    /** Package-private constructor for unit testing (synchronous I/O & callbacks). */
    ProfileSession(Path rootDir, Supplier<String> accountIdSupplier) {
        this(rootDir, accountIdSupplier, Runnable::run, Runnable::run);
    }

    ProfileSession(
            Path rootDir,
            Supplier<String> accountIdSupplier,
            Executor ioExecutor,
            Executor clientExecutor) {
        this.rootDir = rootDir;
        this.accountIdSupplier = accountIdSupplier;
        this.ioExecutor = ioExecutor;
        this.clientExecutor = clientExecutor;
    }

    public static ProfileSession getInstance() {
        if (instance == null) {
            Path configRoot = FabricLoader.getInstance()
                    .getConfigDir()
                    .resolve(SkyblockEnhancements.MOD_ID);
            instance = new ProfileSession(
                    configRoot,
                    ProfileSession::minecraftAccountId,
                    AtomicFiles::executeAsync,
                    task -> Minecraft.getInstance().execute(task));
        }
        return instance;
    }

    /** Wires Fabric connection, lifecycle, and Hypixel location events to the global session. */
    public static void registerLifecycle() {
        ProfileSession session = getInstance();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(session::onJoin));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(session::onDisconnect));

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

    /** {@code listener} gets every store with a file that could not be loaded, on the client thread. */
    public void onLoadFailed(Consumer<ProfileScopedStore> listener) {
        loadFailureListeners.add(listener);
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

    /** Whether a profile is being read from disk, so that the stores are empty but may not stay so. */
    public boolean isLoading() {
        return loading;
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
     * account ({@link State#GUESSED}) off-thread so data appears without blocking the render thread.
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

        String acct = accountId();
        Path pointer = pointerFile(acct);
        List<ProfileScopedStore> storeSnapshot = List.copyOf(stores);

        loadAsync(() -> {
            Optional<String> lastProfile = readLastProfilePointer(pointer);
            if (lastProfile.isEmpty()) {
                return () -> {};
            }
            String guessedId = lastProfile.get();
            Path dir = profileDir(acct, guessedId);
            List<ProfileScopedStore.DiskSnapshot> snapshots = readStores(storeSnapshot, dir);
            return () -> {
                profileId = guessedId;
                state = State.GUESSED;
                applyStores(storeSnapshot, snapshots);
                fireProfileChanged();
            };
        });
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
        reloadAllAsync();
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
        reloadAllAsync();
        fireProfileChanged();
    }

    /** Saves all dirty stores if the current profile is confirmed. */
    public void saveAll() {
        if (state != State.CONFIRMED || profileId == null) {
            return;
        }
        Path dir = profileDir(accountId(), profileId);
        for (int i = 0, size = stores.size(); i < size; i++) {
            stores.get(i).save(dir);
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
        sessionEpoch++;
        loading = false;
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

    private void reloadAllAsync() {
        // Unload immediately so callers don't observe the previous profile's data while loading.
        unloadAll();
        Path dir = profileDir(accountId(), profileId);
        List<ProfileScopedStore> storeSnapshot = List.copyOf(stores);
        loadAsync(() -> {
            List<ProfileScopedStore.DiskSnapshot> snapshots = readStores(storeSnapshot, dir);
            return () -> applyStores(storeSnapshot, snapshots);
        });
    }

    /**
     * Runs {@code read} on the I/O thread and what it returns on the client thread, unless another
     * load or a reset came in between. {@link #isLoading} always ends, even if reading fails.
     */
    private void loadAsync(Supplier<Runnable> read) {
        long epoch = ++sessionEpoch;
        loading = true;
        ioExecutor.execute(() -> {
            Runnable apply;
            try {
                apply = read.get();
            } catch (RuntimeException e) {
                SkyblockEnhancements.LOGGER.error("Failed to load the profile data", e);
                apply = () -> {};
            }
            Runnable result = apply;
            clientExecutor.execute(() -> {
                if (epoch == sessionEpoch) {
                    loading = false;
                    result.run();
                }
            });
        });
    }

    private static List<ProfileScopedStore.DiskSnapshot> readStores(
            List<ProfileScopedStore> storeList, Path dir) {
        List<ProfileScopedStore.DiskSnapshot> snapshots = new ArrayList<>(storeList.size());
        for (int i = 0, size = storeList.size(); i < size; i++) {
            snapshots.add(storeList.get(i).readFromDisk(dir));
        }
        return snapshots;
    }

    private void applyStores(
            List<ProfileScopedStore> storeList,
            List<ProfileScopedStore.DiskSnapshot> snapshots) {
        for (int i = 0, size = storeList.size(); i < size; i++) {
            ProfileScopedStore store = storeList.get(i);
            store.applySnapshot(snapshots.get(i));
            if (store.hasLoadFailed()) {
                loadFailureListeners.forEach(listener -> listener.accept(store));
            }
        }
    }

    private void unloadAll() {
        for (int i = 0, size = stores.size(); i < size; i++) {
            stores.get(i).unload();
        }
    }

    private void fireProfileChanged() {
        for (int i = 0, size = profileChangeListeners.size(); i < size; i++) {
            profileChangeListeners.get(i).run();
        }
    }

    private Path profileDir(String acct, String id) {
        String folder = AtomicFiles.isSafePathSegment(id) ? id : DEFAULT_PROFILE;
        Path base = rootDir.resolve("profiles").normalize();
        Path resolved = base.resolve(acct).resolve(folder).normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalStateException("Resolved profile directory escapes profiles root: " + resolved);
        }
        return resolved;
    }

    private Path pointerFile(String acct) {
        Path base = rootDir.resolve("accounts").normalize();
        Path resolved = base.resolve(acct).resolve("last_profile.txt").normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalStateException("Resolved pointer path escapes accounts root: " + resolved);
        }
        return resolved;
    }

    private static Optional<String> readLastProfilePointer(Path file) {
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
        AtomicFiles.writeStringAsync(pointerFile(accountId()), id);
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
