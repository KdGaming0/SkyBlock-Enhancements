package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.io.HttpFetcher.Downloads;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NeuItemIconsTest {

    private static final String TEXTURE = Base64.getEncoder().encodeToString(
            "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/abc123\"}}}"
                    .getBytes(StandardCharsets.UTF_8));
    private static final Set<String> ITEMS = Set.of(
            "minecraft:player_head",
            "minecraft:zombie_head",
            "minecraft:enchanted_book",
            "minecraft:leather_boots",
            "minecraft:paper",
            "minecraft:potion",
            "minecraft:splash_potion",
            "minecraft:lapis_lazuli");
    private static final String FOLDER =
            "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/";

    private final List<String> requests = new ArrayList<>();
    private final Queue<Runnable> clientTasks = new ArrayDeque<>();

    private static String item(String id, int damage, String data) {
        JsonObject json = new JsonObject();
        json.addProperty("itemid", id);
        json.addProperty("damage", damage);
        json.addProperty("nbttag", data);
        return json.toString();
    }

    private static final String PET = item("minecraft:skull", 3,
            "{HideFlags:254,ItemModel:\"minecraft:player_head\",SkullOwner:{Id:\"x\",Properties:{textures:"
                    + "[0:{Name:\"textures\",Signature:\"a+b/c=\",Value:\"" + TEXTURE + "\"}]}}}");

    private static SkyblockIcon parse(String file) {
        ImportedIcons.Icon icon = NeuItemIcons.parse("X", file, ITEMS::contains);
        if (icon == null) {
            return null;
        }
        assertFalse(icon.replaced(), file);
        return (SkyblockIcon) icon.spec();
    }

    private static void assertLosesLook(boolean expected, String file) {
        assertEquals(expected, NeuItemIcons.parse("X", file, ITEMS::contains).replaced(), file);
    }

    private static SkyblockIcon icon(String itemId, String model, String texture, Integer color, boolean glint) {
        return new SkyblockIcon("X", itemId, model, null, texture, color, glint);
    }

    private NeuItemIcons icons(Map<String, String> files) {
        return new NeuItemIcons(
                (Collection<String> urls) -> {
                    requests.addAll(urls);
                    return new Downloads(files, Set.of());
                },
                ITEMS::contains,
                Runnable::run,
                clientTasks::add);
    }

    @Test
    void readsItems() {
        assertEquals(icon("minecraft:player_head", null, TEXTURE, null, false), parse(PET));
        assertEquals(
                icon("minecraft:zombie_head", null, null, null, false),
                parse(item("minecraft:skull", 2, "{ItemModel:\"minecraft:zombie_head\"}")));
        assertEquals(
                icon("minecraft:enchanted_book", null, null, null, true),
                parse(item("minecraft:enchanted_book", 0, "{HideFlags:254,ench:[]}")));
        assertEquals(
                icon("minecraft:leather_boots", null, null, 1644825, false),
                parse(item("minecraft:leather_boots", 0, "{display:{Lore:[0:\"\"],color:1644825}}")));
        assertEquals(
                icon("minecraft:paper", "hypixel_skyblock:item/test", null, null, false),
                parse(item("minecraft:paper", 0, "{ItemModel:\"hypixel_skyblock:item/test\"}")));
        assertEquals(icon("minecraft:lapis_lazuli", null, null, null, false), parse(item("minecraft:dye", 4, "")));
    }

    @Test
    void skipsWhatCannotBeDrawn() {
        assertNull(parse(item("minecraft:nope", 0, "")));
        assertNull(parse("[]"));
        assertNull(parse("404: Not Found"));
    }

    @Test
    void looksUpEachNameOnce() {
        NeuItemIcons icons = icons(Map.of(FOLDER + "BEE%3B4.json", PET));

        icons.lookUp(Set.of("BEE;4", "NOPE", "../secret", "a b"));
        assertEquals(List.of(FOLDER + "BEE%3B4.json", FOLDER + "NOPE.json"), requests);
        assertTrue(icons.isLoading());
        assertNull(icons.get("BEE;4"));

        clientTasks.remove().run();
        assertFalse(icons.isLoading());
        assertEquals(1, icons.finishedLookups());
        assertEquals("BEE;4", ((SkyblockIcon) icons.get("BEE;4").spec()).skyblockId());
        assertNull(icons.get("NOPE"));

        icons.lookUp(Set.of("BEE;4", "NOPE"));
        assertEquals(2, requests.size());
        assertFalse(icons.isLoading());
    }

    @Test
    void failedDownloadsDoNotKeepItWaiting() {
        NeuItemIcons icons = new NeuItemIcons(
                _ -> {
                    throw new IllegalStateException("offline");
                },
                ITEMS::contains,
                Runnable::run,
                Runnable::run);

        icons.lookUp(Set.of("BEE;4"));

        assertFalse(icons.isLoading());
        assertNull(icons.get("BEE;4"));
        assertTrue(icons.hasFailed(Set.of("BEE;4")));
    }

    @Test
    void onlyFailedDownloadsAreTriedAgain() {
        String bee = FOLDER + "BEE%3B4.json";
        List<Downloads> answers = new ArrayList<>(List.of(
                new Downloads(Map.of(), Set.of(bee)), new Downloads(Map.of(bee, PET), Set.of())));
        NeuItemIcons icons = new NeuItemIcons(
                urls -> {
                    requests.addAll(urls);
                    return answers.removeFirst();
                },
                ITEMS::contains,
                Runnable::run,
                Runnable::run);

        icons.lookUp(Set.of("BEE;4", "NOPE"));
        assertTrue(icons.hasFailed(Set.of("BEE;4")));
        assertFalse(icons.hasFailed(Set.of("NOPE")));
        icons.lookUp(Set.of("BEE;4", "NOPE"));
        assertEquals(2, requests.size());

        icons.forgetFailed();
        icons.lookUp(Set.of("BEE;4", "NOPE"));
        assertEquals(List.of(bee, FOLDER + "NOPE.json", bee), requests);
        assertFalse(icons.hasFailed(Set.of("BEE;4")));
        assertEquals("BEE;4", ((SkyblockIcon) icons.get("BEE;4").spec()).skyblockId());
    }

    @Test
    void saysWhenTheLookIsLost() {
        assertLosesLook(false, item("minecraft:potion", 0, "{CustomPotionEffects:[],HideFlags:254}"));
        assertLosesLook(true, item("minecraft:potion", 12, "{HideFlags:254}"));
        assertLosesLook(true, item("minecraft:potion", 16384, "{ItemModel:\"minecraft:splash_potion\"}"));
        assertLosesLook(true, item("minecraft:potion", 0, "{CustomPotionEffects:[0:{Id:15b}]}"));
        assertLosesLook(true, item("minecraft:skull", 3, "{SkullOwner:{Properties:{textures:[0:{Value:\"abc\"}]}}}"));
    }

    /** Hypixel's list has {@code INK_SACK:4}, but a file cannot have that name on Windows. */
    @Test
    void variantsHaveADash() {
        NeuItemIcons icons = icons(Map.of(FOLDER + "INK_SACK-4.json", item("minecraft:dye", 4, "")));

        icons.lookUp(Set.of("INK_SACK:4"));
        clientTasks.remove().run();

        assertEquals("minecraft:lapis_lazuli", ((SkyblockIcon) icons.get("INK_SACK:4").spec()).itemId());
        assertEquals("minecraft:lapis_lazuli", ((SkyblockIcon) icons.get("INK_SACK-4").spec()).itemId());
    }
}
