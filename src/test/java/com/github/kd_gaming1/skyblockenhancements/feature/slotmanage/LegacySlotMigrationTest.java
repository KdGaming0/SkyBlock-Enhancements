package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacySlotMigrationTest {

    @Test
    void migratesNestedAndBareArrayBucketsAndProfileCache(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("slot_locks.json"), """
                {
                  "buckets": {
                    "acct-1|prof-a": {
                      "locked": [0, 8],
                      "binds": { "18": 2, "27": 4 }
                    },
                    "acct-1": [1, 2]
                  }
                }
                """);
        Files.writeString(root.resolve("profile_id_cache.json"), """
                {
                  "acct-1": "prof-a"
                }
                """);

        LegacySlotMigration.migrateIfNeeded(root);

        assertFalse(Files.exists(root.resolve("slot_locks.json")));
        assertTrue(Files.exists(root.resolve("slot_locks.json.migrated")));
        assertFalse(Files.exists(root.resolve("profile_id_cache.json")));
        assertTrue(Files.exists(root.resolve("profile_id_cache.json.migrated")));

        SlotStore profileA = new SlotStore();
        profileA.load(root.resolve("profiles/acct-1/prof-a"));
        assertTrue(profileA.isLocked(0));
        assertTrue(profileA.isLocked(8));
        assertEquals(2, profileA.getBinding(18));
        assertEquals(4, profileA.getBinding(27));

        SlotStore defaultStore = new SlotStore();
        defaultStore.load(root.resolve("profiles/acct-1/default"));
        assertTrue(defaultStore.isLocked(1));
        assertTrue(defaultStore.isLocked(2));

        assertEquals("prof-a", Files.readString(root.resolve("accounts/acct-1/last_profile.txt")));
    }

    @Test
    void doesNotOverwriteExisting20Data(@TempDir Path root) throws IOException {
        Path existingDir = root.resolve("profiles/acct-1/prof-a");
        Files.createDirectories(existingDir);
        Files.writeString(existingDir.resolve("slot_locks.json"), """
                { "version": 1, "locked": [5], "binds": {} }
                """);
        Files.writeString(root.resolve("slot_locks.json"), """
                { "buckets": { "acct-1|prof-a": { "locked": [9], "binds": {} } } }
                """);

        LegacySlotMigration.migrateIfNeeded(root);

        SlotStore store = new SlotStore();
        store.load(existingDir);
        assertTrue(store.isLocked(5));
        assertFalse(store.isLocked(9));
    }

    @Test
    void skipsUnsafePathsAndInvalidBinds(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("slot_locks.json"), """
                {
                  "buckets": {
                    "../escape|prof-a": { "locked": [1], "binds": {} },
                    "acct-1|prof-a": {
                      "locked": [3],
                      "binds": { "2": 1, "18": [], "20": 4 }
                    }
                  }
                }
                """);

        LegacySlotMigration.migrateIfNeeded(root);

        assertFalse(Files.exists(root.resolve("escape")));
        SlotStore store = new SlotStore();
        store.load(root.resolve("profiles/acct-1/prof-a"));
        assertTrue(store.isLocked(3));
        assertEquals(4, store.getBinding(20));
        assertEquals(1, store.bindings().size());
    }
}
