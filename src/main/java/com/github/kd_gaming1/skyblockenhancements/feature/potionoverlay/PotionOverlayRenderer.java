package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import java.lang.ref.WeakReference;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Renders configurable tinted overlays on toggleable slots in Hypixel SkyBlock's
 * "Toggle Potion Effects" and "Personal ... Compactor" container GUIs.
 *
 * <p>Lore parsing runs only when the screen instance or {@link AbstractContainerMenu#getStateId()}
 * changes; per-frame rendering performs cheap early-outs and a single bitset lookup per slot.
 */
public final class PotionOverlayRenderer {

    private static final String POTION_TITLE_MARKER = "Toggle Potion Effects";
    private static final String COMPACTOR_PREFIX = "Personal";
    private static final String COMPACTOR_SUFFIX = "Compactor";
    private static final int DEFAULT_ENABLED_RGB = 0x44FF44;
    private static final int DEFAULT_DISABLED_RGB = 0xFF4444;

    private static final PotionOverlayCache CACHE = new PotionOverlayCache();
    private static final WeakReference<AbstractContainerScreen<?>> EMPTY_SCREEN_REF = new WeakReference<>(null);

    // Cached screen-support check so non-matching GUIs exit in a single reference comparison.
    private static WeakReference<AbstractContainerScreen<?>> lastScreenRef = EMPTY_SCREEN_REF;
    private static boolean lastScreenSupported;
    private static int frameAlpha;

    // Cached parsed config colors.
    private static String cachedEnabledHex;
    private static int cachedEnabledRgb = DEFAULT_ENABLED_RGB;
    private static String cachedDisabledHex;
    private static int cachedDisabledRgb = DEFAULT_DISABLED_RGB;

    private PotionOverlayRenderer() {}

    /** Releases all cached screen and slot ItemStack references (e.g. on disconnect or disable). */
    public static void clearCache() {
        CACHE.clear();
        lastScreenRef = EMPTY_SCREEN_REF;
        lastScreenSupported = false;
    }

    /**
     * Returns {@code true} if {@code title} is a container GUI supported by this overlay
     * (Toggle Potion Effects or Personal Compactors).
     */
    static boolean isSupportedTitle(String title) {
        if (title == null || title.isEmpty()) {
            return false;
        }
        return title.contains(POTION_TITLE_MARKER)
                || (title.contains(COMPACTOR_PREFIX) && title.contains(COMPACTOR_SUFFIX));
    }

    /**
     * Fast per-screen gate so batch callers (e.g. MC 26.4 {@code extractSlots}) can skip iterating
     * slot widgets entirely when the overlay is disabled or the screen is unsupported.
     */
    public static boolean shouldRender(AbstractContainerScreen<?> screen) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.enablePotionOverlay) {
            return false;
        }
        int alpha = Math.clamp(SkyblockEnhancementsConfig.potionOverlayAlpha, 0, 255);
        if (alpha == 0 || !isSupportedScreen(screen)) {
            return false;
        }
        frameAlpha = alpha;
        return true;
    }

    /**
     * Called from {@code PotionOverlayMixin} for each rendered container slot.
     */
    public static void render(GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot) {
        render(graphics, screen, slot, slot.x, slot.y);
    }

    /**
     * Called from {@code PotionOverlayMixin} for each rendered container slot at the given coordinates.
     */
    public static void render(
            GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot, int x, int y) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enablePotionOverlay
                || slot.container instanceof Inventory) {
            return;
        }
        int alpha = Math.clamp(SkyblockEnhancementsConfig.potionOverlayAlpha, 0, 255);
        if (alpha == 0 || !isSupportedScreen(screen) || slot.getItem().isEmpty()) {
            return;
        }

        renderResolved(graphics, screen, slot, x, y, alpha);
    }

    /**
     * Renders a single slot after {@link #shouldRender(AbstractContainerScreen)} has already returned
     * {@code true} for this frame.
     */
    public static void renderVerified(
            GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot, int x, int y) {
        if (slot.container instanceof Inventory || slot.getItem().isEmpty()) {
            return;
        }
        renderResolved(graphics, screen, slot, x, y, frameAlpha);
    }

    private static void renderResolved(
            GuiGraphicsExtractor graphics, AbstractContainerScreen<?> screen, Slot slot, int x, int y, int alpha) {
        PotionStatus status = resolveStatus(screen, slot);
        if (status == PotionStatus.NONE) {
            return;
        }

        int rgb = status == PotionStatus.ENABLED ? cachedEnabledRgb() : cachedDisabledRgb();
        graphics.fill(x, y, x + 16, y + 16, (alpha << 24) | rgb);
    }

    private static boolean isSupportedScreen(AbstractContainerScreen<?> screen) {
        if (lastScreenRef.get() == screen) {
            return lastScreenSupported;
        }
        boolean supported = isSupportedTitle(GuiContext.getTitleOrNull(screen));
        if (!supported && lastScreenSupported) {
            // Release strong ItemStack refs as soon as the player leaves a supported GUI.
            CACHE.clear();
        }
        lastScreenRef = new WeakReference<>(screen);
        lastScreenSupported = supported;
        return supported;
    }

    private static int cachedEnabledRgb() {
        String hex = SkyblockEnhancementsConfig.enabledPotionOverlayColor;
        if (!Objects.equals(hex, cachedEnabledHex)) {
            cachedEnabledHex = hex;
            cachedEnabledRgb = ColorUtil.parseRgb(hex, DEFAULT_ENABLED_RGB);
        }
        return cachedEnabledRgb;
    }

    private static int cachedDisabledRgb() {
        String hex = SkyblockEnhancementsConfig.disabledPotionOverlayColor;
        if (!Objects.equals(hex, cachedDisabledHex)) {
            cachedDisabledHex = hex;
            cachedDisabledRgb = ColorUtil.parseRgb(hex, DEFAULT_DISABLED_RGB);
        }
        return cachedDisabledRgb;
    }

    private static PotionStatus resolveStatus(AbstractContainerScreen<?> screen, Slot slot) {
        int slotIndex = slot.index;
        ItemStack stack = slot.getItem();
        if (slotIndex < 0 || slotIndex >= PotionOverlayCache.CAPACITY) {
            return classifyStack(stack);
        }
        AbstractContainerMenu menu = screen.getMenu();
        int stateId = menu.getStateId();
        PotionStatus cached = CACHE.getIfCached(screen, stateId, slotIndex, stack);
        if (cached != null) {
            return cached;
        }
        return CACHE.get(
                screen,
                stateId,
                slotIndex,
                menu.slots.size(),
                stack,
                i -> menu.getSlot(i).getItem(),
                i -> classifyMenuSlot(menu.getSlot(i)));
    }

    private static PotionStatus classifyMenuSlot(Slot slot) {
        return slot.container instanceof Inventory ? PotionStatus.NONE : classifyStack(slot.getItem());
    }

    private static PotionStatus classifyStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return PotionStatus.NONE;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return PotionStatus.NONE;
        }
        for (Component line : lore.lines()) {
            PotionStatus status = PotionStatus.classifyLine(line.getString());
            if (status != PotionStatus.NONE) {
                return status;
            }
        }
        return PotionStatus.NONE;
    }
}
