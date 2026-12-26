package com.github.kd_gaming1.skyblockenhancements.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtomicFilesTest {

    @Test
    void writeStringCreatesParentsAndLeavesNoTmpFile(@TempDir Path tempDir) throws IOException {
        Path target = tempDir.resolve("nested/dir/test.txt");
        AtomicFiles.writeString(target, "hello");

        assertEquals("hello", Files.readString(target));
        assertFalse(Files.exists(target.resolveSibling("test.txt.tmp")));
    }

    @Test
    void writeJsonAndAsyncWritePersistCleanly(@TempDir Path tempDir) throws IOException {
        Path syncFile = tempDir.resolve("sync.json");
        AtomicFiles.writeJson(syncFile, Map.of("key", "value"));
        assertTrue(Files.readString(syncFile).contains("\"key\": \"value\""));

        Path asyncFile = tempDir.resolve("async.txt");
        AtomicFiles.writeStringAsync(asyncFile, "background");
        AtomicFiles.awaitWrites();
        assertEquals("background", Files.readString(asyncFile));
    }

    @Test
    void quarantineMovesCorruptFileAside(@TempDir Path tempDir) throws IOException {
        Path broken = tempDir.resolve("broken.json");
        Files.writeString(broken, "{not valid json");

        assertTrue(AtomicFiles.quarantine(broken));

        assertFalse(Files.exists(broken));
        Path quarantined = tempDir.resolve("broken.json.corrupt");
        assertTrue(Files.exists(quarantined));
        assertEquals("{not valid json", Files.readString(quarantined));
    }
}
