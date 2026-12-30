package com.github.kd_gaming1.skyblockenhancements.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.io.FileProblems.Problem;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link JsonFile} together with {@link FileProblems}. */
class JsonFileTest {

    private static final String NAMES = "skyblock_enhancements.file.";
    private static final String NAME = NAMES + "slot_layouts";

    @TempDir
    private Path dir;
    private Path path;

    @BeforeEach
    void setUp() {
        path = dir.resolve("data.json");
        FileProblems.takeAll();
    }

    private JsonFile<JsonObject> playerData() {
        return JsonFile.playerData(path, AtomicFiles.prettyGson(), JsonObject.class, NAME);
    }

    private static List<Problem> problems() {
        AtomicFiles.awaitWrites();
        return FileProblems.takeAll().stream().map(FileProblems.Report::problem).toList();
    }

    @Test
    void missingOrGoodFileIsNoProblem() {
        JsonFile<JsonObject> file = playerData();
        assertNull(file.readOrNull());
        JsonObject saved = new JsonObject();
        saved.addProperty("a", 1);
        file.save(saved);
        assertEquals(List.of(), problems());
        assertEquals(saved, playerData().readOrNull());
        assertEquals(List.of(), problems());
    }

    @Test
    void damagedFileIsReportedAndCanBeSavedAgain() throws IOException {
        Files.writeString(path, "corrupt{{{");
        JsonFile<JsonObject> file = playerData();
        assertNull(file.readOrNull());
        assertFalse(file.isReadOnly());
        assertEquals(List.of(new FileProblems.Report(Problem.MOVED_ASIDE, NAME, path)), FileProblems.takeAll());

        file.save(new JsonObject());
        assertEquals(List.of(), problems());
        assertEquals("{}", Files.readString(path));
        assertEquals("corrupt{{{", Files.readString(dir.resolve("data.json.corrupt")));
    }

    @Test
    void unreadableFileIsReportedAndKept() throws IOException {
        Files.createDirectory(path); // Exists, but reading it fails.
        JsonFile<JsonObject> file = playerData();
        assertNull(file.readOrNull());
        assertTrue(file.isReadOnly());
        assertEquals(List.of(Problem.READ_ONLY), problems());

        file.save(new JsonObject());
        file.save(new JsonObject());
        assertEquals(List.of(Problem.NOT_SAVED), problems()); // Once, not after every change.
        assertTrue(Files.isDirectory(path));
    }

    @Test
    void failedSaveIsReportedAgainOnlyAfterOneThatWorked() throws IOException {
        Path folder = dir.resolve("config");
        path = folder.resolve("data.json");
        JsonFile<JsonObject> file = playerData();
        for (int i = 0; i < 2; i++) {
            Files.writeString(folder, "A file where the folder should be");
            file.save(new JsonObject());
            file.save(new JsonObject());
            assertEquals(List.of(Problem.NOT_SAVED), problems());

            Files.delete(folder);
            file.save(new JsonObject());
            assertEquals(List.of(), problems());
            Files.delete(path);
            Files.delete(folder);
        }
    }

    @Test
    void logOnlyFileTellsThePlayerNothing() throws IOException {
        JsonFile<JsonObject> file = JsonFile.logOnly(path, AtomicFiles.prettyGson(), JsonObject.class);
        Files.writeString(path, "corrupt{{{");
        file.readOrNull();
        Files.createDirectory(path);
        file.readOrNull();
        file.save(new JsonObject());
        assertEquals(List.of(), problems());
        assertTrue(Files.isDirectory(path));
    }

    @Test
    void everyProblemAndFileHasAText() throws IOException {
        JsonObject lang;
        try (Reader in = new InputStreamReader(
                getClass().getResourceAsStream("/assets/skyblock_enhancements/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = AtomicFiles.prettyGson().fromJson(in, JsonObject.class);
        }
        for (Problem problem : Problem.values()) {
            assertNotNull(lang.get("skyblock_enhancements.file_problem." + problem.name().toLowerCase(Locale.ROOT)));
        }
        for (String key : lang.keySet()) {
            if (key.startsWith(NAMES) && !key.endsWith(".missing")) {
                assertNotNull(lang.get(key + ".missing"), key);
            }
        }
    }
}
