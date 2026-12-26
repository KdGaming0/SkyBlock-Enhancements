package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnchantDataLoaderTest {

    @TempDir
    Path directory;

    @Test
    void publishesSavedDataBeforeDownloadingThenPublishesUpdate() throws Exception {
        Path file = directory.resolve("enchants.json");
        Files.writeString(file, MissingEnchantsTest.DATA);
        List<EnchantCatalog> published = new ArrayList<>();
        String update = MissingEnchantsTest.DATA.replace("[1,2,3]", "[1]");

        new EnchantDataLoader(file, () -> {
            assertEquals(1, published.size());
            return update;
        }, published::add).load();

        assertEquals(
                List.of(3, 1),
                published.stream().map(data -> data.getMaxLevel("sharpness")).toList());
        assertEquals(update, Files.readString(file));
    }

    @Test
    void invalidOrFailedUpdatesKeepSavedDataAndDiskFile() throws Exception {
        Path file = directory.resolve("enchants.json");
        Files.writeString(file, MissingEnchantsTest.DATA);

        for (String response : new String[] {
                null, "not json", "null", "{}",
                MissingEnchantsTest.DATA.replace("[1,2,3]", "null")
        }) {
            List<EnchantCatalog> published = new ArrayList<>();
            new EnchantDataLoader(file, () -> response, published::add).load();
            assertEquals(1, published.size());
            assertEquals(3, published.getFirst().getMaxLevel("sharpness"));
            assertEquals(MissingEnchantsTest.DATA, Files.readString(file));
        }
    }

    @Test
    void firstLaunchPublishesDownloadWithoutSavedFile() {
        List<EnchantCatalog> published = new ArrayList<>();
        new EnchantDataLoader(
                directory.resolve("new/enchants.json"),
                () -> MissingEnchantsTest.DATA,
                published::add).load();
        assertEquals(1, published.size());
    }

    @Test
    void unavailableDataPublishesNothing() {
        List<EnchantCatalog> published = new ArrayList<>();
        new EnchantDataLoader(directory.resolve("missing.json"), () -> null, published::add).load();
        assertTrue(published.isEmpty());
    }

    @Test
    void unchangedDownloadAndNotModifiedSkipRepublishAndDiskRewrite() throws Exception {
        Path file = directory.resolve("enchants.json");
        Files.writeString(file, MissingEnchantsTest.DATA);
        List<EnchantCatalog> published = new ArrayList<>();

        // Identical body with ETag: publishes once (disk), persists ETag, skips second publish.
        new EnchantDataLoader(
                file,
                etag -> new HttpFetcher.FetchResult(
                        MissingEnchantsTest.DATA, new HttpFetcher.Version("\"v1\"", null)),
                published::add).load();
        assertEquals(1, published.size());
        assertEquals("\"v1\"", Files.readString(directory.resolve("enchants.json.etag")));

        // Subsequent launch sends the saved ETag and receives 304 Not Modified.
        List<String> sentEtags = new ArrayList<>();
        List<EnchantCatalog> publishedSecond = new ArrayList<>();
        new EnchantDataLoader(
                file,
                etag -> {
                    sentEtags.add(etag);
                    return HttpFetcher.FetchResult.NOT_MODIFIED;
                },
                publishedSecond::add).load();
        assertEquals(List.of("\"v1\""), sentEtags);
        assertEquals(1, publishedSecond.size());
    }

    @Test
    void emptyPoolsAreValidAndSnapshotCollectionsAreImmutable() {
        EnchantCatalog catalog = EnchantCatalog.parse(
                MissingEnchantsTest.DATA.replace("[[\"sharpness\",\"smite\"]]", "[]"));
        assertTrue(catalog.getEnchantPools().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> catalog.getEnchants("SWORD").clear());
        assertThrows(UnsupportedOperationException.class, () -> catalog.getEnchantPools().add(List.of("sharpness")));
        assertEquals(
                List.of("Sharpness", "Smite"),
                new MissingEnchantResolver(catalog).findMissingEnchantNames("SWORD", Set.of()));
    }
}
