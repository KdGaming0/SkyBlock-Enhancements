package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotStore;
import com.github.kd_gaming1.skyblockenhancements.io.FileProblems.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileSessionTest {

    @Test
    void holdsWritesWhileGuessedAndFlushesOnConfirm(@TempDir Path root) {
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1");
        session.register(store);

        // First session: confirm profile A and save a lock.
        session.onEnterSkyblock();
        session.onProfileSeen("profile-a");
        assertEquals(ProfileSession.State.CONFIRMED, session.state());
        store.toggleLock(3);
        session.saveAll();
        AtomicFiles.awaitWrites();

        // Reconnect: entering SkyBlock guesses profile A and loads its lock immediately.
        session.onDisconnect();
        session.onEnterSkyblock();
        assertEquals(ProfileSession.State.GUESSED, session.state());
        assertTrue(store.isLocked(3));

        // Mutate while guessed, then discover we're actually on profile B:
        // profile A must NOT be overwritten with the unconfirmed mutation!
        store.toggleLock(4);
        session.saveAll(); // ignored while GUESSED
        session.onProfileSeen("profile-b");
        AtomicFiles.awaitWrites();

        assertEquals(ProfileSession.State.CONFIRMED, session.state());
        assertFalse(store.isLocked(3));
        assertFalse(store.isLocked(4));

        // Switch back to profile A and verify slot 4 was never saved to it.
        session.onProfileSeen("profile-a");
        assertTrue(store.isLocked(3));
        assertFalse(store.isLocked(4));

        // Switching profiles writes in the background; finish before @TempDir is deleted.
        AtomicFiles.awaitWrites();
    }

    @Test
    void offSkyblockUsesDefaultProfile(@TempDir Path root) {
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1");
        session.register(store);

        session.ensureOffSkyblockLoaded();
        assertEquals(ProfileSession.State.CONFIRMED, session.state());
        store.toggleLock(1);
        session.saveAll();
        AtomicFiles.awaitWrites();

        session.onDisconnect();
        session.ensureOffSkyblockLoaded();
        assertTrue(store.isLocked(1));
    }

    @Test
    void leavingSkyblockUnloadsSkyblockProfileAndRejectsUnsafeIds(@TempDir Path root) {
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1");
        session.register(store);

        session.onEnterSkyblock();
        session.onProfileSeen("../escape");
        assertFalse(session.isLoaded());

        session.onProfileSeen("profile-a");
        store.toggleLock(2);
        session.saveAll();
        AtomicFiles.awaitWrites();
        assertTrue(store.isLocked(2));

        session.onLeaveSkyblock();
        assertEquals(ProfileSession.State.UNKNOWN, session.state());
        assertFalse(session.isLoaded());
        assertFalse(store.isLocked(2));

        assertEquals(
                "12345678-1234-1234-1234-123456789abc",
                ProfileIdRequester.extractProfileId("profile id: 12345678-1234-1234-1234-123456789abc"));
        assertNull(
                ProfileIdRequester.extractProfileId("[mvp+] player: profile id: 12345678-1234-1234-1234-123456789abc"));
        assertNull(
                ProfileIdRequester.extractProfileId("profile id: ------------------------------------"));
    }

    @Test
    void isLoadingUntilTheStoresAreRead(@TempDir Path root) {
        Queue<Runnable> tasks = new ArrayDeque<>();
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1", tasks::add, tasks::add);
        session.register(store);
        assertFalse(session.isLoading());

        // Without a last profile there is nothing to wait for.
        session.onEnterSkyblock();
        assertTrue(session.isLoading());
        runAll(tasks);
        assertFalse(session.isLoading());
        assertFalse(session.isLoaded());

        session.onProfileSeen("profile-a");
        assertTrue(session.isLoading());
        assertFalse(store.isLoaded());
        tasks.remove().run();
        assertTrue(session.isLoading());

        // A result that is outdated by now does not end the next load.
        session.onProfileSeen("profile-b");
        tasks.remove().run();
        assertTrue(session.isLoading());
        assertFalse(store.isLoaded());
        runAll(tasks);
        assertFalse(session.isLoading());
        assertTrue(store.isLoaded());

        session.onProfileSeen("profile-a");
        session.onDisconnect();
        assertFalse(session.isLoading());
        AtomicFiles.awaitWrites();
    }

    @Test
    void tellsWhichStoresCouldNotBeLoaded(@TempDir Path root) throws IOException {
        // Exists, but reading it fails.
        Path file = Files.createDirectories(root.resolve("profiles/acct-1/profile-a/slot_locks.json"));
        FileProblems.Report failed =
                new FileProblems.Report(Problem.NOT_LOADED, "skyblock_enhancements.file.slot_locks", file);
        FileProblems.takeAll();
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1");
        session.register(store);

        session.onEnterSkyblock();
        assertEquals(List.of(), FileProblems.takeAll()); // Without a profile there is nothing to load yet.
        session.onProfileSeen("profile-a");
        assertEquals(List.of(failed), FileProblems.takeAll());
        assertTrue(store.hasLoadFailed());
        // The profile is known, so nobody has to wait for it.
        assertTrue(session.isLoaded());
        assertFalse(session.isLoading());

        // Rejoining guesses the same profile and tries again.
        AtomicFiles.awaitWrites();
        session.onDisconnect();
        assertFalse(store.hasLoadFailed());
        session.onEnterSkyblock();
        assertEquals(List.of(failed), FileProblems.takeAll());

        Files.delete(file);
        session.onDisconnect();
        session.onEnterSkyblock();
        assertEquals(List.of(), FileProblems.takeAll());
        assertTrue(store.isLoaded());
        assertFalse(store.hasLoadFailed());
        AtomicFiles.awaitWrites();
    }

    @Test
    void tellsAboutADamagedStoreOnce(@TempDir Path root) throws IOException {
        Path file = Files.createDirectories(root.resolve("profiles/acct-1/profile-a")).resolve("slot_locks.json");
        Files.writeString(file, "corrupt{{{");
        FileProblems.takeAll();
        SlotStore store = new SlotStore();
        ProfileSession session = new ProfileSession(root, () -> "acct-1");
        session.register(store);

        session.onEnterSkyblock();
        session.onProfileSeen("profile-a");
        assertTrue(store.isLoaded());
        assertEquals(
                List.of(new FileProblems.Report(
                        Problem.MOVED_ASIDE, "skyblock_enhancements.file.slot_locks", file)),
                FileProblems.takeAll());

        AtomicFiles.awaitWrites();
        session.onDisconnect();
        session.onEnterSkyblock();
        assertEquals(List.of(), FileProblems.takeAll());
        AtomicFiles.awaitWrites();
    }

    private static void runAll(Queue<Runnable> tasks) {
        while (!tasks.isEmpty()) {
            tasks.remove().run();
        }
    }
}
