package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.SkyblockItemCatalog;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ScreenGeometry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.MenuRegex;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.RecentMenus;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ConversionMessage;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.InventoryButtonsMod;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.KeybindCategories;
import com.mojang.blaze3d.platform.InputConstants;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

/**
 * Lifecycle facade, hit-testing, click debounce, and layout panel detection for Inventory Buttons.
 * Clicked actions run in {@link ButtonActions}.
 */
public final class InventoryButtons {

    public static final long CLICK_DEBOUNCE_NANOS = 200_000_000L;
    private static final long TOOLTIP_FEEDBACK_NANOS = 1_500_000_000L;

    /** Vanilla Recipe Book width (147px panel + 28px side tabs + 2px gap). */
    public static final int RECIPE_BOOK_CLEARANCE = 177;
    public static final int EFFECTS_GAP = 2;
    public static final int EFFECTS_COMPACT_WIDTH = 32;
    public static final int EFFECTS_FULL_THRESHOLD = 120;
    private static final int EFFECTS_TEXT_PAD = 7;
    /** How far the creative inventory's tabs stick out, less a bit so buttons sit closer to them. */
    private static final int CREATIVE_TAB_HEIGHT = 25;

    private static Path configFolder;
    private static ButtonStore store;
    private static boolean storeLoaded;
    private static KeyMapping openEditorKey;
    private static final ButtonLayout.Cache LAYOUT_CACHE = new ButtonLayout.Cache();
    private static final ClickDebouncer CLICK_DEBOUNCER = new ClickDebouncer(CLICK_DEBOUNCE_NANOS);

    /** A line shown for a moment in the tooltip of the button that was clicked, or null. */
    private static Feedback feedback;

    private record Feedback(String buttonId, Component line, long expiresNanos) {}

    private static int cachedEffectsAvailable = -1;
    private static int cachedEffectsCount = -1;
    private static long cachedEffectsSignature = Long.MIN_VALUE;
    private static int cachedEffectsClearance;

    private InventoryButtons() {}

    public static void init() {
        configFolder = FabricLoader.getInstance().getConfigDir();
        Path file = configFolder.resolve(SkyblockEnhancements.MOD_ID).resolve(ButtonStore.FILE_NAME);
        store = new ButtonStore(file, InventoryButtons::sayThatSavingFailed);
        // Load eagerly only when enabled or when an un-migrated Inventory Buttons mod folder exists.
        if (SkyblockEnhancementsConfig.enableInventoryButtons
                || (Files.notExists(file) && Files.isDirectory(configFolder.resolve(InventoryButtonsMod.MOD_ID)))) {
            ensureStoreLoaded();
        }
        HypixelLocationState.onIslandChange(newIsland -> {
            if (storeLoaded && store != null) {
                store.setIsland(newIsland);
            }
        });
        RecentMenus.init(file.resolveSibling(RecentMenus.FILE_NAME));
        ButtonIcons.init();

        openEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skyblock_enhancements.open_button_editor",
                InputConstants.UNKNOWN.getValue(),
                KeybindCategories.GENERAL));
        ClientTickEvents.END_CLIENT_TICK.register(InventoryButtons::onEndTick);
        // Fabric can fire this on the network thread, while the render thread uses the caches.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(InventoryButtons::clearTransientState));
    }

    /** In the chat, since the editor has closed by then. Can be called on any thread. */
    private static void sayThatSavingFailed() {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (client.player != null) {
                client.player.sendSystemMessage(
                        Component.translatable("skyblock_enhancements.invbuttons.save_failed")
                                .withStyle(ChatFormatting.RED));
            }
        });
    }

    private static void ensureStoreLoaded() {
        if (!storeLoaded && store != null) {
            storeLoaded = true;
            store.load(() -> createFirstLayout(configFolder));
            store.setIsland(HypixelLocationState.getIsland());
        }
    }

    /**
     * The layout for the first start: what the player had in the mod Inventory Buttons, shown only if it was
     * there too, or otherwise the starter preset. That one waits until the player turns the buttons on.
     */
    private static StoreData createFirstLayout(Path configFolder) {
        InventoryButtonsMod.Converted converted = null;
        try {
            // SkyBlock items are not loaded yet, and that mod saves their heads instead of their ids.
            converted = new InventoryButtonsMod(configFolder)
                    .convert(new ImportedIcons(SkyblockItemCatalog::isMinecraftItem, _ -> null));
        } catch (RuntimeException e) {
            SkyblockEnhancements.LOGGER.error("Could not convert the buttons of Inventory Buttons", e);
        }
        if (converted == null) {
            return ButtonStore.createDefaultStoreData();
        }
        SkyblockEnhancements.LOGGER.info(
                "Converted {} button(s) in {} preset(s) from Inventory Buttons",
                converted.buttons(),
                converted.presets());
        if (converted.enabled()) {
            turnOn();
        }
        ConversionMessage.showAfterJoining(
                converted, FabricLoader.getInstance().isModLoaded(InventoryButtonsMod.MOD_ID));
        return converted.data();
    }

    /** They are off until the player asks for them. */
    public static void turnOn() {
        SkyblockEnhancementsConfig.turnOnInventoryButtons(false);
    }

    private static void onEndTick(Minecraft client) {
        boolean pressed = false;
        while (openEditorKey.consumeClick()) {
            pressed = true;
        }
        if (pressed && SkyblockEnhancementsConfig.modEnabled && client.gui.screen() == null) {
            openEditor(null);
        }
    }

    /**
     * Opens the editor and turns the buttons on, or does nothing outside a world: vanilla only binds item components once a
     * world or server has loaded, so building icon stacks on the title screen would crash.
     */
    public static void openEditor(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (store == null || client.player == null) {
            return;
        }
        ensureStoreLoaded();
        SkyblockEnhancementsConfig.turnOnInventoryButtons(parent instanceof MidnightConfigScreen);
        closeOpenContainer();
        client.gui.setScreen(new ButtonEditorScreen(parent));
    }

    /**
     * Call this before replacing a container with another screen. The server would still have it open
     * otherwise, and closing it later would also close the new screen and lose unsaved edits.
     */
    public static void closeOpenContainer() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null
                && (client.gui.screen() instanceof AbstractContainerScreen<?>
                        || client.player.containerMenu != client.player.inventoryMenu)) {
            client.player.closeContainer();
        }
    }

    /** Replaces the whole layout with one from the editor, which was opened with {@code openedPresetId}. */
    public static void saveLayout(StoreData layout, String openedPresetId) {
        ensureStoreLoaded();
        store.saveEdited(layout, openedPresetId);
        CustomIcons.release();
        feedback = null;
    }

    public static boolean isEnabled() {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableInventoryButtons
                || store == null) {
            return false;
        }
        if (!storeLoaded) {
            ensureStoreLoaded();
        }
        return true;
    }

    public static ButtonStore getStore() {
        ensureStoreLoaded();
        return store;
    }

    public static List<Preset> getPresets() {
        ensureStoreLoaded();
        return store != null ? store.getPresets() : List.of();
    }

    public static Preset switchPreset(String idOrName) {
        if (store == null) {
            return null;
        }
        ensureStoreLoaded();
        Preset switched = store.switchPreset(idOrName);
        if (switched != null) {
            feedback = null;
        }
        return switched;
    }

    public static void clearTransientState() {
        CLICK_DEBOUNCER.reset();
        feedback = null;
        cachedEffectsAvailable = -1;
        cachedEffectsCount = -1;
        cachedEffectsSignature = Long.MIN_VALUE;
        LAYOUT_CACHE.clear();
        ButtonRenderer.clearCache();
        CustomIcons.release();
        MenuRegex.clearCache();
        SkyblockItemCatalog.releaseIfLoaded();
    }

    public static void render(
            AbstractContainerScreen<?> screen,
            GuiGraphicsExtractor graphics,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            int mouseX,
            int mouseY) {
        List<ResolvedButton> resolved =
                resolveForScreen(screen, leftPos, topPos, imageWidth, imageHeight);
        if (!resolved.isEmpty()) {
            ButtonRenderer.render(
                    graphics, Minecraft.getInstance().font, store.getRevision(), resolved, mouseX, mouseY);
        }
    }

    public static boolean handleClick(
            AbstractContainerScreen<?> screen,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            MouseButtonEvent event) {
        List<ResolvedButton> resolved =
                resolveForScreen(screen, leftPos, topPos, imageWidth, imageHeight);
        ResolvedButton hit = ButtonLayout.hitTest(resolved, event.x(), event.y());
        if (hit == null) {
            return false;
        }

        ShortcutButton button = hit.button();
        if (button.isDisabledUnknown()) {
            return true;
        }

        ClickTrigger trigger = resolveTrigger(event.button(), event.hasShiftDown());
        if (trigger == null) {
            return true;
        }
        ButtonAction action = button.actionFor(trigger);
        if (action != null && action.isSupported() && CLICK_DEBOUNCER.tryAcquire(System.nanoTime())) {
            ButtonActions.execute(screen, button, action);
        }
        return true;
    }

    static ClickTrigger resolveTrigger(int mouseButton, boolean shiftDown) {
        return switch (mouseButton) {
            case InputConstants.MOUSE_BUTTON_LEFT -> shiftDown ? ClickTrigger.SHIFT_LEFT : ClickTrigger.LEFT;
            case InputConstants.MOUSE_BUTTON_RIGHT -> shiftDown ? ClickTrigger.SHIFT_RIGHT : ClickTrigger.RIGHT;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> ClickTrigger.MIDDLE;
            default -> null;
        };
    }

    /** The name of a preset, or null if it does not exist. */
    static String resolvePresetDisplayName(String presetIdOrName) {
        Preset preset = store != null ? store.findPreset(presetIdOrName) : null;
        return preset != null ? preset.name() : null;
    }

    /** The buttons to show, which are none while the feature is off. */
    private static List<ResolvedButton> resolveForScreen(
            AbstractContainerScreen<?> screen, int leftPos, int topPos, int imageWidth, int imageHeight) {
        if (!isEnabled()) {
            return List.of();
        }
        Preset preset = store.visiblePreset();
        if (preset == null || preset.buttons().isEmpty()) {
            return List.of();
        }
        int recipeBookWidth = detectRecipeBookWidth(screen, leftPos, imageWidth);
        int effectsWidth = detectEffectsColumnWidth(screen, leftPos, imageWidth);
        String rawTitle = GuiContext.getTitleOrNull(screen);
        return LAYOUT_CACHE.getOrResolve(
                store.getRevision(),
                preset,
                screen.width,
                screen.height,
                leftPos,
                topPos,
                imageWidth,
                imageHeight,
                recipeBookWidth,
                effectsWidth,
                screen instanceof CreativeModeInventoryScreen ? CREATIVE_TAB_HEIGHT : 0,
                screen instanceof InventoryScreen,
                0,
                rawTitle != null ? rawTitle : "");
    }

    /**
     * Detects whether the vanilla Recipe Book panel is open by checking whether an
     * {@link AbstractRecipeBookScreen} shifted {@code leftPos} right of screen center.
     */
    private static int detectRecipeBookWidth(AbstractContainerScreen<?> screen, int leftPos, int imageWidth) {
        if (!(screen instanceof AbstractRecipeBookScreen<?>)) {
            return 0;
        }
        int centeredLeft = (screen.width - imageWidth) / 2;
        return leftPos > centeredLeft + 10 ? RECIPE_BOOK_CLEARANCE : 0;
    }

    /** Matches vanilla {@code EffectsInInventory} dynamic box width so buttons hug the widest active effect. */
    private static int detectEffectsColumnWidth(AbstractContainerScreen<?> screen, int leftPos, int imageWidth) {
        if (!(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)) {
            return 0;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return 0;
        }
        Collection<MobEffectInstance> effects = client.player.getActiveEffects();
        if (effects.isEmpty()) {
            return 0;
        }
        int available = screen.width - (leftPos + imageWidth + EFFECTS_GAP);
        if (available < EFFECTS_COMPACT_WIDTH) {
            return 0;
        }
        if (available < EFFECTS_FULL_THRESHOLD) {
            return EFFECTS_GAP + EFFECTS_COMPACT_WIDTH;
        }

        int count = effects.size();
        long signature = effectsSignature(effects);
        if (available == cachedEffectsAvailable
                && count == cachedEffectsCount
                && signature == cachedEffectsSignature) {
            return cachedEffectsClearance;
        }

        Font font = client.font;
        float tickrate = client.level != null ? client.level.tickRateManager().tickrate() : 20.0f;
        int maxWidth = available - EFFECTS_TEXT_PAD;
        int widest = EFFECTS_COMPACT_WIDTH;

        for (MobEffectInstance effect : effects) {
            int nameWidth = font.width(formatEffectName(effect));
            int durationWidth = font.width(MobEffectUtil.formatDuration(effect, 1.0f, tickrate));
            int boxWidth = Math.min(maxWidth, EFFECTS_COMPACT_WIDTH + Math.max(nameWidth, durationWidth) + EFFECTS_TEXT_PAD);
            widest = Math.max(widest, boxWidth);
        }

        cachedEffectsAvailable = available;
        cachedEffectsCount = count;
        cachedEffectsSignature = signature;
        cachedEffectsClearance = EFFECTS_GAP + widest;
        return cachedEffectsClearance;
    }

    private static long effectsSignature(Collection<MobEffectInstance> effects) {
        long hash = 17L;
        for (MobEffectInstance effect : effects) {
            int secs = effect.isInfiniteDuration() ? -1 : effect.getDuration() / 20;
            hash = hash * 31L + System.identityHashCode(effect.getEffect().value());
            hash = hash * 31L + effect.getAmplifier();
            hash = hash * 31L + secs;
        }
        return hash;
    }

    private static Component formatEffectName(MobEffectInstance effect) {
        Component base = effect.getEffect().value().getDisplayName();
        int amp = effect.getAmplifier();
        if (amp < 1 || amp > 9) {
            return base;
        }
        MutableComponent name = base.copy();
        return name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + (amp + 1)));
    }

    static void showButtonFeedback(String buttonId, Component line) {
        feedback = new Feedback(buttonId, line, System.nanoTime() + TOOLTIP_FEEDBACK_NANOS);
    }

    /** What the last click on this button did, or null if there is nothing to show anymore. */
    static Component feedbackFor(String buttonId) {
        Feedback current = feedback;
        if (current == null) {
            return null;
        }
        if (System.nanoTime() - current.expiresNanos() >= 0) {
            feedback = null;
            return null;
        }
        return current.buttonId().equals(buttonId) ? current.line() : null;
    }

    /** Monotonic click debouncer preventing accidental double-sends within {@code windowNanos}. */
    static final class ClickDebouncer {

        private final long windowNanos;
        private long lastAcceptedNanos = Long.MIN_VALUE;

        ClickDebouncer(long windowNanos) {
            this.windowNanos = Math.max(0L, windowNanos);
        }

        boolean tryAcquire(long nowNanos) {
            if (lastAcceptedNanos != Long.MIN_VALUE && (nowNanos - lastAcceptedNanos) < windowNanos) {
                return false;
            }
            lastAcceptedNanos = nowNanos;
            return true;
        }

        void reset() {
            lastAcceptedNanos = Long.MIN_VALUE;
        }
    }
}
