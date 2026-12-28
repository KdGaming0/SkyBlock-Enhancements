package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.MissingEnchants.DisplaySettings;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissingEnchantsTest {

    static final String DATA = """
            {"enchants":{"SWORD":["sharpness","smite"]},
             "enchant_pools":[["sharpness","smite"]],
             "enchants_xp_cost":{"sharpness":[1,2,3],"smite":[1,2,3]}}
            """;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Items.DIAMOND_SWORD.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        Items.STONE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
    }

    @Test
    void completeItemNeverInheritsPreviousWarnings() {
        MissingEnchants feature = loadedFeature();
        assertTrue(text(hover(feature, sword(0), true, true, false)).contains("Missing enchantments"));
        ItemStack complete = sword(3);
        for (int i = 0; i < 3; i++) {
            assertEquals(2, hover(feature, complete, true, true, false).size());
        }
    }

    @Test
    void movingBackAndForthBetweenEnchantableAndNonEnchantableItemsNeverLeaks() {
        MissingEnchants feature = loadedFeature();
        ItemStack unenchanted = sword(0);
        ItemStack partial = sword(1);
        ItemStack complete = sword(3);
        ItemStack accessory = new ItemStack(Items.STONE);

        // Move A -> non-enchantable -> B -> complete -> A -> non-enchantable -> B
        assertTrue(text(hover(feature, unenchanted, true, true, false)).contains("Missing enchantments: 2"));
        assertEquals(2, hoverLines(feature, accessory, List.of("Ring", "LEGENDARY ACCESSORY"), false).size());
        assertEquals(2, hoverLines(feature, accessory, List.of("Ring", "LEGENDARY ACCESSORY"), false).size());

        String partialText = text(hover(feature, partial, true, true, false));
        assertTrue(partialText.contains("Not maxed: 1"));
        assertFalse(partialText.contains("Missing enchantments"));

        assertEquals(2, hover(feature, complete, true, true, false).size());
        assertTrue(text(hover(feature, unenchanted, true, true, true)).contains("Sharpness, Smite"));
        assertEquals(2, hoverLines(feature, accessory, List.of("Ring", "LEGENDARY ACCESSORY"), true).size());
        assertTrue(text(hover(feature, partial, true, true, true)).contains("Sharpness I→III"));
    }

    @Test
    void settingsInvalidateTheSameItemIndependently() {
        MissingEnchants feature = loadedFeature();
        ItemStack item = sword(1);
        assertTrue(text(hover(feature, item, true, true, false)).contains("Not maxed"));
        assertEquals(2, hover(feature, item, true, false, false).size());
        assertTrue(text(hover(feature, item, false, true, false)).contains("Not maxed"));
        assertEquals(2, hover(feature, item, false, false, false).size());
    }

    @Test
    void firstDownloadAndReplacementRefreshTheSameItem() {
        MissingEnchants feature = new MissingEnchants(String::length);
        ItemStack item = sword(1);
        assertEquals(2, hover(feature, item, true, true, false).size());
        feature.publishData(EnchantCatalog.parse(DATA));
        assertTrue(text(hover(feature, item, true, true, false)).contains("Not maxed"));
        feature.publishData(EnchantCatalog.parse(DATA.replace("[1,2,3]", "[1]")));
        assertEquals(2, hover(feature, item, true, true, false).size());
    }

    @Test
    void inPlaceComponentChangeInvalidatesTheCopiedStack() {
        MissingEnchants feature = loadedFeature();
        ItemStack item = sword(1);
        hover(feature, item, true, true, false);
        item.set(DataComponents.CUSTOM_DATA, sword(3).get(DataComponents.CUSTOM_DATA));
        assertEquals(2, hover(feature, item, true, true, false).size());
    }

    @Test
    void repeatedHoversReuseComponentsAndShiftOnlyRebuildsPresentation() {
        int[] measurements = {0};
        MissingEnchants feature = new MissingEnchants(text -> {
            measurements[0]++;
            return text.length();
        });
        feature.publishData(EnchantCatalog.parse(DATA));
        ItemStack item = sword(1);

        List<Component> first = hover(feature, item, true, true, false);
        List<Component> repeated = hover(feature, item, true, true, false);
        assertSame(first.get(3), repeated.get(3));

        List<Component> expanded = hover(feature, item, true, true, true);
        assertTrue(text(expanded).contains("Sharpness I→III"));
        int count = measurements[0];
        assertTrue(count > 0);

        List<Component> expandedAgain = hover(feature, item, true, true, true);
        assertEquals(count, measurements[0]);
        assertSame(expanded.get(3), expandedAgain.get(3));
        assertTrue(text(hover(feature, item, true, true, false)).contains("Not maxed: 1"));
    }

    @Test
    void tooltipShapeChangeOnSameItemRecomputesPlacementAndIgnoresTrailingRarityMentions() {
        MissingEnchants feature = loadedFeature();
        ItemStack item = sword(1);

        // First hover with 2 lines
        hover(feature, item, true, true, false);

        // Same item, now with full lore + trailing rarity mention below the actual rarity line
        List<Component> lines = new ArrayList<>(List.of(
                Component.literal("Name"),
                Component.literal("Extra description"),
                Component.literal("Sharpness I"),
                Component.literal(""),
                Component.literal("§d§l§ka§r §d§lMYTHIC DUNGEON SWORD §d§l§ka"),
                Component.literal("§7Upgrades rarity to MYTHIC")));
        feature.appendTooltip(item, lines, defaultSettings(true, true, EnchantTooltipMode.COMPACT_UNTIL_SHIFT), false);
        assertEquals("◆ Not maxed: 1 (hold Shift)", lines.get(4).getString());
    }

    @Test
    void freshComponentCopiesStillReuseCachedPlacement() {
        MissingEnchants feature = loadedFeature();
        ItemStack item = sword(1);
        DisplaySettings settings = defaultSettings(true, true, EnchantTooltipMode.COMPACT_UNTIL_SHIFT);

        List<Component> first = new ArrayList<>(List.of(
                Component.literal("Sword"),
                Component.literal("Sharpness I"),
                Component.literal(""),
                Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(item, first, settings, false);
        assertEquals("◆ Not maxed: 1 (hold Shift)", first.get(3).getString());

        // Fresh Component instances with identical text (matching MC's ItemStack#getTooltipLines).
        List<Component> second = new ArrayList<>(List.of(
                Component.literal("Sword"),
                Component.literal("Sharpness I"),
                Component.literal(""),
                Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(item, second, settings, false);
        assertEquals("◆ Not maxed: 1 (hold Shift)", second.get(3).getString());
        assertSame(first.get(3), second.get(3));
    }

    @Test
    void anEqualItemFromTheServerReusesTheLinesButAChangedOneDoesNot() {
        MissingEnchants feature = loadedFeature();
        Component first = hover(feature, sword(1), true, true, true).get(3);

        assertSame(first, hover(feature, sword(1), true, true, true).get(3));
        assertSame(first, hover(feature, sword(1), true, true, true).get(3));
        assertTrue(text(hover(feature, sword(2), true, true, true)).contains("Sharpness II→III"));
        assertTrue(text(hover(feature, sword(1), true, true, true)).contains("Sharpness I→III"));
    }

    @Test
    void oneForAllItemIsSkipped() {
        MissingEnchants feature = loadedFeature();
        ItemStack ofa = new ItemStack(Items.DIAMOND_SWORD);
        CompoundTag enchants = new CompoundTag();
        enchants.putInt("ultimate_one_for_all", 1);
        CompoundTag data = new CompoundTag();
        data.put("enchantments", enchants);
        ofa.set(DataComponents.CUSTOM_DATA, CustomData.of(data));

        assertEquals(2, hover(feature, ofa, true, true, true).size());
    }

    @Test
    void shiftOnlyModeHidesSummaryUntilShiftIsHeld() {
        MissingEnchants feature = loadedFeature();
        ItemStack item = sword(1);
        DisplaySettings shiftOnly = defaultSettings(true, true, EnchantTooltipMode.SHIFT_ONLY);

        List<Component> noShift = new ArrayList<>(List.of(
                Component.literal("Sword"), Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(item, noShift, shiftOnly, false);
        assertEquals(2, noShift.size());

        List<Component> withShift = new ArrayList<>(List.of(
                Component.literal("Sword"), Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(item, withShift, shiftOnly, true);
        assertTrue(text(withShift).contains("Sharpness I→III"));
    }

    @Test
    void exclusionAndTargetChangesInvalidateCachedItem() {
        MissingEnchants feature = new MissingEnchants(String::length);
        feature.publishData(EnchantCatalog.parse("""
                {"enchants":{"SWORD":["sharpness","knockback"]},
                 "enchant_pools":[],
                 "enchants_xp_cost":{"sharpness":[1,2,3,4,5,6,7],"knockback":[1,2]},
                 "max_xp_table_levels":{"sharpness":5}}
                """));
        ItemStack item = sword(5);

        List<Component> initial = new ArrayList<>(List.of(
                Component.literal("Sword"), Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(
                item, initial,
                defaultSettings(true, true, EnchantTooltipMode.ALWAYS),
                false);
        assertTrue(text(initial).contains("Knockback"));
        assertTrue(text(initial).contains("Sharpness V→VII"));

        // Excluding Knockback and switching to TABLE_MAX invalidates cache and hides both.
        DisplaySettings filteredSettings = new DisplaySettings(
                true, true, EnchantTooltipMode.ALWAYS, NotMaxedLevelTarget.TABLE_MAX,
                MissingEnchantResolver.normalizeExclusions(List.of("Knockback")), Set.of());
        List<Component> filtered = new ArrayList<>(List.of(
                Component.literal("Sword"), Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(item, filtered, filteredSettings, false);
        assertEquals(2, filtered.size());
    }

    private static MissingEnchants loadedFeature() {
        MissingEnchants feature = new MissingEnchants(String::length);
        feature.publishData(EnchantCatalog.parse(DATA));
        return feature;
    }

    private static DisplaySettings defaultSettings(
            boolean showMissing, boolean showNotMaxed, EnchantTooltipMode mode) {
        return new DisplaySettings(
                showMissing, showNotMaxed, mode, NotMaxedLevelTarget.ABSOLUTE_MAX,
                Set.of(), Set.of());
    }

    private static ItemStack sword(int level) {
        ItemStack stack = new ItemStack(Items.DIAMOND_SWORD);
        CompoundTag enchants = new CompoundTag();
        if (level > 0) {
            enchants.putInt("sharpness", level);
        }
        CompoundTag data = new CompoundTag();
        data.put("enchantments", enchants);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return stack;
    }

    private static List<Component> hover(
            MissingEnchants feature,
            ItemStack stack,
            boolean showMissing,
            boolean showNotMaxed,
            boolean expanded) {
        EnchantTooltipMode mode =
                expanded ? EnchantTooltipMode.ALWAYS : EnchantTooltipMode.COMPACT_UNTIL_SHIFT;
        List<Component> lines = new ArrayList<>(List.of(
                Component.literal("Sword"),
                Component.literal("LEGENDARY SWORD")));
        feature.appendTooltip(stack, lines, defaultSettings(showMissing, showNotMaxed, mode), false);
        return lines;
    }

    private static List<Component> hoverLines(
            MissingEnchants feature, ItemStack stack, List<String> rawLines, boolean expanded) {
        EnchantTooltipMode mode =
                expanded ? EnchantTooltipMode.ALWAYS : EnchantTooltipMode.COMPACT_UNTIL_SHIFT;
        List<Component> lines = new ArrayList<>(rawLines.stream().map(Component::literal).toList());
        feature.appendTooltip(stack, lines, defaultSettings(true, true, mode), false);
        return lines;
    }

    private static String text(List<Component> lines) {
        return String.join("\n", lines.stream().map(Component::getString).toList());
    }
}
