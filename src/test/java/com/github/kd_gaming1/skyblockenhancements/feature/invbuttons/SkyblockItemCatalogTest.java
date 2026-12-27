package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.SkyblockItemCatalog.Entry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.SkyblockItemCatalog.Status;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.FetchResult;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Version;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SkyblockItemCatalogTest {

    private static final Version V1 = new Version(null, "Mon, 21 Dec 2026 22:33:07 GMT");
    private static final Version V2 = new Version(null, "Sat, 26 Dec 2026 10:00:00 GMT");

    private static final String LIST = """
            {"success": true, "items": [
              {"id": "TEST_SWORD", "name": "§6Zeta Sword", "material": "GOLD_SWORD", "category": "SWORD", "tier": "EPIC", "glowing": true, "stats": {"damage": 1}},
              {"id": "TEST_HEAD", "name": "%%green%%Alpha Head %%gray%%(Click)", "material": "SKULL_ITEM", "durability": 3,
               "skin": {"value": "abc", "signature": "long"}},
              {"id": "TEST_BOOTS", "name": "Boots", "material": "LEATHER_BOOTS", "color": "139,0,0"},
              {"id": "TEST_MODEL", "name": "Model", "material": "PAPER", "item_model": "hypixel_skyblock:item/test"},
              {"id": "TEST_NUGGET", "name": "Nugget", "material": "GOLD_NUGGET", "skin": {"value": "unused"}},
              {"id": "NO_MATERIAL", "name": "Broken"}
            ]}""";
    private static final String LONGER_LIST = LIST.replace(
            "{\"id\": \"NO_MATERIAL\"", "{\"id\": \"NEW\", \"name\": \"New\", \"material\": \"STICK\"}, {\"id\": \"NO_MATERIAL\"");

    @TempDir
    Path directory;

    private final Queue<FetchResult> responses = new ArrayDeque<>();
    private final List<Version> requests = new ArrayList<>();
    private long now = 1_000_000;

    private Path file() {
        return directory.resolve("data").resolve(SkyblockItemCatalog.FILE_NAME);
    }

    /** Does everything right away. Without a response left, the download fails. */
    private SkyblockItemCatalog catalog() {
        return new SkyblockItemCatalog(
                file(),
                version -> {
                    requests.add(version);
                    return responses.poll();
                },
                _ -> true,
                Runnable::run,
                Runnable::run,
                () -> now);
    }

    private SkyblockItemCatalog loaded(FetchResult response) {
        if (response != null) {
            responses.add(response);
        }
        SkyblockItemCatalog catalog = catalog();
        catalog.ensureLoaded();
        return catalog;
    }

    private static List<Entry> parse(String json) {
        return SkyblockItemCatalog.parse(JsonParser.parseString(json).getAsJsonObject(), _ -> true);
    }

    @Test
    void readsWhatIsNeededToDrawEachItem() {
        List<Entry> items = parse(LIST);

        assertEquals(
                List.of("Alpha Head (Click)", "Boots", "Model", "Nugget", "Zeta Sword"),
                items.stream().map(Entry::name).toList());
        assertEquals("alpha head (click) test_head", items.getFirst().searchText());
        assertEquals(
                new SkyblockIcon("TEST_HEAD", "minecraft:player_head", null, null, "abc", null, false),
                items.get(0).icon());
        assertEquals(
                new SkyblockIcon("TEST_BOOTS", "minecraft:leather_boots", null, null, null, 0x8B0000, false),
                items.get(1).icon());
        assertEquals("hypixel_skyblock:item/test", items.get(2).icon().itemModel());
        assertNull(items.get(3).icon().skullTexture());
        assertEquals(
                new SkyblockIcon("TEST_SWORD", "minecraft:golden_sword", null, null, null, null, true),
                items.get(4).icon());
    }

    @Test
    void savedCopiesFromBeforeTheGroupsAreReplaced() throws Exception {
        loaded(new FetchResult(LIST, V1));
        String current = Files.readString(file());
        String old = current.replace("\"format\":2,", "").replace(",\"category\":\"SWORD\"", "");
        assertFalse(old.equals(current));
        Files.writeString(file(), old);

        SkyblockItemCatalog offline = loaded(null);
        assertEquals(Version.NONE, requests.getLast());
        assertEquals(5, offline.items().size());
        assertEquals(SkyblockGroup.MATERIALS_OTHER, offline.items().getLast().group());

        assertEquals(SkyblockGroup.WEAPONS, loaded(new FetchResult(LIST, V1)).items().getLast().group());
        loaded(FetchResult.NOT_MODIFIED);
        assertEquals(V1, requests.getLast());
    }

    @Test
    void sortsItemsIntoGroups() {
        assertEquals(SkyblockGroup.WEAPONS, SkyblockGroup.of("X", "BOW", "RARE", false, false));
        assertEquals(SkyblockGroup.MINIONS, SkyblockGroup.of("ACACIA_GENERATOR_1", null, "RARE", true, false));
        assertEquals(SkyblockGroup.MINIONS, SkyblockGroup.of("GENERATOR_UPGRADE_STONE_X", null, "RARE", false, false));
        assertEquals(SkyblockGroup.STORAGE, SkyblockGroup.of("LARGE_BACKPACK", null, "RARE", false, false));
        assertEquals(SkyblockGroup.COSMETICS_FURNITURE, SkyblockGroup.of("CHAIR", null, "RARE", false, true));
        assertEquals(SkyblockGroup.MATERIALS_OTHER, SkyblockGroup.of("X", "SOMETHING_NEW", "RARE", false, false));
        assertEquals(SkyblockGroup.BLOCKS_BASIC, SkyblockGroup.of("STONE", null, null, false, false));
        assertTrue(SkyblockGroup.rarityRank("LEGENDARY") < SkyblockGroup.rarityRank("COMMON"));
        assertTrue(SkyblockGroup.rarityRank("COMMON") < SkyblockGroup.rarityRank(null));
        assertEquals(SkyblockGroup.rarityRank(null), SkyblockGroup.rarityRank("SOMETHING_NEW"));
    }

    @Test
    void unknownMaterialsShowABarrier() {
        List<Entry> items = SkyblockItemCatalog.parse(
                JsonParser.parseString(LIST).getAsJsonObject(), id -> !id.equals("minecraft:paper"));
        assertEquals("minecraft:barrier", items.get(2).icon().itemId());
    }

    @Test
    void invalidMaterialsDoNotBreakTheList() {
        String list = LIST.replace("\"PAPER\"", "\"minecraft:foo bar\"");
        List<Entry> items = SkyblockItemCatalog.parse(
                JsonParser.parseString(list).getAsJsonObject(),
                id -> !id.contains("foo") || SkyblockItemCatalog.isMinecraftItem(id));
        assertEquals(5, items.size());
        assertEquals("minecraft:barrier", items.get(2).icon().itemId());
    }

    @Test
    void listsWithoutItemsAreRejected() {
        assertThrows(RuntimeException.class, () -> parse("{\"items\": []}"));
        assertThrows(RuntimeException.class, () -> parse("{\"success\": false}"));
    }

    @Test
    void invalidColorsAreIgnored() {
        assertEquals(0xFF8000, SkyblockItemCatalog.parseColor("255, 128, 0"));
        for (String raw : Arrays.asList(null, "", "1,2", "1,2,3,4", "red,0,0")) {
            assertNull(SkyblockItemCatalog.parseColor(raw));
        }
    }

    @Test
    void loadsOnceAndOnlyWhenAsked() {
        responses.add(new FetchResult(LIST, V1));
        SkyblockItemCatalog catalog = catalog();
        assertTrue(requests.isEmpty());
        assertFalse(catalog.canRefresh());

        catalog.ensureLoaded();
        catalog.ensureLoaded();

        assertEquals(List.of(Version.NONE), requests);
        assertEquals(Status.READY, catalog.status());
        assertEquals(now, catalog.checkedAt());
    }

    @Test
    void savedCopyHasTheSameItemsAndIsSmaller() throws Exception {
        List<Entry> downloaded = loaded(new FetchResult(LIST, V1)).items();
        String saved = Files.readString(file());
        assertFalse(saved.contains("signature"));
        assertFalse(saved.contains("stats"));

        now += 5_000;
        SkyblockItemCatalog next = loaded(FetchResult.NOT_MODIFIED);

        assertEquals(V1, requests.getLast());
        assertEquals(downloaded, next.items());
        assertEquals(Status.READY, next.status());
        assertEquals(now, next.checkedAt());
        assertEquals(now, Files.getLastModifiedTime(file()).toMillis());
    }

    @Test
    void offlineUsesTheSavedCopyIfThereIsOne() {
        SkyblockItemCatalog without = loaded(null);
        assertEquals(Status.FAILED, without.status());
        assertTrue(without.items().isEmpty());
        assertTrue(without.canRefresh(), "Trying again must not have to wait");

        loaded(new FetchResult(LIST, V1));
        SkyblockItemCatalog with = loaded(null);
        assertEquals(Status.READY, with.status());
        assertEquals(5, with.items().size());
    }

    @Test
    void badResponsesKeepTheSavedCopy() throws Exception {
        loaded(new FetchResult(LIST, V1));
        String saved = Files.readString(file());

        for (String body : new String[] {"not json", "null", "[]", "{}", "{\"items\": []}"}) {
            assertEquals(5, loaded(new FetchResult(body, V2)).items().size());
            assertEquals(saved, Files.readString(file()));
        }
    }

    @Test
    void refreshDownloadsEverythingAgainAndSaysWhatChanged() throws Exception {
        SkyblockItemCatalog catalog = loaded(new FetchResult(LIST, V1));
        List<Entry> before = catalog.items();

        responses.add(new FetchResult(LIST, V1));
        catalog.refresh();
        assertEquals(Version.NONE, requests.getLast());
        assertEquals(Status.UP_TO_DATE, catalog.status());
        assertSame(before, catalog.items());

        now += SkyblockItemCatalog.REFRESH_COOLDOWN_MILLIS;
        responses.add(new FetchResult(LONGER_LIST, V2));
        catalog.refresh();
        assertEquals(Status.UPDATED, catalog.status());
        assertEquals(6, catalog.items().size());
        assertTrue(Files.readString(file()).contains(V2.lastModified()));
    }

    @Test
    void failedRefreshKeepsTheItems() {
        SkyblockItemCatalog catalog = loaded(new FetchResult(LIST, V1));
        long checkedAt = catalog.checkedAt();
        now += 1_000;
        catalog.refresh();
        assertEquals(Status.FAILED, catalog.status());
        assertEquals(5, catalog.items().size());
        assertEquals(checkedAt, catalog.checkedAt());
    }

    @Test
    void refreshRepairsABrokenSavedCopy() throws Exception {
        Files.createDirectories(file().getParent());
        Files.writeString(file(), "{\"last_modified\": \"x\", \"items\": [");
        SkyblockItemCatalog catalog = loaded(null);
        assertEquals(List.of(Version.NONE), requests);
        assertEquals(Status.FAILED, catalog.status());

        responses.add(new FetchResult(LIST, V1));
        catalog.refresh();
        assertEquals(5, catalog.items().size());
        assertEquals(5, loaded(null).items().size());
    }

    @Test
    void refreshHasToWaitAfterTheLastOne() {
        SkyblockItemCatalog catalog = loaded(new FetchResult(LIST, V1));
        catalog.refresh();
        assertFalse(catalog.canRefresh());
        catalog.refresh();
        assertEquals(2, requests.size());

        now += SkyblockItemCatalog.REFRESH_COOLDOWN_MILLIS;
        assertTrue(catalog.canRefresh());
    }

    @Test
    void itemsAreUsedEvenIfTheyCannotBeSaved() throws Exception {
        Files.writeString(file().getParent(), "A file where the folder should be");
        SkyblockItemCatalog catalog = loaded(new FetchResult(LIST, V1));
        assertEquals(Status.READY, catalog.status());
        assertEquals(5, catalog.items().size());
    }

    @Test
    void nothingIsLeftBehindIfTheListCannotReplaceTheOldOne() throws Exception {
        Files.createDirectories(file().resolve("not empty"));
        assertEquals(5, loaded(new FetchResult(LIST, V1)).items().size());
        try (var files = Files.list(file().getParent())) {
            assertEquals(List.of(file()), files.toList());
        }
    }

    @Test
    void flagsOfAnyKindDoNotBreakTheListOrItsSavedCopy() {
        for (String flag : new String[] {"true", "null", "{\"a\": 1}", "\"COAL\""}) {
            String list = LIST.replace("\"material\": \"PAPER\"", "\"material\": \"PAPER\", \"generator\": " + flag);
            assertEquals(SkyblockGroup.MINIONS, loaded(new FetchResult(list, V1)).items().get(2).group(), flag);
            assertEquals(SkyblockGroup.MINIONS, loaded(null).items().get(2).group(), flag);
        }
    }

    @Test
    void oddNumbersDoNotBreakTheList() {
        for (String number : new String[] {"1.5", "3000000000", "-1", "1e400"}) {
            String list = LIST.replace("\"material\": \"PAPER\"", "\"material\": \"PAPER\", \"durability\": " + number);
            assertEquals(5, loaded(new FetchResult(list, V1)).items().size(), number);
            assertEquals(5, loaded(null).items().size(), number);
        }
    }
}
