package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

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

    /** {@code tabHeight} is how far tabs stick out above and below the container, as in the creative inventory. */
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
            boolean playerInventory) {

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

    private static final Comparator<IndexedDocked> DOCKED_ORDER =
            Comparator.comparingInt((IndexedDocked item) -> item.docked().order())
                    .thenComparingInt(IndexedDocked::index);

    /**
     * Resolves all visible buttons for {@code geometry}, preserving the input draw order so
     * overlapping buttons hit-test deterministically.
     */
    public static List<ResolvedButton> resolve(List<ShortcutButton> buttons, ScreenGeometry geometry) {
        if (buttons == null || buttons.isEmpty() || geometry == null) {
            return List.of();
        }

        ResolvedButton[] slots = new ResolvedButton[buttons.size()];
        Map<DockEdge, TreeMap<Integer, List<IndexedDocked>>> dockedGroups = null;

        for (int i = 0; i < buttons.size(); i++) {
            ShortcutButton button = buttons.get(i);
            if (button == null || !isVisibleInScope(button, geometry)) {
                continue;
            }
            switch (button.placement()) {
                case Anchored anchored -> slots[i] = resolveAnchored(button, anchored, geometry);
                case Docked docked -> {
                    if (dockedGroups == null) {
                        dockedGroups = new EnumMap<>(DockEdge.class);
                    }
                    dockedGroups
                            .computeIfAbsent(docked.edge(), _ -> new TreeMap<>())
                            .computeIfAbsent(docked.group(), _ -> new ArrayList<>())
                            .add(new IndexedDocked(i, button, docked));
                }
            }
        }

        if (dockedGroups != null) {
            for (var edgeEntry : dockedGroups.entrySet()) {
                resolveDockedEdge(edgeEntry.getKey(), edgeEntry.getValue(), geometry, slots);
            }
        }

        List<ResolvedButton> out = new ArrayList<>(buttons.size());
        for (ResolvedButton resolved : slots) {
            if (resolved != null) {
                out.add(resolved);
            }
        }
        return List.copyOf(out);
    }

    private static boolean isVisibleInScope(ShortcutButton button, ScreenGeometry geometry) {
        return button.scope() != ScreenScope.PLAYER_INVENTORY_ONLY || geometry.playerInventory();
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

    private static void resolveDockedEdge(
            DockEdge edge,
            TreeMap<Integer, List<IndexedDocked>> groups,
            ScreenGeometry geometry,
            ResolvedButton[] slots) {
        int stackOffset = 0;

        for (List<IndexedDocked> groupItems : groups.values()) {
            groupItems.sort(DOCKED_ORDER);
            int groupThickness = 0;
            for (IndexedDocked item : groupItems) {
                groupThickness = Math.max(groupThickness, item.button().size());
            }

            int cursor = 0;
            for (IndexedDocked item : groupItems) {
                ShortcutButton button = item.button();
                Docked docked = item.docked();
                int size = button.size();

                int rawX = switch (edge) {
                    case TOP, BOTTOM -> geometry.leftPos() + cursor + docked.offsetX();
                    case LEFT -> geometry.leftPos()
                            - geometry.recipeBookWidth()
                            - DEFAULT_EDGE_GAP
                            - stackOffset
                            - groupThickness
                            + (groupThickness - size)
                            + docked.offsetX();
                    case RIGHT -> geometry.leftPos()
                            + geometry.imageWidth()
                            + geometry.effectsColumnWidth()
                            + DEFAULT_EDGE_GAP
                            + stackOffset
                            + docked.offsetX();
                };

                int rawY = switch (edge) {
                    case TOP -> geometry.topPos()
                            - geometry.tabHeight()
                            - DEFAULT_EDGE_GAP
                            - stackOffset
                            - groupThickness
                            + (groupThickness - size)
                            + docked.offsetY();
                    case BOTTOM -> geometry.topPos()
                            + geometry.imageHeight()
                            + geometry.tabHeight()
                            + DEFAULT_EDGE_GAP
                            + stackOffset
                            + docked.offsetY();
                    case LEFT, RIGHT -> geometry.topPos() + cursor + docked.offsetY();
                };

                slots[item.index()] = placeClamped(button, rawX, rawY, size, geometry);
                cursor += size + DEFAULT_STRIP_GAP;
            }

            stackOffset += groupThickness + DEFAULT_STRIP_GAP;
        }
    }

    private static ResolvedButton placeClamped(
            ShortcutButton button, int rawX, int rawY, int size, ScreenGeometry geometry) {
        int clampedX = clampToScreen(rawX, size, geometry.screenWidth());
        int clampedY = clampToScreen(rawY, size, geometry.screenHeight());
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

    static int clampToScreen(int pos, int size, int screenSpan) {
        if (screenSpan <= 0) {
            return Math.max(0, pos);
        }
        if (screenSpan < size + 2 * SCREEN_MARGIN) {
            return Math.clamp(pos, 0, Math.max(0, screenSpan - size));
        }
        return Math.clamp(pos, SCREEN_MARGIN, screenSpan - size - SCREEN_MARGIN);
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
        y = clampToScreen(y, size, geometry.screenHeight());
        return new SnapResult(x, y, List.copyOf(guides));
    }

    private static int snapToGrid(int coord, int containerStart, int step) {
        int origin = containerStart + gridOffset(step);
        return origin + Math.round((float) (coord - origin) / step) * step;
    }

    /** Where the grid starts within the container. Whole and half slot steps line up with the slot columns. */
    static int gridOffset(int step) {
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
    static Anchored moveTo(Anchored placement, int x, int y, int size, ScreenGeometry geometry) {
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
    static Anchored reanchor(Anchored placement, Anchor anchor, ScreenGeometry geometry) {
        return new Anchored(
                anchor,
                placement.offsetX() + anchorX(placement.anchor(), geometry) - anchorX(anchor, geometry),
                placement.offsetY() + anchorY(placement.anchor(), geometry) - anchorY(anchor, geometry),
                true);
    }

    // ── Docking ────────────────────────────────────────────────────────────────

    /** Buttons docked to {@code edge} as rows from the container outward, each in display order. */
    static List<List<ShortcutButton>> dockRows(List<ShortcutButton> buttons, DockEdge edge) {
        TreeMap<Integer, List<IndexedDocked>> groups = new TreeMap<>();
        for (int i = 0; i < buttons.size(); i++) {
            ShortcutButton button = buttons.get(i);
            if (button.placement() instanceof Docked docked && docked.edge() == edge) {
                groups.computeIfAbsent(docked.group(), _ -> new ArrayList<>())
                        .add(new IndexedDocked(i, button, docked));
            }
        }
        return groups.values().stream()
                .map(row -> row.stream().sorted(DOCKED_ORDER).map(IndexedDocked::button).toList())
                .toList();
    }

    /**
     * Finds the dock position for a button of {@code size} whose center is at the given point, or
     * null if no edge is close enough. {@code others} must not include the button being dragged, but
     * must include buttons hidden on this screen.
     */
    static DockTarget findDockTarget(
            double centerX, double centerY, int size, List<ShortcutButton> others, ScreenGeometry geometry) {
        List<ResolvedButton> visible = resolve(others, geometry);
        DockTarget best = null;
        double bestDistance = DOCK_RANGE;

        for (DockEdge edge : DockEdge.values()) {
            boolean horizontal = edge == DockEdge.TOP || edge == DockEdge.BOTTOM;
            double outward = switch (edge) {
                case TOP -> geometry.topPos() - centerY;
                case BOTTOM -> centerY - geometry.topPos() - geometry.imageHeight();
                case LEFT -> geometry.leftPos() - geometry.recipeBookWidth() - centerX;
                case RIGHT -> centerX - geometry.leftPos() - geometry.imageWidth() - geometry.effectsColumnWidth();
            };
            int start = horizontal ? geometry.leftPos() : geometry.topPos();
            int containerEnd = start + (horizontal ? geometry.imageWidth() : geometry.imageHeight());
            double along = horizontal ? centerX : centerY;

            List<List<ResolvedButton>> rows = resolvedDockRows(visible, edge);
            int rowOffset = DEFAULT_EDGE_GAP;
            for (int row = 0; row <= rows.size(); row++) {
                List<ResolvedButton> items = row < rows.size() ? rows.get(row) : List.of();
                int thickness = items.stream().mapToInt(ResolvedButton::width).max().orElse(size);
                int rowEnd = items.isEmpty() ? containerEnd : Math.max(containerEnd, end(items.getLast(), horizontal));
                double distance = Math.abs(outward - (rowOffset + thickness / 2.0));

                if (distance <= bestDistance && along >= start - size / 2.0 && along <= rowEnd + size) {
                    bestDistance = distance;
                    best = dockTargetInRow(edge, row, items, along, start, rowOffset, thickness, size, geometry);
                }
                rowOffset += thickness + DEFAULT_STRIP_GAP;
            }
        }
        return best != null ? countingHidden(best, others, geometry) : null;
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
    static List<DockSlot> dockSlots(List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        List<ResolvedButton> visible = resolve(buttons, geometry);
        List<DockSlot> slots = new ArrayList<>();
        for (DockEdge edge : DockEdge.values()) {
            DockSlot slot = nextSlot(edge, buttons, size, geometry);
            boolean covered = visible.stream().anyMatch(item -> item.x() < slot.x() + size
                    && slot.x() < item.x() + item.width()
                    && item.y() < slot.y() + size
                    && slot.y() < item.y() + item.height());
            if (!covered) {
                slots.add(slot);
            }
        }
        return slots;
    }

    static DockSlot nextSlot(DockEdge edge, List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        boolean horizontal = edge == DockEdge.TOP || edge == DockEdge.BOTTOM;
        int containerEnd = horizontal
                ? geometry.leftPos() + geometry.imageWidth()
                : geometry.topPos() + geometry.imageHeight();
        List<List<ShortcutButton>> rows = dockRows(buttons, edge);
        int newGroup = 0;
        for (int row = 0; row < rows.size(); row++) {
            int group = ((Docked) rows.get(row).getFirst().placement()).group();
            newGroup = group + 1;
            if (rows.get(row).stream().noneMatch(button -> isVisibleInScope(button, geometry))) {
                continue;
            }
            DockSlot slot = slotAtEnd(edge, row, group, buttons, size, geometry);
            if ((horizontal ? slot.x() : slot.y()) + size <= containerEnd) {
                return slot;
            }
        }
        return slotAtEnd(edge, rows.size(), newGroup, buttons, size, geometry);
    }

    /** Lays out a stand-in button to find where a new one would land. */
    private static DockSlot slotAtEnd(
            DockEdge edge, int row, int group, List<ShortcutButton> buttons, int size, ScreenGeometry geometry) {
        List<ShortcutButton> withNew = new ArrayList<>(buttons);
        withNew.add(new ShortcutButton(
                "", "", new Docked(edge, group, Integer.MAX_VALUE, 0, 0), size, null, null, null, null, Map.of()));
        ResolvedButton landed = resolve(withNew, geometry).getLast();
        return new DockSlot(edge, row, landed.x(), landed.y(), size);
    }

    private static List<List<ResolvedButton>> resolvedDockRows(List<ResolvedButton> resolved, DockEdge edge) {
        Map<String, ResolvedButton> byId = new HashMap<>();
        for (ResolvedButton item : resolved) {
            byId.put(item.button().id(), item);
        }
        return dockRows(resolved.stream().map(ResolvedButton::button).toList(), edge).stream()
                .map(row -> row.stream().map(button -> byId.get(button.id())).toList())
                .toList();
    }

    private static DockTarget dockTargetInRow(
            DockEdge edge,
            int row,
            List<ResolvedButton> items,
            double along,
            int start,
            int rowOffset,
            int thickness,
            int size,
            ScreenGeometry geometry) {
        boolean horizontal = edge == DockEdge.TOP || edge == DockEdge.BOTTOM;
        int index = 0;
        while (index < items.size() && along > center(items.get(index), horizontal)) {
            index++;
        }

        // An existing row shows a line in the gap; a new row shows the button's outline.
        int markerStart;
        if (items.isEmpty()) {
            markerStart = start;
        } else if (index < items.size()) {
            markerStart = start(items.get(index), horizontal) - DOCK_MARKER_THICKNESS;
        } else {
            markerStart = end(items.getLast(), horizontal);
        }
        int markerLength = items.isEmpty() ? size : DOCK_MARKER_THICKNESS;
        int across = switch (edge) {
            case TOP -> geometry.topPos() - rowOffset - thickness;
            case BOTTOM -> geometry.topPos() + geometry.imageHeight() + rowOffset;
            case LEFT -> geometry.leftPos() - geometry.recipeBookWidth() - rowOffset - thickness;
            case RIGHT -> geometry.leftPos() + geometry.imageWidth() + geometry.effectsColumnWidth() + rowOffset;
        };

        int w = horizontal ? markerLength : thickness;
        int h = horizontal ? thickness : markerLength;
        int x = clampToScreen(horizontal ? markerStart : across, w, geometry.screenWidth());
        int y = clampToScreen(horizontal ? across : markerStart, h, geometry.screenHeight());
        return new DockTarget(edge, row, index, x, y, w, h);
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
        if (others != null) {
            for (ResolvedButton other : others) {
                int start = horizontal ? other.x() : other.y();
                int span = horizontal ? other.width() : other.height();
                best = snapToSpan(best, coord, size, start, span, DEFAULT_STRIP_GAP, threshold);
            }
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
                long revision, List<ShortcutButton> buttons, ScreenGeometry geometry) {
            if (revision != lastRevision || !geometry.equals(lastGeometry)) {
                lastRevision = revision;
                lastGeometry = geometry;
                cached = resolve(buttons, geometry);
            }
            return cached;
        }

        public void invalidate() {
            lastRevision = Long.MIN_VALUE;
            lastGeometry = null;
            cached = List.of();
        }
    }
}
