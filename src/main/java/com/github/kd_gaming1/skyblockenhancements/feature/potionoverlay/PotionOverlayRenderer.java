package com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import java.util.Optional;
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

    private PotionOverlayRenderer() {}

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
        if (!SkyblockEnhancementsConfig.enablePotionOverlay || slot.container instanceof Inventory) {
            return;
        }
        int alpha = Math.clamp(SkyblockEnhancementsConfig.potionOverlayAlpha, 0, 255);
        if (alpha == 0 || slot.getItem().isEmpty()) {
            return;
        }
        Optional<String> title = GuiContext.getTitle(screen);
        if (title.isEmpty() || !isSupportedTitle(title.get())) {
            return;
        }

        PotionStatus status = resolveStatus(screen, slot);
        if (status == PotionStatus.NONE) {
            return;
        }

        int rgb = status == PotionStatus.ENABLED
                ? ColorUtil.parseRgb(SkyblockEnhancementsConfig.enabledPotionOverlayColor, DEFAULT_ENABLED_RGB)
                : ColorUtil.parseRgb(SkyblockEnhancementsConfig.disabledPotionOverlayColor, DEFAULT_DISABLED_RGB);
        graphics.fill(x, y, x + 16, y + 16, (alpha << 24) | rgb);
    }

    private static PotionStatus resolveStatus(AbstractContainerScreen<?> screen, Slot slot) {
        int slotIndex = slot.index;
        if (slotIndex < 0 || slotIndex >= PotionOverlayCache.CAPACITY) {
            return classifyStack(slot.getItem());
        }
        AbstractContainerMenu menu = screen.getMenu();
        return CACHE.get(screen, menu.getStateId(), slotIndex, menu.slots.size(),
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
