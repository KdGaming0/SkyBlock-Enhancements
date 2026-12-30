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
    public static final int LINE_ALPHA_FULL = 0xEE;
    /** How much is left of the opacity of a line that is not in focus. */
    private static final float DIMMED = 0.32f;
    public static final int PENDING_RGB = 0x00FFFF;
    public static final int VALID_TARGET_RGB = 0x55FF55;
    private static final int FALLBACK_RGB = 0xFFFF00;
    private static final int LOCK_FALLBACK_RGB = 0xFF5555;

    // Reusable per-frame containerSlot -> Slot lookup table (cleared after renderLines).
    private static final Slot[] INVENTORY_SLOTS = new Slot[LayoutSlots.SLOTS];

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
    private static int cachedSourceArgb;
    private static String cachedTargetHex;
    private static int cachedTargetArgb;
    private static String cachedLineHex;
    private static int cachedLineArgb;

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
                frameLockTintArgb = lockTintArgb();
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
            frameShowBoundOutlines = SlotManager.hasAnyBindingsUnchecked()
                    && isVisible(SkyblockEnhancementsConfig.slotBindOutlineVisibility);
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
                } else if (slot == hoveredSlot && LayoutSlots.areOpposite(frameActiveAnchor, containerSlot)) {
                    graphics.outline(x, y, 16, 16, (0xEE << 24) | VALID_TARGET_RGB);
                    drewActiveOutline = true;
                }
            }
            if (!drewActiveOutline && frameShowBoundOutlines) {
                if (SlotManager.hasBindingForSourceUnchecked(containerSlot)) {
                    int argb = resolveSlotColor(slot, true);
                    graphics.outline(x, y, 16, 16, argb);
                } else if (SlotManager.isHotbarBoundUnchecked(containerSlot)) {
                    int argb = resolveSlotColor(slot, false);
                    graphics.outline(x, y, 16, 16, argb);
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
            graphics.fill(x, y, x + 16, y + 16, lockTintArgb());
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
            if (slot == hoveredSlot && LayoutSlots.areOpposite(activeAnchor, containerSlot)) {
                graphics.outline(x, y, 16, 16, (0xEE << 24) | VALID_TARGET_RGB);
                return;
            }
        }

        if (!SlotManager.hasAnyBindingsUnchecked()
                || !isVisible(SkyblockEnhancementsConfig.slotBindOutlineVisibility)) {
            return;
        }
        if (SlotManager.hasBindingForSourceUnchecked(containerSlot)) {
            int argb = resolveSlotColor(slot, true);
            graphics.outline(x, y, 16, 16, argb);
        } else if (SlotManager.isHotbarBoundUnchecked(containerSlot)) {
            int argb = resolveSlotColor(slot, false);
            graphics.outline(x, y, 16, 16, argb);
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

        boolean showSavedLines = SlotManager.hasAnyBindingsUnchecked()
                && isVisible(SkyblockEnhancementsConfig.slotBindLineVisibility);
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
                if (idx >= 0 && idx < LayoutSlots.SLOTS) {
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
        boolean hoverOnly = SkyblockEnhancementsConfig.slotBindHoveredLines;
        boolean gradient = SkyblockEnhancementsConfig.slotBindGradientLines;
        SlotLineShape shape = SlotLineShape.fromConfig();

        // Draw dimmed background lines first, then focused lines on top.
        for (int pass = 0; pass < 2; pass++) {
            boolean focusPass = (pass == 1);
            for (int srcIdx = LayoutSlots.HOTBAR_SLOTS; srcIdx < LayoutSlots.SLOTS; srcIdx++) {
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

                int sourceArgb = gradient ? resolveSlotColor(source, true) : resolveLineColor(source, target);
                int targetArgb = gradient ? resolveSlotColor(target, false) : sourceArgb;
                SlotLineRenderer.drawSlotToSlot(
                        graphics,
                        source.x, source.y,
                        target.x, target.y,
                        focused ? sourceArgb : dimmed(sourceArgb),
                        focused ? targetArgb : dimmed(targetArgb),
                        shape);
            }
        }
    }

    private static void renderLivePreviewLine(
            GuiGraphicsExtractor graphics,
            int leftPos, int topPos,
            int mouseX, int mouseY,
            Slot hoveredSlot,
            int anchorSlotIndex) {
        Slot anchor = (anchorSlotIndex >= 0 && anchorSlotIndex < LayoutSlots.SLOTS)
                ? INVENTORY_SLOTS[anchorSlotIndex]
                : null;
        if (anchor == null) {
            return;
        }
        int alpha = pulseAlpha();
        SlotLineShape shape = SlotLineShape.fromConfig();
        if (hoveredSlot != null
                && hoveredSlot.container instanceof Inventory
                && LayoutSlots.areOpposite(anchorSlotIndex, hoveredSlot.getContainerSlot())) {
            SlotLineRenderer.drawSlotToSlot(
                    graphics,
                    anchor.x, anchor.y,
                    hoveredSlot.x, hoveredSlot.y,
                    (alpha << 24) | VALID_TARGET_RGB,
                    (alpha << 24) | VALID_TARGET_RGB,
                    shape);
        } else {
            SlotLineRenderer.drawSlotToPoint(
                    graphics,
                    anchor.x, anchor.y,
                    mouseX - leftPos, mouseY - topPos,
                    (alpha << 24) | PENDING_RGB,
                    shape);
        }
    }

    public static int dimmed(int argb) {
        return withRgb(Math.round((argb >>> 24) * DIMMED) << 24, argb);
    }

    /** The opacity of one color with another color. */
    private static int withRgb(int argb, int rgb) {
        return argb & 0xFF000000 | rgb & 0xFFFFFF;
    }

    private static int resolveSlotColor(Slot slot, boolean isSource) {
        return withRarity(
                isSource ? sourceArgb() : targetArgb(),
                slot.getItem(),
                SkyblockEnhancementsConfig.slotBindMatchItemRarity);
    }

    private static int resolveLineColor(Slot source, Slot target) {
        return lineColor(
                lineArgb(), source.getItem(), target.getItem(), SkyblockEnhancementsConfig.slotBindMatchItemRarity);
    }

    /** {@code color}, or the rarity color of the item with the same opacity if it has one and they are to match. */
    public static int withRarity(int color, ItemStack stack, boolean matchRarity) {
        int rarityRgb = matchRarity ? cachedRarityRgb(stack) : -1;
        return rarityRgb >= 0 ? withRgb(color, rarityRgb) : color;
    }

    /** For a line without a gradient. The rarity of the item in the inventory slot goes first. */
    public static int lineColor(int color, ItemStack source, ItemStack target, boolean matchRarity) {
        return withRarity(withRarity(color, target, matchRarity), source, matchRarity);
    }

    /** The color of the SkyBlock rarity of an item, or -1 if it has none. */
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

    // Colors in the config have no opacity until they are changed in the editor, and get the usual one then.

    static int lockTintArgb() {
        String hex = SkyblockEnhancementsConfig.lockedSlotTintColor;
        if (!Objects.equals(hex, cachedLockTintHex)) {
            cachedLockTintHex = hex;
            cachedLockTintArgb = ColorUtil.parseArgb(hex, LOCK_TINT_ALPHA, LOCK_FALLBACK_RGB);
        }
        return cachedLockTintArgb;
    }

    static int sourceArgb() {
        String hex = SkyblockEnhancementsConfig.slotBindSourceColor;
        if (!Objects.equals(hex, cachedSourceHex)) {
            cachedSourceHex = hex;
            cachedSourceArgb = ColorUtil.parseArgb(hex, OUTLINE_ALPHA, FALLBACK_RGB);
        }
        return cachedSourceArgb;
    }

    static int targetArgb() {
        String hex = SkyblockEnhancementsConfig.slotBindTargetColor;
        if (!Objects.equals(hex, cachedTargetHex)) {
            cachedTargetHex = hex;
            cachedTargetArgb = ColorUtil.parseArgb(hex, OUTLINE_ALPHA, FALLBACK_RGB);
        }
        return cachedTargetArgb;
    }

    static int lineArgb() {
        String hex = SkyblockEnhancementsConfig.slotBindLineColor;
        if (!Objects.equals(hex, cachedLineHex)) {
            cachedLineHex = hex;
            cachedLineArgb = ColorUtil.parseArgb(hex, LINE_ALPHA_FULL, FALLBACK_RGB);
        }
        return cachedLineArgb;
    }

    /** {@code visibility} is null if the config has a value it does not know. */
    private static boolean isVisible(SlotBindVisibility visibility) {
        if (visibility == null) {
            return false;
        }
        return switch (visibility) {
            case ALWAYS -> true;
            case ACTIVE_ONLY -> SlotManager.isEditKeyHeld() || SlotManager.isShiftDown();
            case KEY_ONLY -> SlotManager.isEditKeyHeld();
            case SHIFT_ONLY -> SlotManager.isShiftDown();
            case HIDDEN -> false;
        };
    }

    private static Identifier lockSprite() {
        return lockSprite(SkyblockEnhancementsConfig.lockCornerPosition);
    }

    public static Identifier lockSprite(LockCornerPosition corner) {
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

    private static int pulseAlpha() {
        double phase = (Math.sin(Util.getMillis() * 0.008) + 1.0) * 0.5;
        return 0x77 + (int) (phase * (0xFF - 0x77));
    }
}
