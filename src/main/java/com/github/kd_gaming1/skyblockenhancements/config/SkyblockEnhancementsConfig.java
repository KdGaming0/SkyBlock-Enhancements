package com.github.kd_gaming1.skyblockenhancements.config;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect.ConfirmDisconnectMode;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.EnchantTooltipMode;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.NotMaxedLevelTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.CursorFilterMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockCornerPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.LockedDropMode;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindLineStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotBindVisibility;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLook;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll.HorizontalScrollMode;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.util.ItemRarity;
import com.github.kdgaming0.enhancedui.UiColor;
import com.github.kdgaming0.enhancedui.UiThemeMode;
import com.google.gson.JsonObject;
import eu.midnightdust.lib.config.EntryInfo;
import eu.midnightdust.lib.config.MidnightConfig;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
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

    // The hidden ones are changed in the slot editor, see SlotLook.

    @Hidden
    @Entry
    public static LockCornerPosition lockCornerPosition = LockCornerPosition.TOP_LEFT;

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static LockedDropMode dropLockedItemsWithQ = LockedDropMode.IN_DUNGEONS;

    @Hidden
    @Entry
    public static boolean showLockedSlotTint = false;

    @Hidden
    @Entry
    public static String lockedSlotTintColor = "#FF5555";

    @Entry(category = SKYBLOCK_ENHANCEMENTS)
    public static boolean enableSlotBinding = true;

    @Hidden
    @Entry
    public static SlotBindVisibility slotBindOutlineVisibility = SlotBindVisibility.ACTIVE_ONLY;

    @Hidden
    @Entry
    public static SlotBindVisibility slotBindLineVisibility = SlotBindVisibility.ALWAYS;

    @Hidden
    @Entry
    public static boolean slotBindHoveredLines = true;

    @Hidden
    @Entry
    public static SlotBindLineStyle slotBindLineStyle = SlotBindLineStyle.STRAIGHT;

    @Hidden
    @Entry
    public static float slotBindLineWidth = 1f;

    @Hidden
    @Entry
    public static boolean slotBindDashedLines = false;

    @Hidden
    @Entry
    public static int slotBindDashLength = 4;

    @Hidden
    @Entry
    public static boolean slotBindGradientLines = true;

    @Hidden
    @Entry
    public static boolean slotBindMatchItemRarity = false;

    @Hidden
    @Entry
    public static String slotBindSourceColor = "#55FF55";

    @Hidden
    @Entry
    public static String slotBindTargetColor = "#5555FF";

    @Hidden
    @Entry
    public static String slotBindLineColor = "#FFFFFF";

    @Hidden
    @Entry
    public static boolean slotManageSounds = true;

    /** Gets its button from {@link #withEditorButton}. */
    @Comment(category = SKYBLOCK_ENHANCEMENTS)
    public static Comment openSlotEditor;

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

    /** Gets its button from {@link #withEditorButton}. */
    @Condition(requiredOption = "enableInventoryButtons", requiredValue = "true")
    @Comment(category = SKYBLOCK_ENHANCEMENTS)
    public static Comment openButtonEditor;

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
    public static Comment priceTooltipHeader;

    @Entry(category = TOOLTIP_ENHANCEMENTS)
    public static boolean enablePriceTooltips = true;

    /** Gets its button from {@link #withEditorButton}. */
    @Condition(requiredOption = "enablePriceTooltips", requiredValue = "true")
    @Comment(category = TOOLTIP_ENHANCEMENTS)
    public static Comment openPriceEditor;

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

    /** MidnightLib does not list hidden settings, but Inventory Buttons can still switch these. */
    private static final Map<String, EntryInfo> EDITOR_TOGGLES =
            editorToggles("showLockedSlotTint", "slotBindMatchItemRarity", "slotManageSounds");

    private static Map<String, EntryInfo> editorToggles(String... fields) {
        Map<String, EntryInfo> toggles = new LinkedHashMap<>();
        for (String field : fields) {
            try {
                toggles.put(
                        SkyblockEnhancements.MOD_ID + ":" + field,
                        new EntryInfo(SkyblockEnhancementsConfig.class.getField(field), SkyblockEnhancements.MOD_ID));
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }
        return toggles;
    }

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

    /** Shows the item prices after their look was saved, see {@link #saveValue}. */
    public static void turnOnPriceTooltips(boolean configScreenOpen) {
        if (!enablePriceTooltips) {
            enablePriceTooltips = true;
            saveValue("enablePriceTooltips", true, configScreenOpen);
        }
        if (configScreenOpen) {
            keepOn("enablePriceTooltips");
        }
    }

    /**
     * Saves that the Inventory Buttons are on while the config screen is open in the background, which would
     * otherwise go back to the saved value if it is closed without Done. Its other changes stay unsaved.
     */
    public static void keepInventoryButtonsOn() {
        keepOn("enableInventoryButtons");
    }

    /**
     * Saves the settings from the slot editor. {@code locksAdded} and {@code bindsAdded} turn those features on, as
     * the player would not see what they just made otherwise.
     */
    public static void saveSlotLook(
            SlotLook look, boolean locksAdded, boolean bindsAdded, boolean configScreenOpen) {
        enableSlotLocking |= locksAdded;
        enableSlotBinding |= bindsAdded;
        dropLockedItemsWithQ = look.dropMode();
        lockCornerPosition = look.corner();
        showLockedSlotTint = look.tint();
        lockedSlotTintColor = UiColor.toHex(look.tintColor(), true);
        slotBindOutlineVisibility = look.outlines();
        slotBindLineVisibility = look.lines();
        slotBindHoveredLines = look.hoveredLines();
        slotBindLineStyle = look.lineShape().style();
        slotBindLineWidth = look.lineShape().width();
        slotBindDashedLines = look.lineShape().dashed();
        slotBindDashLength = look.lineShape().dashLength();
        slotBindGradientLines = look.gradient();
        slotBindMatchItemRarity = look.matchRarity();
        slotBindSourceColor = UiColor.toHex(look.sourceColor(), true);
        slotBindTargetColor = UiColor.toHex(look.targetColor(), true);
        slotBindLineColor = UiColor.toHex(look.lineColor(), true);
        slotManageSounds = look.sounds();

        Map<String, Object> visible = new LinkedHashMap<>();
        if (locksAdded) {
            visible.put("enableSlotLocking", true);
        }
        if (bindsAdded) {
            visible.put("enableSlotBinding", true);
        }
        visible.put("dropLockedItemsWithQ", dropLockedItemsWithQ);
        visible.forEach(SkyblockEnhancementsConfig::setEntry);
        if (configScreenOpen) {
            Map<String, Object> values = hiddenValues();
            values.putAll(visible);
            keep(values);
        } else {
            write(SkyblockEnhancements.MOD_ID);
        }
    }

    /** All settings that are only in the slot editor. */
    private static Map<String, Object> hiddenValues() {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Field field : SkyblockEnhancementsConfig.class.getFields()) {
            if (field.isAnnotationPresent(Hidden.class)) {
                try {
                    values.put(field.getName(), field.get(null));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return values;
    }

    private static void keepOn(String field) {
        keep(Map.of(field, true));
    }

    /** Saves only these values, while the config screen has others that may never be confirmed. */
    private static void keep(Map<String, Object> values) {
        Path file = configInstances.get(SkyblockEnhancements.MOD_ID).getJsonFilePath();
        AtomicFiles.executeAsync(() -> {
            try {
                // Not a JsonFile, as this one belongs to MidnightLib and must never be moved aside.
                JsonObject saved = AtomicFiles.prettyGson().fromJson(AtomicFiles.readString(file), JsonObject.class);
                values.forEach((field, value) -> saved.add(field, AtomicFiles.prettyGson().toJsonTree(value)));
                AtomicFiles.writeJson(file, saved);
            } catch (IOException | RuntimeException e) {
                SkyblockEnhancements.LOGGER.warn("Could not save {}", values.keySet(), e);
            }
        });
    }

    /**
     * While the config screen is open in the background it keeps its own copy of every value, so there
     * this is one more change to confirm with Done.
     */
    private static void saveValue(String field, Object value, boolean configScreenOpen) {
        setEntry(field, value);
        if (!configScreenOpen) {
            write(SkyblockEnhancements.MOD_ID);
        }
    }

    private static void setEntry(String field, Object value) {
        EntryInfo entry = entries.get(SkyblockEnhancements.MOD_ID + ":" + field);
        if (entry != null) {
            entry.setValue(value);
        }
    }

    /** The on/off settings of every mod that uses MidnightLib, in the order of their config screens. */
    public static List<EntryInfo> booleanEntries() {
        return Stream.concat(EDITOR_TOGGLES.values().stream(), entries.values().stream())
                .filter(SkyblockEnhancementsConfig::isBoolean)
                .toList();
    }

    /** {@code key} is {@code <mod id>:<field name>}. Null if there is no such on/off setting. */
    public static EntryInfo findBooleanEntry(String key) {
        EntryInfo entry = entries.getOrDefault(key, EDITOR_TOGGLES.get(key));
        return entry != null && isBoolean(entry) ? entry : null;
    }

    private static boolean isBoolean(EntryInfo entry) {
        return entry.entry != null && entry.field.getType() == boolean.class;
    }

    /**
     * The widgets of a row in the config screen. MidnightLib only has text in the rows of comments, so those that
     * open an editor get their button here.
     */
    public static List<AbstractWidget> withEditorButton(EntryInfo info, List<AbstractWidget> widgets, int screenWidth) {
        if (info == null || !SkyblockEnhancements.MOD_ID.equals(info.modid)) {
            return widgets;
        }
        return switch (info.fieldName) {
            case "openButtonEditor" -> List.of(editorButton(info, screenWidth, InventoryButtons::openEditor));
            case "openSlotEditor" -> List.of(editorButton(info, screenWidth, SlotManager::openEditor));
            case "openPriceEditor" -> List.of(editorButton(info, screenWidth, PriceTooltip::openEditor));
            default -> widgets;
        };
    }

    private static Button editorButton(EntryInfo info, int screenWidth, Consumer<Screen> open) {
        Minecraft client = Minecraft.getInstance();
        Button button = Button.builder(
                        Component.translatable(info.translationKey + ".button"), _ -> open.accept(client.gui.screen()))
                .bounds(screenWidth - 185, 0, 150, 20) // Where MidnightLib has its own.
                .build();
        if (client.player == null) {
            button.active = false;
            button.setTooltip(Tooltip.create(Component.translatable(info.translationKey + ".not_in_game")));
        }
        return button;
    }
}
