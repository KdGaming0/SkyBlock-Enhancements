package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Resolves container-anchored and edge-docked button coordinates, avoids the Recipe Book and
 * active potion-effects column, clamps to screen bounds, and caches layout per screen geometry.
 */
public final class ButtonLayout {

    public static final int SCREEN_MARGIN = 2;
    public static final int DEFAULT_STRIP_GAP = 2;
    public static final int DEFAULT_EDGE_GAP = 4;
    public static final int DEFAULT_SNAP_THRESHOLD = 4;

    /** How far a dragged button's center may be from a dock row's center line and still dock there. */
    private static final int DOCK_RANGE = 12;

    private static final int DOCK_MARKER_THICKNESS = 2;

    private static final int SLOT_SIZE = 18;
    /** Distance from the container's corner to its first slot. */
    private static final int FIRST_SLOT_OFFSET = 7;

    /** Vertical padding around the container height used to decide if an anchored button overlaps side panels. */
    private static final int SIDE_PANEL_VERTICAL_PADDING = 8;

    private ButtonLayout() {}

    public record SnapGuide(boolean vertical, int position) {}

    public record SnapResult(int x, int y, List<SnapGuide> guides) {}

    /**
     * {@code tabHeight} is how far tabs stick out above and below the container, as in the creative
     * inventory. Buttons stay between {@code screenTop}, which is 0 in the game, and {@code screenHeight}.
     * {@code menuTitle} is as in {@link ShowIn#includes}.
     */
    public record ScreenGeometry(
            int screenWidth,
            int screenHeight,
            int leftPos,
            int topPos,
            int imageWidth,
            int imageHeight,
            int recipeBookWidth,
            int effectsColumnWidth,
            int tabHeight,
            boolean playerInventory,
            int screenTop,
            String menuTitle) {

        public ScreenGeometry(
                int screenWidth,
                int screenHeight,
                int leftPos,
                int topPos,
                int imageWidth,
                int imageHeight,
                int recipeBookWidth,
                int effectsColumnWidth,
                int tabHeight,
                boolean playerInventory) {
            this(screenWidth, screenHeight, leftPos, topPos, imageWidth, imageHeight, recipeBookWidth,
                    effectsColumnWidth, tabHeight, playerInventory, 0, null);
        }

        /** A container without tabs. */
        public ScreenGeometry(
                int screenWidth,
                int screenHeight,
                int leftPos,
                int topPos,
                int imageWidth,
                int imageHeight,
                int recipeBookWidth,
                int effectsColumnWidth,
                boolean playerInventory) {
            this(screenWidth, screenHeight, leftPos, topPos, imageWidth, imageHeight, recipeBookWidth,
                    effectsColumnWidth, 0, playerInventory);
        }

        public ScreenGeometry withScreenTop(int screenTop) {
            return new ScreenGeometry(screenWidth, screenHeight, leftPos, topPos, imageWidth, imageHeight,
                    recipeBookWidth, effectsColumnWidth, tabHeight, playerInventory, screenTop, menuTitle);
        }

        ScreenGeometry withMenuTitle(String menuTitle) {
            return new ScreenGeometry(screenWidth, screenHeight, leftPos, topPos, imageWidth, imageHeight,
                    recipeBookWidth, effectsColumnWidth, tabHeight, playerInventory, screenTop, menuTitle);
        }
    }

    public record ResolvedButton(ShortcutButton button, int x, int y, int width, int height) {

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    /**
     * Where a dragged button would dock: position {@code index} in {@code row} of {@code edge}, where
     * {@code row} may be one past the last row to start a new one. Both also count buttons that are
     * hidden on the current screen. The marker is the screen area to highlight.
     */
    public record DockTarget(
            DockEdge edge, int row, int index, int markerX, int markerY, int markerW, int markerH) {}

    /** A free place on an edge where a new button can be added; {@code row} also counts hidden buttons. */
    public record DockSlot(DockEdge edge, int row, int x, int y, int size) {

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
        }
    }

    private record IndexedDocked(int index, ShortcutButton button, Docked docked) {}

    private static final DockEdge[] DOCK_EDGES = DockEdge.values();

    private static final Comparator<IndexedDocked> DOCKED_GROUP_ORDER =
            Comparator.comparingInt((IndexedDocked item) -> item.docked().group())
                    .thenComparingInt(item -> item.docked().order())
                    .thenComparingInt(IndexedDocked::index);

    /** {@code cursor} is the distance from the start of the line, and {@code index} the place in the row. */
    private record LineItem(int row, int index, IndexedDocked docked, int cursor) {}

    /**
     * One line of docked buttons as drawn. That is usually one row, but a row that is too long takes up
     * several lines, and rows that have no room further out share the last line.
     */
    private static final class DockLine {

        /** Screen position of the line's top or left side. */
        final int across;

        final int thickness;
        final List<LineItem> items = new ArrayList<>();
        /** Includes the gap after the last button. */
        int length;
        /** Screen position of the first button. */
        int start;

        DockLine(int across, int thickness) {
            this.across = across;
            this.thickness = thickness;
        }
    }

    /** {@code depth} is how far the lines reach out, including the gap after the last one. */
    private record EdgeLayout(List<DockLine> lines, int depth) {}

    /** The visible buttons of a preset, which are none in a menu the preset itself is not shown in. */
    static List<ResolvedButton> resolve(Preset preset, ScreenGeometry geometry) {
        return preset.showIn().includes(geometry.playerInventory(), geometry.menuTitle())
                ? resolve(preset.buttons(), geometry)
                : List.of();
    }

    /**
     * Resolves all visible buttons for {@code geometry}, preserving the input draw order so
     * overlapping buttons hit-test deterministically.
     */
    public static List<ResolvedButton> resolve(List<ShortcutButton> buttons, ScreenGeometry geometry) {
        int count = buttons.size();
        if (count == 0) {
            return List.of();
        }

        ResolvedButton[] slots = new ResolvedButton[count];
        int dockedEdgeMask = 0;
        int visibleCount = 0;
        long visibleMask = 0L;
        boolean useMask = count <= 64;

        for (int i = 0; i < count; i++) {
            ShortcutButton button = buttons.get(i);
            if (!isVisibleInScope(button, geometry)) {
                continue;
            }
            visibleCount++;
            if (useMask) {
                visibleMask |= 1L << i;
            }
            switch (button.placement()) {
                case Anchored anchored -> slots[i] = resolveAnchored(button, anchored, geometry);
                case Docked docked -> dockedEdgeMask |= 1 << docked.edge().ordinal();
            }
        }

        if (visibleCount == 0) {
            return List.of();
        }

        if (dockedEdgeMask != 0) {
            for (DockEdge edge : DOCK_EDGES) {
                if ((dockedEdgeMask & (1 << edge.ordinal())) == 0) {
                    continue;
                }
                List<IndexedDocked> sorted = useMask
                        ? collectDockedSortedMasked(buttons, edge, visibleMask)
                        : collectDockedSorted(buttons, edge, geometry);
                List<DockLine> lines = layoutEdgeSorted(edge, sorted, geometry).lines();
                for (int l = 0, lineCount = lines.size(); l < lineCount; l++) {
                    DockLine line = lines.get(l);
                    List<LineItem> lineItems = line.items;
                    for (int j = 0, itemCount = lineItems.size(); j < itemCount; j++) {
                        LineItem item = lineItems.get(j);
                        slots[item.docked().index()] = place(edge, line, item, geometry);
                    }
                }
            }
        }

        if (visibleCount == count) {
            return List.of(slots);
        }
        ResolvedButton[] trimmed = new ResolvedButton[visibleCount];
        int outIdx = 0;
        for (ResolvedButton resolved : slots) {
            if (resolved != null) {
                trimmed[outIdx++] = resolved;
            }
        }
        return List.of(trimmed);
    }

    public static boolean isVisibleInScope(ShortcutButton button, ScreenGeometry geometry) {
        return button.showIn().includes(geometry.playerInventory(), geometry.menuTitle());
    }

    private static ResolvedButton resolveAnchored(
            ShortcutButton button, Anchored anchored, ScreenGeometry geometry) {
        int size = button.size();
        int rawX = anchorX(anchored.anchor(), geometry) + anchored.offsetX();
        int rawY = anchorY(anchored.anchor(), geometry) + anchored.offsetY();

        if (isBesideContainer(rawY, size, geometry)) {
            if (geometry.recipeBookWidth() > 0 && rawX + size <= geometry.leftPos()) {
                rawX -= geometry.recipeBookWidth();
            } else if (geometry.effectsColumnWidth() > 0
                    && rawX >= geometry.leftPos() + geometry.imageWidth()) {
                rawX += geometry.effectsColumnWidth();
            }
        }
        if (rawX < geometry.leftPos() + geometry.imageWidth() && rawX + size > geometry.leftPos()) {
            if (rawY + size <= geometry.topPos()) {
                rawY -= geometry.tabHeight();
            } else if (rawY >= geometry.topPos() + geometry.imageHeight()) {
                rawY += geometry.tabHeight();
            }
        }

        return placeClamped(button, rawX, rawY, size, geometry);
    }

    /** Whether a button at this height could overlap a side panel. */
    private static boolean isBesideContainer(int y, int size, ScreenGeometry geometry) {
        return y + size > geometry.topPos() - SIDE_PANEL_VERTICAL_PADDING
                && y < geometry.topPos() + geometry.imageHeight() + SIDE_PANEL_VERTICAL_PADDING;
    }

    /**
     * Stacks the rows docked to {@code edge} outward. What has no room is moved instead of pushed on top
     * of other buttons: a long row continues on a new line further out, and a row that would leave the
     * screen continues at the end of the last line that fits.
     */
    private static EdgeLayout layoutEdge(DockEdge edge, List<ShortcutButton> buttons, ScreenGeometry geometry) {
        return layoutEdgeSorted(edge, collectDockedSorted(buttons, edge, geometry), geometry);
    }

    private static EdgeLayout layoutEdgeSorted(
            DockEdge edge, List<IndexedDocked> sortedItems, ScreenGeometry geometry) {
        if (sortedItems.isEmpty()) {
            return new EdgeLayout(List.of(), 0);
        }
        boolean horizontal = isHorizontal(edge);
        int start = horizontal ? geometry.leftPos() : geometry.topPos();
        int min = (horizontal ? 0 : geometry.screenTop()) + SCREEN_MARGIN;
        int max = (horizontal ? geometry.screenWidth() : geometry.screenHeight()) - SCREEN_MARGIN;

        List<DockLine> lines = new ArrayList<>();
        int depth = 0;
        int row = 0;
        int n = sortedItems.size();
        int runStart = 0;
        while (runStart < n) {
            int group = sortedItems.get(runStart).docked().group();
            int runEnd = runStart + 1;
            int thickness = sortedItems.get(runStart).button().size();
            while (runEnd < n && sortedItems.get(runEnd).docked().group() == group) {
                int s = sortedItems.get(runEnd).button().size();
                if (s > thickness) {
                    thickness = s;
                }
                runEnd++;
            }
            for (int k = runStart; k < runEnd; k++) {
                int i = k - runStart;
                IndexedDocked item = sortedItems.get(k);
                int size = item.button().size();
                if (i == 0 || start + lines.getLast().length + size > max) {
                    int across = lineAcross(edge, depth, thickness, geometry);
                    if (lines.isEmpty() || fitsOutward(edge, across, thickness, geometry)) {
                        lines.add(new DockLine(across, thickness));
                        depth += thickness + DEFAULT_STRIP_GAP;
                    }
                }
                DockLine line = lines.getLast();
                line.items.add(new LineItem(row, i, item, line.length));
                line.length += size + DEFAULT_STRIP_GAP;
            }
            row++;
            runStart = runEnd;
        }

        for (int i = 0, lineCount = lines.size(); i < lineCount; i++) {
            DockLine line = lines.get(i);
            int excess = start + line.length - DEFAULT_STRIP_GAP - max;
            line.start = start - Math.clamp(excess, 0, Math.max(0, start - min));
        }
        return new EdgeLayout(lines, depth);
    }

    /** Collects visible buttons docked to {@code edge} using a precomputed visibility bitmask. */
    private static List<IndexedDocked> collectDockedSortedMasked(
            List<ShortcutButton> buttons, DockEdge edge, long visibleMask) {
        List<IndexedDocked> items = null;
        int prevGroup = Integer.MIN_VALUE;
        int prevOrder = Integer.MIN_VALUE;
        boolean sorted = true;
        for (int i = 0, n = buttons.size(); i < n; i++) {
            if ((visibleMask & (1L << i)) == 0L) {
                continue;
            }
            ShortcutButton button = buttons.get(i);
            if (button.placement() instanceof Docked docked && docked.edge() == edge) {
                int g = docked.group();
                int o = docked.order();
                if (items == null) {
                    items = new ArrayList<>();
                } else if (g < prevGroup || (g == prevGroup && o < prevOrder)) {
                    sorted = false;
                }
                prevGroup = g;
                prevOrder = o;
                items.add(new IndexedDocked(i, button, docked));
            }
        }
        if (items == null) {
            return List.of();
        }
        if (!sorted) {
            items.sort(DOCKED_GROUP_ORDER);
        }
        return items;
    }

    /** Buttons docked to {@code edge} sorted by row then display order. All of them if {@code geometry} is null. */
    private static List<IndexedDocked> collectDockedSorted(
            List<ShortcutButton> buttons, DockEdge edge, ScreenGeometry geometry) {
        List<IndexedDocked> items = null;
        int prevGroup = Integer.MIN_VALUE;
        int prevOrder = Integer.MIN_VALUE;
        boolean sorted = true;
        for (int i = 0, n = buttons.size(); i < n; i++) {
            ShortcutButton button = buttons.get(i);
            if (button.placement() instanceof Docked docked
                    && docked.edge() == edge
                    && (geometry == null || isVisibleInScope(button, geometry))) {
                int g = docked.group();
                int o = docked.order();
                if (items == null) {
                    items = new ArrayList<>();
                } else if (g < prevGroup || (g == prevGroup && o < prevOrder)) {
                    sorted = false;
                }
                prevGroup = g;
                prevOrder = o;
                items.add(new IndexedDocked(i, button, docked));
            }
        }
        if (items == null) {
            return List.of();
        }
        if (!sorted) {
            items.sort(DOCKED_GROUP_ORDER);
        }
        return items;
    }

    private static boolean isHorizontal(DockEdge edge) {
        return edge == DockEdge.TOP || edge == DockEdge.BOTTOM;
    }

    /** Screen position of the top or left side of a line that starts {@code depth} away from the first one. */
    private static int lineAcross(DockEdge edge, int depth, int thickness, ScreenGeometry geometry) {
        int distance = DEFAULT_EDGE_GAP + depth;
        return switch (edge) {
            case TOP -> geometry.topPos() - geometry.tabHeight() - distance - thickness;
            case BOTTOM -> geometry.topPos() + geometry.imageHeight() + geometry.tabHeight() + distance;
            case LEFT -> geometry.leftPos() - geometry.recipeBookWidth() - distance - thickness;
            case RIGHT -> geometry.leftPos() + geometry.imageWidth() + geometry.effectsColumnWidth() + distance;
        };
    }

    /** A line may reach into the screen margin: clamping then only uses up the gap to the line before it. */
    private static boolean fitsOutward(DockEdge edge, int across, int thickness, ScreenGeometry geometry) {
        return switch (edge) {
            case TOP -> across >= geometry.screenTop();
            case BOTTOM -> across + thickness <= geometry.screenHeight();
            case LEFT -> across >= 0;
            case RIGHT -> across + thickness <= geometry.screenWidth();
        };
    }

    /** Buttons smaller than their line sit on the side closest to the container. */
    private static ResolvedButton place(DockEdge edge, DockLine line, LineItem item, ScreenGeometry geometry) {
        ShortcutButton button = item.docked().button();
        Docked docked = item.docked().docked();
        int size = button.size();
        int along = line.start + item.cursor();
        int across = edge == DockEdge.TOP || edge == DockEdge.LEFT
                ? line.across + line.thickness - size
                : line.across;
        boolean horizontal = isHorizontal(edge);
        return placeClamped(
                button,
                (horizontal ? along : across) + docked.offsetX(),
                (horizontal ? across : along) + docked.offsetY(),
                size,
                geometry);
    }

    /** How much space the rows on {@code edge} need when none of them has to be moved. */
    public static int dockDepth(List<ShortcutButton> buttons, DockEdge edge, ScreenGeometry geometry) {
        List<IndexedDocked> sorted = collectDockedSorted(buttons, edge, geometry);
        int depth = DEFAULT_EDGE_GAP - DEFAULT_STRIP_GAP;
        int n = sorted.size();
        int runStart = 0;
        while (runStart < n) {
            int group = sorted.get(runStart).docked().group();
            int max = sorted.get(runStart).button().size();
            int runEnd = runStart + 1;
            while (runEnd < n && sorted.get(runEnd).docked().group() == group) {
                int s = sorted.get(runEnd).button().size();
                if (s > max) {
                    max = s;
                }
                runEnd++;
            }
            depth += max + DEFAULT_STRIP_GAP;
            runStart = runEnd;
        }
        return depth;
    }

    private static ResolvedButton placeClamped(
            ShortcutButton button, int rawX, int rawY, int size, ScreenGeometry geometry) {
        int clampedX = clampToScreen(rawX, size, geometry.screenWidth());
        int clampedY = clampY(rawY, size, geometry);
        return new ResolvedButton(button, clampedX, clampedY, size, size);
    }

    public static ResolvedButton hitTest(List<ResolvedButton> resolved, double mouseX, double mouseY) {
        for (int i = resolved.size() - 1; i >= 0; i--) {
            ResolvedButton candidate = resolved.get(i);
            if (candidate.contains(mouseX, mouseY)) {
                return candidate;
            }
        }
        return null;
    }

    public static int anchorX(Anchor anchor, ScreenGeometry geometry) {
        return switch (anchor) {
            case TOP_LEFT, BOTTOM_LEFT -> geometry.leftPos();
            case TOP_RIGHT, BOTTOM_RIGHT -> geometry.leftPos() + geometry.imageWidth();
        };
    }

    public static int anchorY(Anchor anchor, ScreenGeometry geometry) {
        return switch (anchor) {
            case TOP_LEFT, TOP_RIGHT -> geometry.topPos();
            case BOTTOM_LEFT, BOTTOM_RIGHT -> geometry.topPos() + geometry.imageHeight();
        };
    }

    public static int clampToScreen(int pos, int size, int screenSpan) {
        return clampBetween(pos, size, 0, screenSpan);
    }

    public static int clampY(int y, int size, ScreenGeometry geometry) {
        return clampBetween(y, size, geometry.screenTop(), geometry.screenHeight());
    }

    private static int clampBetween(int pos, int size, int start, int end) {
        if (end <= start) {
            return Math.max(start, pos);
        }
        if (end - start < size + 2 * SCREEN_MARGIN) {
            return Math.clamp(pos, start, Math.max(start, end - size));
        }
        return Math.clamp(pos, start + SCREEN_MARGIN, end - size - SCREEN_MARGIN);
    }

    /**
     * Applies optional grid snapping and magnetic alignment against container edges/center and
     * sibling buttons, returning the clamped position and active alignment guide lines.
     */
    public static SnapResult computeSnap(
            int rawX,
            int rawY,
            int size,
            ScreenGeometry geometry,
            List<ResolvedButton> otherButtons,
            int gridStep,
            int snapThreshold) {
        int x = rawX;
        int y = rawY;
        if (gridStep > 1) {
            x = snapToGrid(x, geometry.leftPos(), gridStep);
            y = snapToGrid(y, geometry.topPos(), gridStep);
        }

        List<SnapGuide> guides = new ArrayList<>(2);
        if (snapThreshold > 0) {
            SnapAxis snapX = findBestSnap(
                    x, size, geometry.leftPos(), geometry.imageWidth(), otherButtons, true, snapThreshold);
            if (snapX != null) {
                x = snapX.snappedCoord();
                guides.add(new SnapGuide(true, snapX.guideLine()));
            }
            SnapAxis snapY = findBestSnap(
                    y, size, geometry.topPos(), geometry.imageHeight(), otherButtons, false, snapThreshold);
            if (snapY != null) {
                y = snapY.snappedCoord();
                guides.add(new SnapGuide(false, snapY.guideLine()));
            }
        }

        x = clampToScreen(x, size, geometry.screenWidth());
        y = clampY(y, size, geometry);
        return new SnapResult(x, y, List.copyOf(guides));
    }

    private static int snapToGrid(int coord, int containerStart, int step) {
        int origin = containerStart + gridOffset(step);
        return origin + Math.round((float) (coord - origin) / step) * step;
    }

    /** Where the grid starts within the container. Whole and half slot steps line up with the slot columns. */
    public static int gridOffset(int step) {
        return step == SLOT_SIZE || step == SLOT_SIZE / 2 ? FIRST_SLOT_OFFSET : 0;
    }

    /**
     * Converts a screen-space position to an {@link Anchored} offset relative to the nearest container
     * corner. An open side panel's shift is taken out, because {@link #resolve} adds it back.
     */
    public static Anchored toNearestAnchor(int screenX, int y, int size, ScreenGeometry geometry) {
        int x = withoutSidePanelShift(screenX, y, size, geometry);
        int centerX = x + size / 2;
        int centerY = y + size / 2;
        int containerCenterX = geometry.leftPos() + geometry.imageWidth() / 2;
        int containerCenterY = geometry.topPos() + geometry.imageHeight() / 2;

        boolean right = centerX >= containerCenterX;
        boolean bottom = centerY >= containerCenterY;
        Anchor anchor = bottom
                ? (right ? Anchor.BOTTOM_RIGHT : Anchor.BOTTOM_LEFT)
                : (right ? Anchor.TOP_RIGHT : Anchor.TOP_LEFT);
        return new Anchored(anchor, x - anchorX(anchor, geometry), y - anchorY(anchor, geometry));
    }

    /** Moves a free button to a screen-space position. Its corner stays the same if the user picked it. */
    public static Anchored moveTo(Anchored placement, int x, int y, int size, ScreenGeometry geometry) {
        Anchored nearest = toNearestAnchor(x, y, size, geometry);
        return placement.cornerPicked() ? reanchor(nearest, placement.anchor(), geometry) : nearest;
    }

    /** A position on top of a panel cannot be kept, so it becomes the closest one just past the panel. */
    private static int withoutSidePanelShift(int x, int y, int size, ScreenGeometry geometry) {
        if (!isBesideContainer(y, size, geometry)) {
            return x;
        }
        int left = geometry.leftPos();
        int right = left + geometry.imageWidth();
        if (geometry.recipeBookWidth() > 0 && x + size <= left) {
            return Math.min(x + geometry.recipeBookWidth(), left - size);
        }
        if (geometry.effectsColumnWidth() > 0 && x >= right) {
            return Math.max(x - geometry.effectsColumnWidth(), right);
        }
        return x;
    }

    /** Returns {@code placement} measured from the corner the user picked, at the same on-screen position. */
    public static Anchored reanchor(Anchored placement, Anchor anchor, ScreenGeometry geometry) {
        return new Anchored(
                anchor,
                placement.offsetX() + anchorX(placement.anchor(), geometry) - anchorX(anchor, geometry),
                placement.offsetY() + anchorY(placement.anchor(), geometry) - anchorY(anchor, geometry),
                true);
    }

    // ── Docking ────────────────────────────────────────────────────────────────

    /** Buttons docked to {@code edge} as rows from the container outward, each in display order. */
    public static List<List<ShortcutButton>> dockRows(List<ShortcutButton> buttons, DockEdge edge) {
        List<IndexedDocked> sorted = collectDockedSorted(buttons, edge, null);
        if (sorted.isEmpty()) {
            return List.of();
        }
        List<List<ShortcutButton>> rows = new ArrayList<>();
        int n = sorted.size();
        int runStart = 0;
        while (runStart < n) {
            int group = sorted.get(runStart).docked().group();
            int runEnd = runStart + 1;
            while (runEnd < n && sorted.get(runEnd).docked().group() == group) {
                runEnd++;
            }
            List<ShortcutButton> row = new ArrayList<>(runEnd - runStart);
            for (int k = runStart; k < runEnd; k++) {
                row.add(sorted.get(k).button());
            }
            rows.add(row);
            runStart = runEnd;
        }
        return rows;
    }

    /**
     * Finds the dock position for a button of {@code size} whose center is at the given point, or
     * null if no edge is close enough. {@code others} must not include the button being dragged, but
     * must include buttons hidden on this screen.
     */
    public static DockTarget findDockTarget(
            double centerX, double centerY, int size, List<ShortcutButton> others, ScreenGeometry geometry) {
        DockTarget best = null;
        double bestDistance = DOCK_RANGE;

        for (DockEdge edge : DOCK_EDGES) {
            boolean horizontal = isHorizontal(edge);
            double along = horizontal ? centerX : centerY;
            double across = horizontal ? centerY : centerX;
            int containerEnd = horizontal
                    ? geometry.leftPos() + geometry.imageWidth()
                    : geometry.topPos() + geometry.imageHeight();

            for (DockSpan span : dockSpans(edge, others, size, geometry)) {
                double distance = Math.abs(across - (span.across() + span.thickness() / 2.0));
                int end = span.items().isEmpty()
                        ? containerEnd
                        : Math.max(containerEnd, end(span.items().getLast(), horizontal));
                if (distance <= bestDistance && along >= span.start() - size / 2.0 && along <= end + size) {
                    bestDistance = distance;
                    best = dockTargetIn(edge, span, along, size, geometry);
                }
            }
        }
        return best != null ? countingHidden(best, others, geometry) : null;
    }

    /** The part of one line that belongs to one row, or an empty place for a new row. */
    private record DockSpan(
            int row, int firstIndex, int start, int across, int thickness, List<ResolvedButton> items) {}

    /** Every place a button of {@code size} can be dropped on {@code edge}, with rows counted among visible buttons. */
    private static List<DockSpan> dockSpans(
            DockEdge edge, List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        boolean horizontal = isHorizontal(edge);
        EdgeLayout layout = layoutEdge(edge, buttons, geometry);
        List<DockSpan> spans = new ArrayList<>();
        int rows = 0;
        for (DockLine line : layout.lines()) {
            int across = clampAcross(edge, line.across, line.thickness, geometry);
            DockSpan span = null;
            for (LineItem item : line.items) {
                if (span == null || span.row() != item.row()) {
                    int start = line.start + item.cursor();
                    span = new DockSpan(
                            item.row(), item.index(), start, across, line.thickness, new ArrayList<>());
                    spans.add(span);
                }
                span.items().add(place(edge, line, item, geometry));
                rows = item.row() + 1;
            }
        }

        // Without room for another line, a new row would continue the last one, so it is not offered.
        int newAcross = lineAcross(edge, layout.depth(), size, geometry);
        if (rows == 0 || fitsOutward(edge, newAcross, size, geometry)) {
            int start = horizontal ? geometry.leftPos() : geometry.topPos();
            spans.add(new DockSpan(rows, 0, start, clampAcross(edge, newAcross, size, geometry), size, List.of()));
        }
        return spans;
    }

    private static int clampAcross(DockEdge edge, int across, int thickness, ScreenGeometry geometry) {
        return isHorizontal(edge)
                ? clampY(across, thickness, geometry)
                : clampToScreen(across, thickness, geometry.screenWidth());
    }

    /** Converts a row and index counted among visible buttons to ones counted among all of them. */
    private static DockTarget countingHidden(
            DockTarget target, List<ShortcutButton> buttons, ScreenGeometry geometry) {
        List<List<ShortcutButton>> rows = dockRows(buttons, target.edge());
        int row = rows.size();
        int index = 0;
        int visibleRow = 0;
        for (int i = 0; i < rows.size(); i++) {
            List<ShortcutButton> items = rows.get(i);
            List<ShortcutButton> visible =
                    items.stream().filter(button -> isVisibleInScope(button, geometry)).toList();
            if (visible.isEmpty() || visibleRow++ != target.row()) {
                continue;
            }
            row = i;
            index = target.index() < visible.size()
                    ? items.indexOf(visible.get(target.index()))
                    : items.indexOf(visible.getLast()) + 1;
            break;
        }
        return new DockTarget(
                target.edge(), row, index, target.markerX(), target.markerY(), target.markerW(), target.markerH());
    }

    /**
     * The next free place on each edge: the end of the innermost visible row that has room, or else a
     * new row. Places covered by a visible button are left out.
     */
    public static List<DockSlot> dockSlots(List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        List<ResolvedButton> visible = resolve(buttons, geometry);
        int visibleCount = visible.size();
        List<DockSlot> slots = new ArrayList<>(DOCK_EDGES.length);
        for (DockEdge edge : DOCK_EDGES) {
            DockSlot slot = nextSlot(edge, buttons, size, geometry);
            boolean covered = false;
            int sx = slot.x();
            int sy = slot.y();
            for (int i = 0; i < visibleCount; i++) {
                ResolvedButton item = visible.get(i);
                if (item.x() < sx + size
                        && sx < item.x() + item.width()
                        && item.y() < sy + size
                        && sy < item.y() + item.height()) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                slots.add(slot);
            }
        }
        return slots;
    }

    public static DockSlot nextSlot(DockEdge edge, List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        int room = isHorizontal(edge) ? geometry.imageWidth() : geometry.imageHeight();
        List<IndexedDocked> allOnEdge = collectDockedSorted(buttons, edge, null);
        int targetRow = 0;
        int targetGroup = 0;
        boolean foundRow = false;
        int n = allOnEdge.size();
        int runStart = 0;
        int row = 0;
        int newGroup = 0;
        while (runStart < n) {
            int group = allOnEdge.get(runStart).docked().group();
            newGroup = group + 1;
            int length = 0;
            int runEnd = runStart;
            while (runEnd < n && allOnEdge.get(runEnd).docked().group() == group) {
                ShortcutButton button = allOnEdge.get(runEnd).button();
                if (isVisibleInScope(button, geometry)) {
                    length += button.size() + DEFAULT_STRIP_GAP;
                }
                runEnd++;
            }
            if (!foundRow && length > 0 && length + size <= room) {
                targetRow = row;
                targetGroup = group;
                foundRow = true;
            }
            row++;
            runStart = runEnd;
        }
        if (!foundRow) {
            targetRow = row;
            targetGroup = newGroup;
        }
        return slotAtEnd(edge, targetRow, targetGroup, allOnEdge, buttons.size(), size, geometry);
    }

    /** Lays out a stand-in button on {@code edge} alone to find where a new one would land. */
    private static DockSlot slotAtEnd(
            DockEdge edge,
            int row,
            int group,
            List<IndexedDocked> allOnEdge,
            int standInIndex,
            int size,
            ScreenGeometry geometry) {
        Docked standInDocked = new Docked(edge, group, Integer.MAX_VALUE, 0, 0);
        ShortcutButton standIn = new ShortcutButton("", "", standInDocked, size, null, null, null, Map.of());
        IndexedDocked standInItem = new IndexedDocked(standInIndex, standIn, standInDocked);

        List<IndexedDocked> visibleWithStandIn = new ArrayList<>(allOnEdge.size() + 1);
        boolean inserted = false;
        for (int i = 0, n = allOnEdge.size(); i < n; i++) {
            IndexedDocked item = allOnEdge.get(i);
            if (!isVisibleInScope(item.button(), geometry)) {
                continue;
            }
            if (!inserted && item.docked().group() > group) {
                visibleWithStandIn.add(standInItem);
                inserted = true;
            }
            visibleWithStandIn.add(item);
        }
        if (!inserted) {
            visibleWithStandIn.add(standInItem);
        }

        EdgeLayout layout = layoutEdgeSorted(edge, visibleWithStandIn, geometry);
        List<DockLine> lines = layout.lines();
        for (int l = lines.size() - 1; l >= 0; l--) {
            DockLine line = lines.get(l);
            List<LineItem> items = line.items;
            for (int j = items.size() - 1; j >= 0; j--) {
                LineItem item = items.get(j);
                if (item.docked().index() == standInIndex) {
                    ResolvedButton landed = place(edge, line, item, geometry);
                    return new DockSlot(edge, row, landed.x(), landed.y(), size);
                }
            }
        }
        throw new IllegalStateException("Stand-in dock slot was not placed on edge " + edge);
    }

    private static DockTarget dockTargetIn(
            DockEdge edge, DockSpan span, double along, int size, ScreenGeometry geometry) {
        boolean horizontal = isHorizontal(edge);
        List<ResolvedButton> items = span.items();
        int index = 0;
        while (index < items.size() && along > center(items.get(index), horizontal)) {
            index++;
        }

        // An existing row shows a line in the gap; a new row shows the button's outline.
        int markerStart;
        if (items.isEmpty()) {
            markerStart = span.start();
        } else if (index < items.size()) {
            markerStart = start(items.get(index), horizontal) - DOCK_MARKER_THICKNESS;
        } else {
            markerStart = end(items.getLast(), horizontal);
        }
        int markerLength = items.isEmpty() ? size : DOCK_MARKER_THICKNESS;

        int w = horizontal ? markerLength : span.thickness();
        int h = horizontal ? span.thickness() : markerLength;
        int x = clampToScreen(horizontal ? markerStart : span.across(), w, geometry.screenWidth());
        int y = clampY(horizontal ? span.across() : markerStart, h, geometry);
        return new DockTarget(edge, span.row(), span.firstIndex() + index, x, y, w, h);
    }

    private static int start(ResolvedButton item, boolean horizontal) {
        return horizontal ? item.x() : item.y();
    }

    private static int end(ResolvedButton item, boolean horizontal) {
        return horizontal ? item.x() + item.width() : item.y() + item.height();
    }

    private static double center(ResolvedButton item, boolean horizontal) {
        return (start(item, horizontal) + end(item, horizontal)) / 2.0;
    }

    // ── Snapping ───────────────────────────────────────────────────────────────

    private record SnapAxis(int snappedCoord, int guideLine, int distance) {}

    /** Finds the closest snap target along one axis; {@code horizontal} selects x/width over y/height. */
    private static SnapAxis findBestSnap(
            int coord,
            int size,
            int containerStart,
            int containerSpan,
            List<ResolvedButton> others,
            boolean horizontal,
            int threshold) {
        SnapAxis best = snapToSpan(null, coord, size, containerStart, containerSpan, DEFAULT_EDGE_GAP, threshold);
        for (ResolvedButton other : others) {
            int start = horizontal ? other.x() : other.y();
            int span = horizontal ? other.width() : other.height();
            best = snapToSpan(best, coord, size, start, span, DEFAULT_STRIP_GAP, threshold);
        }
        return best;
    }

    /** Considers aligning to a span's edges and center, or sitting {@code gap} pixels outside either end. */
    private static SnapAxis snapToSpan(
            SnapAxis best, int coord, int size, int start, int span, int gap, int threshold) {
        int end = start + span;
        int center = start + span / 2;
        best = considerSnap(best, coord, start, start, threshold);
        best = considerSnap(best, coord, end - size, end, threshold);
        best = considerSnap(best, coord, center - size / 2, center, threshold);
        best = considerSnap(best, coord, start - size - gap, start - gap, threshold);
        return considerSnap(best, coord, end + gap, end + gap, threshold);
    }

    private static SnapAxis considerSnap(SnapAxis current, int coord, int targetCoord, int guideLine, int threshold) {
        int dist = Math.abs(coord - targetCoord);
        if (dist <= threshold && (current == null || dist < current.distance())) {
            return new SnapAxis(targetCoord, guideLine, dist);
        }
        return current;
    }

    /** Recomputes layout only when geometry or preset revision changes. */
    public static final class Cache {

        private long lastRevision = Long.MIN_VALUE;
        private ScreenGeometry lastGeometry;
        private List<ResolvedButton> cached = List.of();

        public List<ResolvedButton> getOrResolve(
                long revision, Preset preset, ScreenGeometry geometry) {
            if (revision != lastRevision || !geometry.equals(lastGeometry)) {
                lastRevision = revision;
                lastGeometry = geometry;
                cached = resolve(preset, geometry);
            }
            return cached;
        }

        /** Zero-allocation fast path checking primitive geometry fields before allocating a {@link ScreenGeometry}. */
        public List<ResolvedButton> getOrResolve(
                long revision,
                Preset preset,
                int screenWidth,
                int screenHeight,
                int leftPos,
                int topPos,
                int imageWidth,
                int imageHeight,
                int recipeBookWidth,
                int effectsColumnWidth,
                int tabHeight,
                boolean playerInventory,
                int screenTop,
                String menuTitle) {
            ScreenGeometry g = lastGeometry;
            if (revision == lastRevision
                    && g != null
                    && g.screenWidth() == screenWidth
                    && g.screenHeight() == screenHeight
                    && g.leftPos() == leftPos
                    && g.topPos() == topPos
                    && g.imageWidth() == imageWidth
                    && g.imageHeight() == imageHeight
                    && g.recipeBookWidth() == recipeBookWidth
                    && g.effectsColumnWidth() == effectsColumnWidth
                    && g.tabHeight() == tabHeight
                    && g.playerInventory() == playerInventory
                    && g.screenTop() == screenTop
                    && Objects.equals(g.menuTitle(), menuTitle)) {
                return cached;
            }
            lastRevision = revision;
            lastGeometry = new ScreenGeometry(
                    screenWidth,
                    screenHeight,
                    leftPos,
                    topPos,
                    imageWidth,
                    imageHeight,
                    recipeBookWidth,
                    effectsColumnWidth,
                    tabHeight,
                    playerInventory,
                    screenTop,
                    menuTitle);
            cached = resolve(preset, lastGeometry);
            return cached;
        }

        public void clear() {
            lastRevision = Long.MIN_VALUE;
            lastGeometry = null;
            cached = List.of();
        }
    }
}
