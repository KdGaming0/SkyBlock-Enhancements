package com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll;

import java.util.Arrays;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

/**
 * Tracks tooltip hover identity, soft screen-edge clamping, and frame-rate-independent scroll
 * smoothing.
 */
final class TooltipScrollController {

    static final int SCREEN_MARGIN = 6;
    private static final int MIN_VISIBLE = 24;
    private static final double SMOOTH_RATE = 24.0;
    private static final double SNAP_EPSILON = 0.25;
    private static final double MAX_DT_SECONDS = 0.1;
    private static final int NON_SLOT_MOVE_THRESHOLD = 16;
    private static final int INITIAL_LINE_CAPACITY = 64;
    private static final int MAX_RETAINED_LINE_CAPACITY = 256;

    private double targetX;
    private double targetY;
    private double currentX;
    private double currentY;

    private int minX;
    private int maxX;
    private int minY;
    private int maxY;
    private boolean hasBounds;

    private long lastFrameNanos = Long.MIN_VALUE;
    private boolean tooltipActive;

    private Object lastScreen;
    private int lastSlotIndex = -1;
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;

    // Zero-allocation first-line identity matcher
    private FormattedCharSequence lastTextRef;
    private int[] prevFirstLine;
    private int[] currFirstLine;
    private int lastFirstLineLen = -1;
    private boolean lineMatched;
    private int lineMatchIndex;
    private final FormattedCharSink firstLineSink = (index, style, codePoint) -> {
        recordFirstLineCodePoint(codePoint);
        return true;
    };

    void beginFrame() {
        if (tooltipActive) {
            tooltipActive = false;
        }
    }

    void trackTooltip(
            Object screen, int slotIndex, FormattedCharSequence firstLine, int mouseX, int mouseY) {
        boolean sameScreen = screen != null && screen == lastScreen;
        boolean sameLine = matchAndUpdateFirstLine(firstLine);
        boolean sameTarget;
        if (!sameScreen) {
            sameTarget = false;
        } else if (slotIndex >= 0 || lastSlotIndex >= 0) {
            sameTarget = slotIndex == lastSlotIndex && sameLine;
        } else {
            sameTarget = withinThreshold(mouseX, mouseY) && sameLine;
        }

        if (!sameTarget) {
            resetOffsets();
        }

        lastScreen = screen;
        lastSlotIndex = slotIndex;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        tooltipActive = true;
    }

    void updateLayout(
            int screenWidth,
            int screenHeight,
            int baseX,
            int baseY,
            int tooltipWidth,
            int tooltipHeight,
            boolean smooth) {
        int visibleX = Math.clamp(tooltipWidth, 0, MIN_VISIBLE);
        int minBoundX = visibleX - (baseX + tooltipWidth);
        int maxBoundX = (screenWidth - visibleX) - baseX;
        minX = Math.min(minBoundX, maxBoundX);
        maxX = Math.max(minBoundX, maxBoundX);

        int visibleY = Math.clamp(tooltipHeight, 0, MIN_VISIBLE);
        int minBoundY = visibleY - (baseY + tooltipHeight);
        int maxBoundY = (screenHeight - visibleY) - baseY;
        minY = Math.min(minBoundY, maxBoundY);
        maxY = Math.max(minBoundY, maxBoundY);
        hasBounds = true;

        targetX = Math.clamp(targetX, minX, maxX);
        targetY = Math.clamp(targetY, minY, maxY);

        if (!smooth) {
            currentX = targetX;
            currentY = targetY;
            lastFrameNanos = Long.MIN_VALUE;
            return;
        }

        if (currentX == targetX && currentY == targetY) {
            lastFrameNanos = Long.MIN_VALUE;
            return;
        }

        long now = System.nanoTime();
        double dt = lastFrameNanos == Long.MIN_VALUE || now <= lastFrameNanos
                ? 1.0 / 60.0
                : Math.min((now - lastFrameNanos) / 1_000_000_000.0, MAX_DT_SECONDS);
        double alpha = 1.0 - Math.exp(-SMOOTH_RATE * dt);
        currentX = Math.clamp(approach(currentX, targetX, alpha), minX, maxX);
        currentY = Math.clamp(approach(currentY, targetY, alpha), minY, maxY);
        lastFrameNanos = now;
    }

    void scrollX(double amount) {
        targetX += amount;
        if (hasBounds) {
            targetX = Math.clamp(targetX, minX, maxX);
        }
    }

    void scrollY(double amount) {
        targetY += amount;
        if (hasBounds) {
            targetY = Math.clamp(targetY, minY, maxY);
        }
    }

    boolean isTooltipActive(Object screen, int slotIndex, double mouseX, double mouseY) {
        if (!tooltipActive || screen == null || screen != lastScreen) {
            return false;
        }
        return lastSlotIndex >= 0 ? slotIndex == lastSlotIndex : withinThreshold(mouseX, mouseY);
    }

    float getXOffset() {
        return (float) currentX;
    }

    float getYOffset() {
        return (float) currentY;
    }

    void resetAll() {
        resetOffsets();
        tooltipActive = false;
        lastScreen = null;
        lastSlotIndex = -1;
        lastTextRef = null;
        lastFirstLineLen = -1;
        if (prevFirstLine != null && prevFirstLine.length > MAX_RETAINED_LINE_CAPACITY) {
            prevFirstLine = null;
        }
        if (currFirstLine != null && currFirstLine.length > MAX_RETAINED_LINE_CAPACITY) {
            currFirstLine = null;
        }
        lastMouseX = Integer.MIN_VALUE;
        lastMouseY = Integer.MIN_VALUE;
    }

    private boolean matchAndUpdateFirstLine(FormattedCharSequence text) {
        if (text == null) {
            lastTextRef = null;
            if (lastFirstLineLen == 0) {
                return true;
            }
            lastFirstLineLen = 0;
            return false;
        }
        if (text == lastTextRef && lastFirstLineLen >= 0) {
            return true;
        }
        lastTextRef = text;
        lineMatched = lastFirstLineLen >= 0;
        lineMatchIndex = 0;
        text.accept(firstLineSink);
        if (lineMatched && lineMatchIndex == lastFirstLineLen) {
            return true;
        }
        if (!lineMatched) {
            int[] tmp = prevFirstLine;
            prevFirstLine = currFirstLine;
            currFirstLine = tmp;
        }
        lastFirstLineLen = lineMatchIndex;
        return false;
    }

    private void recordFirstLineCodePoint(int codePoint) {
        int pos = lineMatchIndex;
        if (lineMatched) {
            if (pos < lastFirstLineLen && prevFirstLine[pos] == codePoint) {
                lineMatchIndex = pos + 1;
                return;
            }
            lineMatched = false;
            ensureCurrCapacity(pos + 1);
            if (pos > 0) {
                System.arraycopy(prevFirstLine, 0, currFirstLine, 0, pos);
            }
            currFirstLine[pos] = codePoint;
            lineMatchIndex = pos + 1;
            return;
        }
        ensureCurrCapacity(pos + 1);
        currFirstLine[pos] = codePoint;
        lineMatchIndex = pos + 1;
    }

    private void ensureCurrCapacity(int required) {
        if (currFirstLine == null) {
            currFirstLine = new int[Math.max(INITIAL_LINE_CAPACITY, required)];
        } else if (currFirstLine.length < required) {
            currFirstLine = Arrays.copyOf(currFirstLine, Math.max(currFirstLine.length * 2, required));
        }
    }

    private void resetOffsets() {
        targetX = 0;
        targetY = 0;
        currentX = 0;
        currentY = 0;
        minX = 0;
        maxX = 0;
        minY = 0;
        maxY = 0;
        hasBounds = false;
        lastFrameNanos = Long.MIN_VALUE;
    }

    private boolean withinThreshold(double mouseX, double mouseY) {
        return lastMouseX != Integer.MIN_VALUE
                && Math.abs(mouseX - lastMouseX) < NON_SLOT_MOVE_THRESHOLD
                && Math.abs(mouseY - lastMouseY) < NON_SLOT_MOVE_THRESHOLD;
    }

    private static double approach(double current, double target, double alpha) {
        double next = current + (target - current) * alpha;
        return Math.abs(target - next) < SNAP_EPSILON ? target : next;
    }
}
