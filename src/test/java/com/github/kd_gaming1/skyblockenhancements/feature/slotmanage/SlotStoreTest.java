package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlotStoreTest {

    @Test
    void roundTripsLocksAndBindings(@TempDir Path dir) {
        SlotStore writer = new SlotStore();
        writer.load(dir);
        assertTrue(writer.isLoaded());

        assertTrue(writer.toggleLock(0));
        assertTrue(writer.toggleLock(12));
        assertFalse(writer.toggleLock(12));
        writer.setBind(18, 2);
        writer.setBind(27, 5);
        assertTrue(writer.isDirty());

        writer.save(dir);
        AtomicFiles.awaitWrites();
        assertFalse(writer.isDirty());

        SlotStore reader = new SlotStore();
        reader.load(dir);
        assertTrue(reader.isLocked(0));
        assertFalse(reader.isLocked(12));
        assertEquals(2, reader.getBinding(18));
        assertEquals(5, reader.getBinding(27));
        assertEquals(18, reader.getSourceBoundToHotbar(2));
        assertNull(reader.getSourceBoundToHotbar(7));
    }

    @Test
    void allowsManyInventorySlotsPerHotbarSlotAndUnbindsFromEitherEnd(@TempDir Path dir) {
        SlotStore store = new SlotStore();
        store.load(dir);

        store.setBind(18, 2);
        store.setBind(20, 2); // multiple inventory slots may share hotbar slot 2
        assertEquals(2, store.getBinding(18));
        assertEquals(2, store.getBinding(20));
        assertEquals(18, store.getSourceBoundToHotbar(2)); // deterministic lowest source

        // Unbind a single inventory source leaves the other intact
        assertTrue(store.unbindAny(18));
        assertNull(store.getBinding(18));
        assertEquals(2, store.getBinding(20));
        assertEquals(20, store.getSourceBoundToHotbar(2));

        // Unbind by hotbar slot clears all remaining binds to that hotbar slot
        assertTrue(store.unbindAny(2));
        assertNull(store.getBinding(20));
        assertNull(store.getSourceBoundToHotbar(2));
        assertFalse(store.unbindAny(2));
    }

    @Test
    void quarantinesCorruptFileAndStartsFresh(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("slot_locks.json");
        Files.writeString(file, "corrupt{{{");

        SlotStore store = new SlotStore();
        store.load(dir);

        assertTrue(store.isLoaded());
        assertFalse(store.isLocked(0));
        assertTrue(store.bindings().isEmpty());
        assertTrue(Files.exists(dir.resolve("slot_locks.json.corrupt")));
    }

    @Test
    void corruptFileIsNeverOverwrittenWhileItCannotBeMovedAside(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("slot_locks.json");
        Files.writeString(file, "corrupt{{{");
        // A folder with something in it cannot be replaced.
        Path blocker = Files.createDirectories(dir.resolve("slot_locks.json.corrupt/blocker"));

        SlotStore store = new SlotStore();
        store.load(dir);
        assertFalse(store.isLoaded());
        assertTrue(store.hasLoadFailed());
        store.toggleLock(0);
        store.save(dir);
        AtomicFiles.awaitWrites();
        assertEquals("corrupt{{{", Files.readString(file));

        Files.delete(blocker);
        store.load(dir);
        assertTrue(store.isLoaded());
        assertEquals("corrupt{{{", Files.readString(dir.resolve("slot_locks.json.corrupt")));
    }

    @Test
    void unreadableFileIsLeftAloneUntilItLoads(@TempDir Path dir) throws IOException {
        Path file = Files.createDirectory(dir.resolve("slot_locks.json")); // Exists, but reading it fails.

        SlotStore store = new SlotStore();
        store.load(dir);
        assertFalse(store.isLoaded());
        assertTrue(store.hasLoadFailed());
        assertTrue(Files.isDirectory(file));
        assertFalse(Files.exists(dir.resolve("slot_locks.json.corrupt")));

        Files.delete(file);
        store.load(dir);
        assertTrue(store.isLoaded());
        assertFalse(store.hasLoadFailed());
    }

    @Test
    void fileThatCannotBeUnderstoodCountsAsFailed(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("slot_locks.json"), "{\"version\": \"new\"}");

        SlotStore store = new SlotStore();
        assertFalse(store.hasLoadFailed());
        store.load(dir);
        assertFalse(store.isLoaded());
        assertTrue(store.hasLoadFailed());

        store.unload();
        assertFalse(store.hasLoadFailed());
    }

    @Test
    void ignoresMalformedBindArrayWithoutDisablingStore(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("slot_locks.json"), """
                {
                  "version": 1,
                  "locked": [2],
                  "binds": { "18": [], "19": [1, 2], "20": 3 }
                }
                """);

        SlotStore store = new SlotStore();
        store.load(dir);

        assertTrue(store.isLoaded());
        assertTrue(store.isLocked(2));
        assertNull(store.getBinding(18));
        assertNull(store.getBinding(19));
        assertEquals(3, store.getBinding(20));
    }
}
