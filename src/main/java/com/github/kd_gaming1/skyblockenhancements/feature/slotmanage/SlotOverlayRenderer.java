package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Map;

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

    private SlotOverlayRenderer() {}

    /** Renders the padlock sprite on locked player-inventory slots. */
    public static void renderLock(GuiGraphicsExtractor graphics, Slot slot) {
        renderLock(graphics, slot, slot.x, slot.y);
    }

    /** Renders the padlock sprite on locked player-inventory slots at the given screen/local position. */
    public static void renderLock(GuiGraphicsExtractor graphics, Slot slot, int x, int y) {
        if (!SkyblockEnhancementsConfig.enableSlotLocking) {
            return;
        }
        if (!(slot.container instanceof Inventory) || !SlotManager.isLocked(slot.getContainerSlot())) {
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
        if (!(slot.container instanceof Inventory)) {
            return;
        }
        int containerSlot = slot.getContainerSlot();

        if (SkyblockEnhancementsConfig.enableSlotLocking
                && SkyblockEnhancementsConfig.showLockedSlotTint
                && SlotManager.isLocked(containerSlot)) {
            int tint = ColorUtil.parseArgb(
                    SkyblockEnhancementsConfig.lockedSlotTintColor, LOCK_TINT_ALPHA, LOCK_FALLBACK_RGB);
            graphics.fill(x, y, x + 16, y + 16, tint);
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

        if (!boundOutlinesVisible()) {
            return;
        }
        Map<Integer, Integer> binds = SlotManager.getCurrentBindings();
        if (binds.containsKey(containerSlot)) {
            int rgb = resolveSlotRgb(slot, SkyblockEnhancementsConfig.slotBindSourceColor);
            graphics.outline(x, y, 16, 16, (OUTLINE_ALPHA << 24) | rgb);
        } else if (containerSlot >= 0 && containerSlot <= 8 && binds.containsValue(containerSlot)) {
            int rgb = resolveSlotRgb(slot, SkyblockEnhancementsConfig.slotBindTargetColor);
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
        if (!SkyblockEnhancementsConfig.enableSlotBinding) {
            return;
        }

        boolean showSavedLines = shouldRenderSavedLines(hoveredSlot);
        Integer activeAnchor = (SlotManager.isEditKeyDown() || SlotManager.hasSwallowedEditPress())
                ? SlotManager.getActiveBindAnchorSlot()
                : null;
        if (!showSavedLines && activeAnchor == null) {
            return;
        }

        graphics.pose().pushMatrix();
        graphics.pose().translate(leftPos, topPos);

        if (showSavedLines) {
            renderSavedBindLines(graphics, hoveredSlot, slots);
        }
        if (activeAnchor != null) {
            renderLivePreviewLine(graphics, leftPos, topPos, mouseX, mouseY, hoveredSlot, slots, activeAnchor);
        }

        graphics.pose().popMatrix();
    }

    private static void renderSavedBindLines(GuiGraphicsExtractor graphics, Slot hoveredSlot, List<Slot> slots) {
        Map<Integer, Integer> binds = SlotManager.getCurrentBindings();
        if (binds.isEmpty()) {
            return;
        }

        int hoveredContainerSlot = (hoveredSlot != null && hoveredSlot.container instanceof Inventory)
                ? hoveredSlot.getContainerSlot()
                : -1;
        boolean hoverMatchesAnyBind = hoveredContainerSlot >= 0
                && (binds.containsKey(hoveredContainerSlot) || binds.containsValue(hoveredContainerSlot));
        boolean hoverOnly = SkyblockEnhancementsConfig.slotBindLineVisibility == SlotBindLineVisibility.HOVER_ONLY;
        SlotBindLineStyle style = SkyblockEnhancementsConfig.slotBindLineStyle;

        // Draw dimmed background lines first, then focused lines on top.
        for (int pass = 0; pass < 2; pass++) {
            boolean focusPass = (pass == 1);
            for (Map.Entry<Integer, Integer> entry : binds.entrySet()) {
                int srcIdx = entry.getKey();
                int dstIdx = entry.getValue();
                boolean isHoveredPair = hoveredContainerSlot == srcIdx || hoveredContainerSlot == dstIdx;

                if (hoverOnly && !isHoveredPair) {
                    continue;
                }
                boolean focused = !hoverMatchesAnyBind || isHoveredPair;
                if (focused != focusPass) {
                    continue;
                }

                Slot source = SlotManager.findInventorySlot(slots, srcIdx);
                Slot target = SlotManager.findInventorySlot(slots, dstIdx);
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
            List<Slot> slots,
            int anchorSlotIndex) {
        Slot anchor = SlotManager.findInventorySlot(slots, anchorSlotIndex);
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

    private static int resolveSlotRgb(Slot slot, String configuredHex) {
        if (SkyblockEnhancementsConfig.slotBindMatchItemRarity) {
            var rarity = SkyblockItemUtil.getRarity(slot.getItem());
            if (rarity.isPresent()) {
                return rarity.get().rgb();
            }
        }
        return ColorUtil.parseRgb(configuredHex, FALLBACK_RGB);
    }

    private static int resolveLineRgb(Slot source, Slot target) {
        if (SkyblockEnhancementsConfig.slotBindMatchItemRarity) {
            var sourceRarity = SkyblockItemUtil.getRarity(source.getItem());
            if (sourceRarity.isPresent()) {
                return sourceRarity.get().rgb();
            }
            var targetRarity = SkyblockItemUtil.getRarity(target.getItem());
            if (targetRarity.isPresent()) {
                return targetRarity.get().rgb();
            }
        }
        return ColorUtil.parseRgb(SkyblockEnhancementsConfig.slotBindLineColor, FALLBACK_RGB);
    }

    private static boolean shouldRenderSavedLines(Slot hoveredSlot) {
        return switch (SkyblockEnhancementsConfig.slotBindLineVisibility) {
            case ALWAYS -> true;
            case ACTIVE_ONLY -> SlotManager.isEditKeyDown() || SlotManager.isShiftDown();
            case HOVER_ONLY -> hoveredSlot != null && hoveredSlot.container instanceof Inventory;
            case HIDDEN -> false;
        };
    }

    private static Identifier lockSprite() {
        return switch (SkyblockEnhancementsConfig.lockCornerPosition) {
            case TOP_LEFT -> LOCK_SPRITE_TOP_LEFT;
            case TOP_RIGHT -> LOCK_SPRITE_TOP_RIGHT;
            case BOTTOM_LEFT -> LOCK_SPRITE_BOTTOM_LEFT;
            case BOTTOM_RIGHT -> LOCK_SPRITE_BOTTOM_RIGHT;
        };
    }

    private static boolean boundOutlinesVisible() {
        return switch (SkyblockEnhancementsConfig.slotBindOutlineVisibility) {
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
