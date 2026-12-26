package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import com.github.kd_gaming1.skyblockenhancements.util.ItemRarity;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Renders the slot-management overlay: padlock sprites, optional locked-slot tint, bound slot
 * outlines (with optional item-rarity color matching), hover-focused connecting lines, and a live
 * preview line while creating a bind.
 */
public final class SlotOverlayRenderer {

    private static final Identifier LOCK_SPRITE_TOP_LEFT =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "slot/padlock_topleft");
    private static final Identifier LOCK_SPRITE_TOP_RIGHT =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "slot/padlock_topright");
    private static final Identifier LOCK_SPRITE_BOTTOM_LEFT =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "slot/padlock_bottomleft");
    private static final Identifier LOCK_SPRITE_BOTTOM_RIGHT =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "slot/padlock_bottomright");

    private static final int OUTLINE_ALPHA = 0xCC;
    private static final int LOCK_TINT_ALPHA = 0x24;
    private static final int LINE_ALPHA_FULL = 0xEE;
    private static final int LINE_ALPHA_DIM = 0x4D;
    private static final int PENDING_RGB = 0x00FFFF;
    private static final int VALID_TARGET_RGB = 0x55FF55;
    private static final int FALLBACK_RGB = 0xFFFF00;
    private static final int LOCK_FALLBACK_RGB = 0xFF5555;

    private static final int INVENTORY_SLOT_COUNT = 41;
    private static final int HOTBAR_SLOT_COUNT = 9;

    // Reusable per-frame containerSlot -> Slot lookup table (cleared after renderLines).
    private static final Slot[] INVENTORY_SLOTS = new Slot[INVENTORY_SLOT_COUNT];

    // 2-way set-associative identity cache (64 sets x 2 ways = 128 entries) from ItemLore -> rarity RGB (-1 = none).
    private static final int RARITY_CACHE_SET_MASK = 63;
    private static final int RARITY_CACHE_SIZE = (RARITY_CACHE_SET_MASK + 1) * 2;
    @SuppressWarnings("unchecked")
    private static final WeakReference<ItemLore>[] LORE_REFS = new WeakReference[RARITY_CACHE_SIZE];
    private static final int[] LORE_RARITY_RGB = new int[RARITY_CACHE_SIZE];
    private static final byte[] LORE_SET_NEXT_WAY = new byte[RARITY_CACHE_SET_MASK + 1];

    // Cached parsed config colors (re-parsed only when the config string changes).
    private static String cachedLockTintHex;
    private static int cachedLockTintArgb;
    private static String cachedSourceHex;
    private static int cachedSourceRgb;
    private static String cachedTargetHex;
    private static int cachedTargetRgb;
    private static String cachedLineHex;
    private static int cachedLineRgb;

    // Frame-hoisted state for batch slot rendering (prepareSlotFrame -> renderPreparedSlot).
    private static boolean frameLockEnabled;
    private static boolean frameShowLockTint;
    private static int frameLockTintArgb;
    private static Identifier frameLockSprite;
    private static boolean frameBindEnabled;
    private static int frameActiveAnchor = -1;
    private static int framePulseAlpha;
    private static boolean frameShowBoundOutlines;

    private SlotOverlayRenderer() {}

    /** Clears cached lore rarity references (e.g. on disconnect). */
    public static void clearCache() {
        Arrays.fill(LORE_REFS, null);
    }

    /**
     * Computes frame-invariant state once before iterating slots in {@code extractSlots}.
     *
     * @return {@code true} if at least one lock or bind overlay can render this frame
     */
    public static boolean prepareSlotFrame(boolean inInventory) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SlotManager.isReady()) {
            return false;
        }
        frameLockEnabled = SkyblockEnhancementsConfig.enableSlotLocking && SlotManager.hasAnyLocksUnchecked();
        frameBindEnabled = inInventory && SkyblockEnhancementsConfig.enableSlotBinding;
        if (!frameLockEnabled && !frameBindEnabled) {
            return false;
        }
        if (frameLockEnabled) {
            frameShowLockTint = SkyblockEnhancementsConfig.showLockedSlotTint;
            if (frameShowLockTint) {
                frameLockTintArgb = cachedLockTintArgb();
            }
            frameLockSprite = lockSprite();
        }
        if (frameBindEnabled) {
            Integer anchor = SlotManager.getActiveBindAnchorSlot();
            if (anchor != null && (SlotManager.isEditKeyDown() || SlotManager.hasSwallowedEditPress())) {
                frameActiveAnchor = anchor;
                framePulseAlpha = pulseAlpha();
            } else {
                frameActiveAnchor = -1;
            }
            frameShowBoundOutlines = SlotManager.hasAnyBindingsUnchecked() && boundOutlinesVisible();
            if (frameActiveAnchor < 0 && !frameShowBoundOutlines) {
                frameBindEnabled = false;
            }
        } else {
            frameActiveAnchor = -1;
            frameShowBoundOutlines = false;
        }
        return frameLockEnabled || frameBindEnabled;
    }

    /** Renders lock tint, bind outlines, and padlock sprite using state hoisted by {@link #prepareSlotFrame}. */
    public static void renderPreparedSlot(
            GuiGraphicsExtractor graphics, Slot slot, Slot hoveredSlot, int x, int y) {
        if (!(slot.container instanceof Inventory)) {
            return;
        }
        int containerSlot = slot.getContainerSlot();
        boolean locked = frameLockEnabled && SlotManager.isLockedUnchecked(containerSlot);

        if (locked && frameShowLockTint) {
            graphics.fill(x, y, x + 16, y + 16, frameLockTintArgb);
        }

        if (frameBindEnabled) {
            boolean drewActiveOutline = false;
            if (frameActiveAnchor >= 0) {
                if (frameActiveAnchor == containerSlot) {
                    graphics.outline(x, y, 16, 16, (framePulseAlpha << 24) | PENDING_RGB);
                    drewActiveOutline = true;
                } else if (slot == hoveredSlot && isOppositeSide(frameActiveAnchor, containerSlot)) {
                    graphics.outline(x, y, 16, 16, (0xEE << 24) | VALID_TARGET_RGB);
                    drewActiveOutline = true;
                }
            }
            if (!drewActiveOutline && frameShowBoundOutlines) {
                if (SlotManager.hasBindingForSourceUnchecked(containerSlot)) {
                    int rgb = resolveSlotRgb(slot, true);
                    graphics.outline(x, y, 16, 16, (OUTLINE_ALPHA << 24) | rgb);
                } else if (SlotManager.isHotbarBoundUnchecked(containerSlot)) {
                    int rgb = resolveSlotRgb(slot, false);
                    graphics.outline(x, y, 16, 16, (OUTLINE_ALPHA << 24) | rgb);
                }
            }
        }

        if (locked) {
            graphics.blitSprite(GuiPipeline.TEXTURED, frameLockSprite, x, y, 16, 16);
        }
    }

    /** Renders the padlock sprite on locked player-inventory slots. */
    public static void renderLock(GuiGraphicsExtractor graphics, Slot slot) {
        renderLock(graphics, slot, slot.x, slot.y);
    }

    /** Renders the padlock sprite on locked player-inventory slots at the given screen/local position. */
    public static void renderLock(GuiGraphicsExtractor graphics, Slot slot, int x, int y) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.enableSlotLocking) {
            return;
        }
        if (!(slot.container instanceof Inventory)
                || !SlotManager.isReady()
                || !SlotManager.isLockedUnchecked(slot.getContainerSlot())) {
            return;
        }
        graphics.blitSprite(GuiPipeline.TEXTURED, lockSprite(), x, y, 16, 16);
    }

    /** Renders optional locked-slot tint and per-slot bind outlines below item decorations. */
    public static void renderSlotDecorations(GuiGraphicsExtractor graphics, Slot slot, Slot hoveredSlot, boolean inInventory) {
        renderSlotDecorations(graphics, slot, hoveredSlot, inInventory, slot.x, slot.y);
    }

    /** Renders optional locked-slot tint and per-slot bind outlines at the given screen/local position. */
    public static void renderSlotDecorations(
            GuiGraphicsExtractor graphics, Slot slot, Slot hoveredSlot, boolean inInventory, int x, int y) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !(slot.container instanceof Inventory)
                || !SlotManager.isReady()) {
            return;
        }
        int containerSlot = slot.getContainerSlot();

        if (SkyblockEnhancementsConfig.enableSlotLocking
                && SkyblockEnhancementsConfig.showLockedSlotTint
                && SlotManager.isLockedUnchecked(containerSlot)) {
            graphics.fill(x, y, x + 16, y + 16, cachedLockTintArgb());
        }

        if (!inInventory || !SkyblockEnhancementsConfig.enableSlotBinding) {
            return;
        }

        Integer activeAnchor = SlotManager.getActiveBindAnchorSlot();
        if (activeAnchor != null && (SlotManager.isEditKeyDown() || SlotManager.hasSwallowedEditPress())) {
            if (activeAnchor == containerSlot) {
                graphics.outline(x, y, 16, 16, (pulseAlpha() << 24) | PENDING_RGB);
                return;
            }
            if (slot == hoveredSlot && isOppositeSide(activeAnchor, containerSlot)) {
                graphics.outline(x, y, 16, 16, (0xEE << 24) | VALID_TARGET_RGB);
                return;
            }
        }

        if (!SlotManager.hasAnyBindingsUnchecked() || !boundOutlinesVisible()) {
            return;
        }
        if (SlotManager.hasBindingForSourceUnchecked(containerSlot)) {
            int rgb = resolveSlotRgb(slot, true);
            graphics.outline(x, y, 16, 16, (OUTLINE_ALPHA << 24) | rgb);
        } else if (SlotManager.isHotbarBoundUnchecked(containerSlot)) {
            int rgb = resolveSlotRgb(slot, false);
            graphics.outline(x, y, 16, 16, (OUTLINE_ALPHA << 24) | rgb);
        }
    }

    /** Draws connecting lines between bound pairs and the live bind-creation preview line. */
    public static void renderLines(
            GuiGraphicsExtractor graphics,
            int leftPos, int topPos,
            int mouseX, int mouseY,
            Slot hoveredSlot,
            List<Slot> slots) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableSlotBinding
                || !SlotManager.isReady()) {
            return;
        }

        boolean showSavedLines = SlotManager.hasAnyBindingsUnchecked() && shouldRenderSavedLines(hoveredSlot);
        Integer rawAnchor = SlotManager.getActiveBindAnchorSlot();
        Integer activeAnchor = (rawAnchor != null
                        && (SlotManager.isEditKeyDown() || SlotManager.hasSwallowedEditPress()))
                ? rawAnchor
                : null;
        if (!showSavedLines && activeAnchor == null) {
            return;
        }

        populateInventorySlots(slots);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(leftPos, topPos);

            if (showSavedLines) {
                renderSavedBindLines(graphics, hoveredSlot);
            }
            if (activeAnchor != null) {
                renderLivePreviewLine(graphics, leftPos, topPos, mouseX, mouseY, hoveredSlot, activeAnchor);
            }
        } finally {
            graphics.pose().popMatrix();
            Arrays.fill(INVENTORY_SLOTS, null);
        }
    }

    private static void populateInventorySlots(List<Slot> slots) {
        for (int i = 0, size = slots.size(); i < size; i++) {
            Slot slot = slots.get(i);
            if (slot.container instanceof Inventory) {
                int idx = slot.getContainerSlot();
                if (idx >= 0 && idx < INVENTORY_SLOT_COUNT) {
                    INVENTORY_SLOTS[idx] = slot;
                }
            }
        }
    }

    private static void renderSavedBindLines(GuiGraphicsExtractor graphics, Slot hoveredSlot) {
        int hoveredContainerSlot = (hoveredSlot != null && hoveredSlot.container instanceof Inventory)
                ? hoveredSlot.getContainerSlot()
                : -1;
        boolean hoverMatchesAnyBind = hoveredContainerSlot >= 0
                && (SlotManager.hasBindingForSourceUnchecked(hoveredContainerSlot)
                        || SlotManager.isHotbarBoundUnchecked(hoveredContainerSlot));
        boolean hoverOnly = SkyblockEnhancementsConfig.slotBindLineVisibility == SlotBindLineVisibility.HOVER_ONLY;
        SlotBindLineStyle style = SkyblockEnhancementsConfig.slotBindLineStyle != null
                ? SkyblockEnhancementsConfig.slotBindLineStyle
                : SlotBindLineStyle.STRAIGHT;

        // Draw dimmed background lines first, then focused lines on top.
        for (int pass = 0; pass < 2; pass++) {
            boolean focusPass = (pass == 1);
            for (int srcIdx = HOTBAR_SLOT_COUNT; srcIdx < INVENTORY_SLOT_COUNT; srcIdx++) {
                int dstIdx = SlotManager.getBindingPrimitiveUnchecked(srcIdx);
                if (dstIdx < 0) {
                    continue;
                }
                boolean isHoveredPair = hoveredContainerSlot == srcIdx || hoveredContainerSlot == dstIdx;

                if (hoverOnly && !isHoveredPair) {
                    continue;
                }
                boolean focused = !hoverMatchesAnyBind || isHoveredPair;
                if (focused != focusPass) {
                    continue;
                }

                Slot source = INVENTORY_SLOTS[srcIdx];
                Slot target = INVENTORY_SLOTS[dstIdx];
                if (source == null || target == null) {
                    continue;
                }

                int rgb = resolveLineRgb(source, target);
                int alpha = focused ? LINE_ALPHA_FULL : LINE_ALPHA_DIM;
                SlotLineRenderer.drawSlotToSlot(
                        graphics,
                        source.x, source.y,
                        target.x, target.y,
                        (alpha << 24) | rgb,
                        style);
            }
        }
    }

    private static void renderLivePreviewLine(
            GuiGraphicsExtractor graphics,
            int leftPos, int topPos,
            int mouseX, int mouseY,
            Slot hoveredSlot,
            int anchorSlotIndex) {
        Slot anchor = (anchorSlotIndex >= 0 && anchorSlotIndex < INVENTORY_SLOT_COUNT)
                ? INVENTORY_SLOTS[anchorSlotIndex]
                : null;
        if (anchor == null) {
            return;
        }
        int alpha = pulseAlpha();
        if (hoveredSlot != null
                && hoveredSlot.container instanceof Inventory
                && isOppositeSide(anchorSlotIndex, hoveredSlot.getContainerSlot())) {
            SlotLineRenderer.drawSlotToSlot(
                    graphics,
                    anchor.x, anchor.y,
                    hoveredSlot.x, hoveredSlot.y,
                    (alpha << 24) | VALID_TARGET_RGB,
                    SkyblockEnhancementsConfig.slotBindLineStyle);
        } else {
            SlotLineRenderer.drawSlotToPoint(
                    graphics,
                    anchor.x, anchor.y,
                    mouseX - leftPos, mouseY - topPos,
                    (alpha << 24) | PENDING_RGB);
        }
    }

    private static int resolveSlotRgb(Slot slot, boolean isSource) {
        if (SkyblockEnhancementsConfig.slotBindMatchItemRarity) {
            int rarityRgb = cachedRarityRgb(slot.getItem());
            if (rarityRgb >= 0) {
                return rarityRgb;
            }
        }
        return isSource ? cachedSourceRgb() : cachedTargetRgb();
    }

    private static int resolveLineRgb(Slot source, Slot target) {
        if (SkyblockEnhancementsConfig.slotBindMatchItemRarity) {
            int sourceRgb = cachedRarityRgb(source.getItem());
            if (sourceRgb >= 0) {
                return sourceRgb;
            }
            int targetRgb = cachedRarityRgb(target.getItem());
            if (targetRgb >= 0) {
                return targetRgb;
            }
        }
        return cachedLineRgb();
    }

    private static int cachedRarityRgb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return -1;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) {
            return -1;
        }
        int set = System.identityHashCode(lore) & RARITY_CACHE_SET_MASK;
        int way0 = set << 1;
        WeakReference<ItemLore> ref0 = LORE_REFS[way0];
        if (ref0 != null && ref0.get() == lore) {
            return LORE_RARITY_RGB[way0];
        }
        int way1 = way0 + 1;
        WeakReference<ItemLore> ref1 = LORE_REFS[way1];
        if (ref1 != null && ref1.get() == lore) {
            return LORE_RARITY_RGB[way1];
        }
        ItemRarity rarity = SkyblockItemUtil.getRarityOrNull(stack);
        int rgb = rarity != null ? rarity.rgb() : -1;
        int slot;
        if (ref0 == null || ref0.get() == null) {
            slot = way0;
        } else if (ref1 == null || ref1.get() == null) {
            slot = way1;
        } else {
            int nextWay = LORE_SET_NEXT_WAY[set] & 1;
            LORE_SET_NEXT_WAY[set] = (byte) (nextWay ^ 1);
            slot = way0 + nextWay;
        }
        LORE_REFS[slot] = new WeakReference<>(lore);
        LORE_RARITY_RGB[slot] = rgb;
        return rgb;
    }

    private static int cachedLockTintArgb() {
        String hex = SkyblockEnhancementsConfig.lockedSlotTintColor;
        if (!Objects.equals(hex, cachedLockTintHex)) {
            cachedLockTintHex = hex;
            cachedLockTintArgb = ColorUtil.parseArgb(hex, LOCK_TINT_ALPHA, LOCK_FALLBACK_RGB);
        }
        return cachedLockTintArgb;
    }

    private static int cachedSourceRgb() {
        String hex = SkyblockEnhancementsConfig.slotBindSourceColor;
        if (!Objects.equals(hex, cachedSourceHex)) {
            cachedSourceHex = hex;
            cachedSourceRgb = ColorUtil.parseRgb(hex, FALLBACK_RGB);
        }
        return cachedSourceRgb;
    }

    private static int cachedTargetRgb() {
        String hex = SkyblockEnhancementsConfig.slotBindTargetColor;
        if (!Objects.equals(hex, cachedTargetHex)) {
            cachedTargetHex = hex;
            cachedTargetRgb = ColorUtil.parseRgb(hex, FALLBACK_RGB);
        }
        return cachedTargetRgb;
    }

    private static int cachedLineRgb() {
        String hex = SkyblockEnhancementsConfig.slotBindLineColor;
        if (!Objects.equals(hex, cachedLineHex)) {
            cachedLineHex = hex;
            cachedLineRgb = ColorUtil.parseRgb(hex, FALLBACK_RGB);
        }
        return cachedLineRgb;
    }

    private static boolean shouldRenderSavedLines(Slot hoveredSlot) {
        SlotBindLineVisibility visibility = SkyblockEnhancementsConfig.slotBindLineVisibility;
        if (visibility == null) {
            return false;
        }
        return switch (visibility) {
            case ALWAYS -> true;
            case ACTIVE_ONLY -> SlotManager.isEditKeyDown() || SlotManager.isShiftDown();
            case HOVER_ONLY -> hoveredSlot != null && hoveredSlot.container instanceof Inventory;
            case HIDDEN -> false;
        };
    }

    private static Identifier lockSprite() {
        LockCornerPosition corner = SkyblockEnhancementsConfig.lockCornerPosition;
        if (corner == null) {
            return LOCK_SPRITE_TOP_LEFT;
        }
        return switch (corner) {
            case TOP_LEFT -> LOCK_SPRITE_TOP_LEFT;
            case TOP_RIGHT -> LOCK_SPRITE_TOP_RIGHT;
            case BOTTOM_LEFT -> LOCK_SPRITE_BOTTOM_LEFT;
            case BOTTOM_RIGHT -> LOCK_SPRITE_BOTTOM_RIGHT;
        };
    }

    private static boolean boundOutlinesVisible() {
        SlotBindOutlineVisibility visibility = SkyblockEnhancementsConfig.slotBindOutlineVisibility;
        if (visibility == null) {
            return false;
        }
        return switch (visibility) {
            case ALWAYS -> true;
            case ACTIVE_ONLY -> SlotManager.isEditKeyDown() || SlotManager.isShiftDown();
            case HIDDEN -> false;
        };
    }

    private static boolean isOppositeSide(int slotA, int slotB) {
        return SlotManager.isHotbarSlot(slotA) != SlotManager.isHotbarSlot(slotB);
    }

    private static int pulseAlpha() {
        double phase = (Math.sin(Util.getMillis() * 0.008) + 1.0) * 0.5;
        return 0x77 + (int) (phase * (0xFF - 0x77));
    }
}
