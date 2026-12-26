package com.github.kd_gaming1.skyblockenhancements.config;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect.ConfirmDisconnectMode;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.EnchantTooltipMode;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.NotMaxedLevelTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.CursorFilterMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockCornerPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockedDropMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindLineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindLineVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindOutlineVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll.HorizontalScrollMode;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.ui.UiThemeMode;
import com.github.kd_gaming1.skyblockenhancements.util.ItemRarity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.midnightdust.lib.config.EntryInfo;
import eu.midnightdust.lib.config.MidnightConfig;
import eu.midnightdust.lib.config.MidnightConfigListWidget;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

public class SkyblockEnhancementsConfig extends MidnightConfig {

    public static final String SKYBLOCK_ENHANCEMENTS = "skyblock_enhancements";
    public static final String TOOLTIP_ENHANCEMENTS  = "tooltip_enhancements";
    public static final String GENERAL_ENHANCEMENTS  = "general_enhancements";

    // ── SkyBlock Features ──────────────────────────────────────────────────────

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment slotLockingHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enableSlotLocking = true;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static LockCornerPosition lockCornerPosition = LockCornerPosition.TOP_LEFT;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static LockedDropMode dropLockedItemsWithQ = LockedDropMode.IN_DUNGEONS;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean showLockedSlotTint = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String lockedSlotTintColor = "#FF5555";

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enableSlotBinding = true;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static SlotBindOutlineVisibility slotBindOutlineVisibility = SlotBindOutlineVisibility.ACTIVE_ONLY;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static SlotBindLineVisibility slotBindLineVisibility = SlotBindLineVisibility.ACTIVE_ONLY;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static SlotBindLineStyle slotBindLineStyle = SlotBindLineStyle.STRAIGHT;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean slotBindMatchItemRarity = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String slotBindSourceColor = "#55FF55";

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String slotBindTargetColor = "#5555FF";

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String slotBindLineColor = "#FFFFFF";

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean slotManageSounds = true;

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment rarityDropGuardHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enableRarityDropGuard = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static ItemRarity rarityDropGuardMinRarity = ItemRarity.RARE;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean rarityDropGuardTripleDrop = true;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean rarityDropGuardBlockOutsideDrop = true;

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment saveCursorPositionHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean saveCursorPosition = true;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean saveCursorPositionNeverReset = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isSlider = true, min = 10, max = 5000)
    public static int saveCursorPositionToleranceMs = 500;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static CursorFilterMode saveCursorPositionFilterMode = CursorFilterMode.ALL;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static List<String> saveCursorPositionFilterList = new ArrayList<>();

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment potionOverlayHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enablePotionOverlay = true;

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String enabledPotionOverlayColor = "#44FF44";

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isColor = true)
    public static String disabledPotionOverlayColor = "#FF4444";

    @Entry(category = SKYBLOCK_ENHANCEMENTS, isSlider = true, min = 0, max = 255)
    public static int potionOverlayAlpha = 102;

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment autoSprintHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean autoSprint = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean autoSprintInWater = true;

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment inventoryButtonsHeader;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enableInventoryButtons = false;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static UiThemeMode menuTheme = UiThemeMode.TRANSPARENT;

    // ── Tooltip Features ───────────────────────────────────────────────────────

    @Comment(category = TOOLTIP_ENHANCEMENTS, centered = true)
    public static Comment tooltipHeader;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean showMissingEnchantments = true;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean showNotMaxedEnchantments = true;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static EnchantTooltipMode enchantTooltipMode = EnchantTooltipMode.COMPACT_UNTIL_SHIFT;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static NotMaxedLevelTarget notMaxedLevelTarget = NotMaxedLevelTarget.ABSOLUTE_MAX;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static List<String> excludedMissingEnchantments = new ArrayList<>();

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static List<String> excludedNotMaxedEnchantments = new ArrayList<>();

    @Comment(category = TOOLTIP_ENHANCEMENTS, centered = true)
    public static Comment tooltipScrollHeader;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean enableTooltipScroll = true;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean anchorTooltipToTop = true;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean smoothTooltipScroll = true;

    @Entry(category = TOOLTIP_ENHANCEMENTS, isSlider = true, min = 1, max = 30)
    public static int tooltipScrollSpeed = 15;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean invertTooltipScroll = false;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static HorizontalScrollMode tooltipHorizontalScrollMode = HorizontalScrollMode.CTRL;

    // ── General Features ───────────────────────────────────────────────────────

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean modEnabled = true;

    @Comment(category = GENERAL_ENHANCEMENTS, centered = true)
    public static Comment fullbrightHeader;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean enableFullbright = true;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean fullbrightUseGamma = false;

    @Entry(category = GENERAL_ENHANCEMENTS, isSlider = true, min = 0, max = 100)
    public static double fullbrightStrength = 100.0;

    @Comment(category = GENERAL_ENHANCEMENTS, centered = true)
    public static Comment generalHeader;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean noDoubleSneak = true;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean disableResourcePackCompatibilityWarning = true;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean hideItemFrames = false;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static ConfirmDisconnectMode confirmDisconnect = ConfirmDisconnectMode.OFF;

    @Entry(category = GENERAL_ENHANCEMENTS)
    public static boolean hideTextureErrors = false;

    /** Removes dev-only options from the config UI outside a development environment. */
    public static void hideDevOnlyEntries(String modId) {
        entries.remove(modId + ":hideTextureErrors");
    }

    /** Changes the theme from outside the config screen, see {@link #saveValue}. */
    public static void setMenuTheme(UiThemeMode mode, boolean configScreenOpen) {
        menuTheme = mode;
        saveValue("menuTheme", mode, configScreenOpen);
    }

    /** Shows the Inventory Buttons from outside the config screen, see {@link #saveValue}. */
    public static void turnOnInventoryButtons(boolean configScreenOpen) {
        if (!enableInventoryButtons) {
            enableInventoryButtons = true;
            saveValue("enableInventoryButtons", true, configScreenOpen);
        }
    }

    /**
     * Saves that the Inventory Buttons are on while the config screen is open in the background, which would
     * otherwise go back to the saved value if it is closed without Done. Its other changes stay unsaved.
     */
    public static void keepInventoryButtonsOn() {
        Path file = configInstances.get(SkyblockEnhancements.MOD_ID).getJsonFilePath();
        AtomicFiles.executeAsync(() -> {
            try {
                JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                saved.addProperty("enableInventoryButtons", true);
                AtomicFiles.writeJson(file, saved);
            } catch (IOException | RuntimeException e) {
                SkyblockEnhancements.LOGGER.warn("Could not save that the inventory buttons are on", e);
            }
        });
    }

    /**
     * While the config screen is open in the background it keeps its own copy of every value, so there
     * this is one more change to confirm with Done.
     */
    private static void saveValue(String field, Object value, boolean configScreenOpen) {
        EntryInfo entry = entries.get(SkyblockEnhancements.MOD_ID + ":" + field);
        if (entry != null) {
            entry.setValue(value);
        }
        if (!configScreenOpen) {
            write(SkyblockEnhancements.MOD_ID);
        }
    }

    /** The on/off settings of every mod that uses MidnightLib, in the order of their config screens. */
    public static List<EntryInfo> booleanEntries() {
        return entries.values().stream().filter(SkyblockEnhancementsConfig::isBoolean).toList();
    }

    /** {@code key} is {@code <mod id>:<field name>}. Null if there is no such on/off setting. */
    public static EntryInfo findBooleanEntry(String key) {
        EntryInfo entry = entries.get(key);
        return entry != null && isBoolean(entry) ? entry : null;
    }

    private static boolean isBoolean(EntryInfo entry) {
        return entry.entry != null && entry.field.getType() == boolean.class;
    }

    @Override
    public void onTabInit(String tabName, MidnightConfigListWidget list, MidnightConfigScreen screen) {
        if (SKYBLOCK_ENHANCEMENTS.equals(tabName)) {
            int buttonX = Math.max(12, screen.width - 185);
            Button openEditor = Button.builder(
                            Component.translatable("skyblock_enhancements.midnightconfig.openButtonEditor.button"),
                            _ -> InventoryButtons.openEditor(screen))
                    .bounds(buttonX, 0, 150, 20)
                    .build();
            if (Minecraft.getInstance().player == null) {
                openEditor.active = false;
                openEditor.setTooltip(Tooltip.create(
                        Component.translatable("skyblock_enhancements.midnightconfig.openButtonEditor.not_in_game")));
            }
            list.addButton(
                    List.of(openEditor),
                    Component.translatable("skyblock_enhancements.midnightconfig.openButtonEditor"),
                    null);
        }
    }
}
