package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonLayout.ScreenGeometry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.github.kd_gaming1.skyblockenhancements.util.KeybindCategories;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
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
    static final int RECIPE_BOOK_CLEARANCE = 177;
    static final int EFFECTS_GAP = 2;
    static final int EFFECTS_COMPACT_WIDTH = 32;
    static final int EFFECTS_FULL_THRESHOLD = 120;
    private static final int EFFECTS_TEXT_PAD = 7;
    /** How far the creative inventory's tabs stick out, less a bit so buttons sit closer to them. */
    private static final int CREATIVE_TAB_HEIGHT = 25;

    private static ButtonStore store;
    private static KeyMapping openEditorKey;
    private static final ButtonLayout.Cache LAYOUT_CACHE = new ButtonLayout.Cache();
    private static final ClickDebouncer CLICK_DEBOUNCER = new ClickDebouncer(CLICK_DEBOUNCE_NANOS);

    private static String feedbackButtonId;
    private static Component feedbackLine;
    private static long feedbackExpiresNanos;

    private static int cachedEffectsTick = Integer.MIN_VALUE;
    private static int cachedEffectsAvailable = -1;
    private static int cachedEffectsCount = -1;
    private static int cachedEffectsClearance;

    private InventoryButtons() {}

    public static void init() {
        Path file = FabricLoader.getInstance()
                .getConfigDir()
                .resolve(SkyblockEnhancements.MOD_ID)
                .resolve(ButtonStore.FILE_NAME);
        store = new ButtonStore(file);
        store.load();
        RecentMenus.init(file.resolveSibling(RecentMenus.FILE_NAME));

        openEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skyblock_enhancements.open_button_editor",
                InputConstants.UNKNOWN.getValue(),
                KeybindCategories.GENERAL));
        ClientTickEvents.END_CLIENT_TICK.register(InventoryButtons::onEndTick);
    }

    private static void onEndTick(Minecraft client) {
        if (openEditorKey == null) {
            return;
        }
        if (!SkyblockEnhancementsConfig.modEnabled) {
            while (openEditorKey.consumeClick()) {}
            return;
        }
        boolean pressed = false;
        while (openEditorKey.consumeClick()) {
            pressed = true;
        }
        if (pressed && client.gui.screen() == null) {
            openEditor(null);
        }
    }

    /**
     * Opens the editor, or does nothing outside a world: vanilla only binds item components once a
     * world or server has loaded, so building icon stacks on the title screen would crash.
     */
    public static void openEditor(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (store == null || client.player == null) {
            return;
        }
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

    public static void notifyStoreUpdated() {
        LAYOUT_CACHE.invalidate();
        ButtonIcons.clearCache();
        ButtonRenderer.clearCache();
        clearFeedback();
    }

    public static boolean isEnabled() {
        return SkyblockEnhancementsConfig.modEnabled
                && SkyblockEnhancementsConfig.enableInventoryButtons
                && store != null;
    }

    public static ButtonStore getStore() {
        return store;
    }

    public static List<Preset> getPresets() {
        return store != null ? store.getPresets() : List.of();
    }

    public static Preset switchPreset(String idOrName) {
        if (store == null) {
            return null;
        }
        Preset switched = store.switchPreset(idOrName);
        if (switched != null) {
            LAYOUT_CACHE.invalidate();
            ButtonRenderer.clearCache();
            clearFeedback();
        }
        return switched;
    }

    public static void clearTransientState() {
        CLICK_DEBOUNCER.reset();
        clearFeedback();
        cachedEffectsTick = Integer.MIN_VALUE;
        LAYOUT_CACHE.invalidate();
        ButtonRenderer.clearCache();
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
        if (!isEnabled()) {
            return;
        }
        Preset preset = store.getActivePreset();
        if (preset == null || preset.buttons().isEmpty()) {
            return;
        }
        List<ResolvedButton> resolved = resolveForScreen(
                screen, preset, leftPos, topPos, imageWidth, imageHeight);
        if (resolved.isEmpty()) {
            return;
        }

        String activeFeedbackId = null;
        Component activeFeedbackLine = null;
        if (feedbackButtonId != null) {
            if (System.nanoTime() < feedbackExpiresNanos) {
                activeFeedbackId = feedbackButtonId;
                activeFeedbackLine = feedbackLine;
            } else {
                clearFeedback();
            }
        }

        ButtonRenderer.render(
                graphics,
                Minecraft.getInstance().font,
                store.getRevision(),
                resolved,
                mouseX,
                mouseY,
                activeFeedbackId,
                activeFeedbackLine);
    }

    public static boolean handleClick(
            AbstractContainerScreen<?> screen,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            MouseButtonEvent event) {
        if (!isEnabled()) {
            return false;
        }
        Preset preset = store.getActivePreset();
        if (preset == null || preset.buttons().isEmpty()) {
            return false;
        }
        List<ResolvedButton> resolved = resolveForScreen(
                screen, preset, leftPos, topPos, imageWidth, imageHeight);
        if (resolved.isEmpty()) {
            return false;
        }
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

    private static List<ResolvedButton> resolveForScreen(
            AbstractContainerScreen<?> screen,
            Preset preset,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight) {
        int recipeBookWidth = detectRecipeBookWidth(screen, leftPos, imageWidth);
        int effectsWidth = detectEffectsColumnWidth(screen, leftPos, imageWidth);
        ScreenGeometry geometry = new ScreenGeometry(
                screen.width,
                screen.height,
                leftPos,
                topPos,
                imageWidth,
                imageHeight,
                recipeBookWidth,
                effectsWidth,
                screen instanceof CreativeModeInventoryScreen ? CREATIVE_TAB_HEIGHT : 0,
                screen instanceof InventoryScreen)
                .withMenuTitle(GuiContext.getTitle(screen).orElse(""));
        return LAYOUT_CACHE.getOrResolve(store.getRevision(), preset, geometry);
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

        int tick = client.player.tickCount;
        int count = effects.size();
        if (tick == cachedEffectsTick && available == cachedEffectsAvailable && count == cachedEffectsCount) {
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

        cachedEffectsTick = tick;
        cachedEffectsAvailable = available;
        cachedEffectsCount = count;
        cachedEffectsClearance = EFFECTS_GAP + widest;
        return cachedEffectsClearance;
    }

    private static Component formatEffectName(MobEffectInstance effect) {
        MutableComponent name = effect.getEffect().value().getDisplayName().copy();
        int amp = effect.getAmplifier();
        if (amp >= 1 && amp <= 9) {
            name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + (amp + 1)));
        }
        return name;
    }

    static void showButtonFeedback(String buttonId, Component line) {
        feedbackButtonId = buttonId;
        feedbackLine = line;
        feedbackExpiresNanos = System.nanoTime() + TOOLTIP_FEEDBACK_NANOS;
    }

    private static void clearFeedback() {
        feedbackButtonId = null;
        feedbackLine = null;
        feedbackExpiresNanos = 0L;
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
