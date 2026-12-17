package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2fStack;

/**
 * Draws edge-clipped connecting lines (straight or right-angle elbow) with a subtle dark shadow
 * backing so lines stay crisp over bright item icons without obscuring slot centers.
 */
public final class SlotLineRenderer {

    private static final int HALF_SLOT = 8;

    private SlotLineRenderer() {}

    /**
     * Draws a connecting line between two 16×16 slots ({@code srcX, srcY} and {@code dstX, dstY}
     * are slot top-left coordinates), clipped to the outer borders of each slot.
     */
    public static void drawSlotToSlot(
            GuiGraphicsExtractor graphics,
            int srcX, int srcY,
            int dstX, int dstY,
            int color,
            SlotBindLineStyle style) {
        int cx0 = srcX + HALF_SLOT;
        int cy0 = srcY + HALF_SLOT;
        int cx1 = dstX + HALF_SLOT;
        int cy1 = dstY + HALF_SLOT;
        if (cx0 == cx1 && cy0 == cy1) {
            return;
        }

        if (style == SlotBindLineStyle.ELBOW && cx0 != cx1 && cy0 != cy1) {
            int startX = cx0 + (cx1 > cx0 ? HALF_SLOT : -HALF_SLOT);
            int endY = cy1 + (cy0 > cy1 ? HALF_SLOT : -HALF_SLOT);
            drawShadowedOrthogonal(graphics, startX, cy0, cx1, cy0, color);
            drawShadowedOrthogonal(graphics, cx1, cy0, cx1, endY, color);
            return;
        }

        long p0 = clipToBoxEdge(cx0, cy0, cx1, cy1, HALF_SLOT);
        long p1 = clipToBoxEdge(cx1, cy1, cx0, cy0, HALF_SLOT);
        drawShadowedLine(graphics, unpackX(p0), unpackY(p0), unpackX(p1), unpackY(p1), color);
    }

    /**
     * Draws a live preview line from a slot's outer border to an arbitrary point (e.g. cursor).
     */
    public static void drawSlotToPoint(
            GuiGraphicsExtractor graphics,
            int srcX, int srcY,
            int targetX, int targetY,
            int color) {
        int cx0 = srcX + HALF_SLOT;
        int cy0 = srcY + HALF_SLOT;
        if (Math.abs(targetX - cx0) <= HALF_SLOT && Math.abs(targetY - cy0) <= HALF_SLOT) {
            return;
        }
        long p0 = clipToBoxEdge(cx0, cy0, targetX, targetY, HALF_SLOT);
        drawShadowedLine(graphics, unpackX(p0), unpackY(p0), targetX, targetY, color);
    }

    /** Draws a 1px line with a proportional dark shadow offset by (1, 1) using at most 2 quads. */
    public static void drawShadowedLine(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        if (dx == 0 || dy == 0) {
            drawShadowedOrthogonal(graphics, x0, y0, x1, y1, color);
            return;
        }
        int length = (int) Math.ceil(Math.hypot(dx, dy));
        float angle = (float) Math.atan2(dy, dx);
        int shadowColor = shadowFor(color);
        Matrix3x2fStack pose = graphics.pose();

        pose.pushMatrix();
        pose.translate(x0 + 1.5f, y0 + 1.5f);
        pose.rotate(angle);
        graphics.fill(0, 0, length, 1, shadowColor);
        pose.popMatrix();

        pose.pushMatrix();
        pose.translate(x0 + 0.5f, y0 + 0.5f);
        pose.rotate(angle);
        graphics.fill(0, 0, length, 1, color);
        pose.popMatrix();
    }

    private static void drawShadowedOrthogonal(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int color) {
        int minX = Math.min(x0, x1);
        int maxX = Math.max(x0, x1) + 1;
        int minY = Math.min(y0, y1);
        int maxY = Math.max(y0, y1) + 1;
        graphics.fill(minX + 1, minY + 1, maxX + 1, maxY + 1, shadowFor(color));
        graphics.fill(minX, minY, maxX, maxY, color);
    }

    private static long clipToBoxEdge(int cx, int cy, int tx, int ty, int halfExtent) {
        double dx = tx - cx;
        double dy = ty - cy;
        double max = Math.max(Math.abs(dx), Math.abs(dy));
        if (max < 1e-6) {
            return pack(cx, cy);
        }
        double scale = halfExtent / max;
        return pack((int) Math.round(cx + dx * scale), (int) Math.round(cy + dy * scale));
    }

    private static long pack(int x, int y) {
        return (((long) x) << 32) | (y & 0xFFFFFFFFL);
    }

    private static int unpackX(long packed) {
        return (int) (packed >>> 32);
    }

    private static int unpackY(long packed) {
        return (int) packed;
    }

    private static int shadowFor(int argb) {
        int alpha = (argb >>> 24) & 0xFF;
        int shadowAlpha = (alpha * 70) / 255;
        return shadowAlpha << 24;
    }
}
