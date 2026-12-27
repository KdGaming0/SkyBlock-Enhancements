package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonLayout.DockTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Placement;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.VanillaIcon;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Editing state behind {@link ButtonEditorScreen}: the unsaved layout, selection, and Undo/Redo.
 * Every edit goes through here, and nothing in this class touches Minecraft or the saved store.
 */
final class ButtonEditorSession {

    private static final int MAX_UNDO_DEPTH = 100;

    private final History<StoreData> history;
    private final String openedPresetId;

    /** Set-based selection (single item in v2.1; ready for v2.2 box multi-select). */
    private final Set<String> selectedIds = new LinkedHashSet<>();

    /** Consecutive edits with the same tag (typing in one text box, or nudging) share a single undo step. */
    private String lastCoalesceTag;
    private StoreData beforeLiveEdit;

    private StyleClipboard copiedStyle;

    private record StyleClipboard(ButtonStyle style, int size, int color) {}

    ButtonEditorSession(StoreData initial) {
        this.history = new History<>(initial, MAX_UNDO_DEPTH);
        this.openedPresetId = initial.activePreset().id();
    }

    StoreData data() {
        return history.current();
    }

    /** Whether closing now would lose edits. Undoing back to the start counts as unchanged. */
    boolean isDirty() {
        return history.isDirty();
    }

    // ── Selection ──────────────────────────────────────────────────────────────

    ShortcutButton selected() {
        return selectedIds.isEmpty() ? null : findButton(selectedIds.iterator().next());
    }

    boolean isSelected(String buttonId) {
        return selectedIds.contains(buttonId);
    }

    void select(String buttonId) {
        clearSelection();
        selectedIds.add(buttonId);
    }

    void clearSelection() {
        selectedIds.clear();
        endTypingRun();
    }

    ShortcutButton findButton(String buttonId) {
        return activePreset().findButton(buttonId);
    }

    /** Makes the next text edit start a new undo step. */
    void endTypingRun() {
        lastCoalesceTag = null;
    }

    // ── Button edits ───────────────────────────────────────────────────────────

    void editSelected(UnaryOperator<ShortcutButton> transform) {
        editSelected(null, transform);
    }

    void editSelected(String coalesceTag, UnaryOperator<ShortcutButton> transform) {
        ShortcutButton selected = selected();
        if (selected == null) {
            return;
        }
        apply(coalesceTag, mapButtons(Set.of(selected.id()), transform));
    }

    private void apply(String coalesceTag, StoreData updated) {
        if (updated.equals(data())) {
            // Must not claim the tag: the next real edit still needs its own undo step.
            return;
        }
        if (coalesceTag != null && coalesceTag.equals(lastCoalesceTag)) {
            history.replaceCurrent(updated);
        } else {
            history.push(updated);
            lastCoalesceTag = coalesceTag;
        }
    }

    /** Adds a button at the end of a dock row. A {@code row} past the last one starts a new row. */
    void addButtonAt(DockEdge edge, int row, String label) {
        ShortcutButton button = newButton(new Docked(edge, 0, 0, 0, 0), label);
        addAndSelect(button, preset -> withDocked(preset, button.id(), edge, row, Integer.MAX_VALUE));
    }

    void addFreeButton(Anchored placement, String label) {
        addAndSelect(newButton(placement, label), UnaryOperator.identity());
    }

    /** A button with the preset's default look and menus. */
    private ShortcutButton newButton(Placement placement, String label) {
        Preset active = activePreset();
        return new ShortcutButton(
                ButtonModel.newId(ButtonModel.BUTTON_ID_PREFIX),
                label,
                placement,
                active.defaultSize(),
                new VanillaIcon("minecraft:compass"),
                active.defaultStyle(),
                active.defaultShowIn(),
                Map.of(ClickTrigger.LEFT, new RunCommand("/warp hub")),
                active.defaultColor());
    }

    void duplicateSelected() {
        ShortcutButton selected = selected();
        if (selected == null) {
            return;
        }
        ShortcutButton copy = selected.withId(ButtonModel.newId(ButtonModel.BUTTON_ID_PREFIX));
        switch (selected.placement()) {
            case Anchored free -> addAndSelect(
                    copy.withPlacement(free.withOffset(free.offsetX() + selected.size() + 2, free.offsetY())),
                    UnaryOperator.identity());
            case Docked _ -> {
                DockPosition position = dockPosition(selected.id());
                addAndSelect(copy, preset -> withDocked(
                        preset, copy.id(), position.edge(), position.row(), position.index() + 1));
            }
        }
    }

    /** {@code place} moves the new button to where it belongs, as part of the same undo step. */
    private void addAndSelect(ShortcutButton button, UnaryOperator<Preset> place) {
        push(data().mapActivePreset(preset -> {
            List<ShortcutButton> buttons = new ArrayList<>(preset.buttons());
            buttons.add(button);
            return place.apply(preset.withButtons(buttons));
        }));
        select(button.id());
    }

    void deleteSelected() {
        if (selectedIds.isEmpty()) {
            return;
        }
        push(data().mapActivePreset(preset -> preset.withButtons(
                preset.buttons().stream().filter(button -> !isSelected(button.id())).toList())));
        clearSelection();
    }

    void nudgeSelected(int dx, int dy) {
        apply("nudge", mapButtons(selectedIds, button -> button.withPlacement(switch (button.placement()) {
            case Anchored free -> free.withOffset(free.offsetX() + dx, free.offsetY() + dy);
            case Docked(var edge, int group, int order, int x, int y) ->
                    new Docked(edge, group, order, x + dx, y + dy);
        })));
    }

    /** Puts a nudged docked button back in line with its row. */
    void resetSelectedNudge() {
        editSelected(button -> button.placement() instanceof Docked(var edge, int group, int order, _, _)
                ? button.withPlacement(new Docked(edge, group, order, 0, 0))
                : button);
    }

    // ── Styling ────────────────────────────────────────────────────────────────

    /** Size of the next button added. */
    int defaultSize() {
        return activePreset().defaultSize();
    }

    /** Buttons with a style of their own keep it. */
    void setDefaultStyle(ButtonStyle style) {
        push(data().mapActivePreset(preset -> preset.withDefaultStyle(style)));
    }

    /** Buttons with a size of their own keep it. */
    void setDefaultSize(int size) {
        push(data().mapActivePreset(preset -> preset.withDefaultSize(size)));
    }

    /** Whether the selected button has its own style, size or color. */
    boolean isSelectedCustom() {
        ShortcutButton selected = selected();
        return selected != null && activePreset().isCustomLook(selected);
    }

    boolean hasSelectedCustomShowIn() {
        ShortcutButton selected = selected();
        return selected != null && activePreset().isCustomShowIn(selected);
    }

    void resetSelectedShowIn() {
        ShowIn standard = activePreset().defaultShowIn();
        editSelected(button -> button.withShowIn(standard));
    }

    /** Limits the whole preset, without changing the menus of its buttons. */
    void setPresetShowIn(ShowIn showIn) {
        push(data().mapActivePreset(preset -> preset.withShowIn(showIn)));
    }

    /** Whether the preset leaves out every kind of menu the selected button is meant for. */
    boolean isSelectedHiddenByPreset() {
        ShortcutButton selected = selected();
        return selected != null
                && !selected.showIn().isNowhere()
                && !activePreset().isShownInAnyMenu(selected);
    }

    /** Whether the preset leaves out some of the menus the selected button is meant for. */
    boolean isSelectedLimitedByPreset() {
        ShortcutButton selected = selected();
        return selected != null && activePreset().showIn().leavesOutSomeOf(selected.showIn());
    }

    /** Buttons with menus of their own keep them. */
    void setDefaultShowIn(ShowIn showIn) {
        push(data().mapActivePreset(preset -> preset.withDefaultShowIn(showIn)));
    }

    void resetSelectedLook() {
        editSelected(withDefaultLook(activePreset()));
    }

    /** Gives every button the default look and menus. */
    void resetAllCustom() {
        push(data().mapActivePreset(preset -> preset.withButtons(preset.buttons().stream()
                .map(button -> withDefaultLook(preset).apply(button).withShowIn(preset.defaultShowIn()))
                .toList())));
    }

    private static UnaryOperator<ShortcutButton> withDefaultLook(Preset preset) {
        return button -> button.withStyle(preset.defaultStyle())
                .withSize(preset.defaultSize())
                .withColor(preset.defaultColor());
    }

    /** Remembers the selected button's style and size for {@link #pasteStyle()}. */
    void copyStyle() {
        ShortcutButton selected = selected();
        if (selected != null) {
            copiedStyle = new StyleClipboard(selected.style(), selected.size(), selected.color());
        }
    }

    boolean canPasteStyle() {
        return copiedStyle != null;
    }

    void pasteStyle() {
        if (copiedStyle != null) {
            editSelected(button -> button.withStyle(copiedStyle.style())
                    .withSize(copiedStyle.size())
                    .withColor(copiedStyle.color()));
        }
    }

    private StoreData mapButtons(Set<String> buttonIds, UnaryOperator<ShortcutButton> transform) {
        return data().mapActivePreset(preset -> mapButtons(preset, buttonIds, transform));
    }

    private static Preset mapButtons(
            Preset preset, Set<String> buttonIds, UnaryOperator<ShortcutButton> transform) {
        return preset.withButtons(preset.buttons().stream()
                .map(button -> buttonIds.contains(button.id()) ? transform.apply(button) : button)
                .toList());
    }

    // ── Docking ────────────────────────────────────────────────────────────────

    /** A docked button's place on its edge. Rows count outward from the container. */
    record DockPosition(DockEdge edge, int row, int rowCount, int index, int rowSize) {

        boolean canMoveOutward() {
            return row < rowCount - 1 || rowSize > 1;
        }
    }

    /** Returns null if the button is missing or not docked. */
    DockPosition dockPosition(String buttonId) {
        ShortcutButton button = findButton(buttonId);
        if (button == null || !(button.placement() instanceof Docked docked)) {
            return null;
        }
        List<List<ShortcutButton>> rows = ButtonLayout.dockRows(activePreset().buttons(), docked.edge());
        for (int row = 0; row < rows.size(); row++) {
            int index = rows.get(row).indexOf(button);
            if (index >= 0) {
                return new DockPosition(docked.edge(), row, rows.size(), index, rows.get(row).size());
            }
        }
        return null;
    }

    /** Docks the selected button at the end of the row closest to the container. */
    void dockSelected(DockEdge edge) {
        ShortcutButton selected = selected();
        if (selected != null) {
            push(docking(selected.id(), edge, 0, Integer.MAX_VALUE));
        }
    }

    void moveSelectedInRow(int delta) {
        DockPosition position = selectedDockPosition();
        if (position != null) {
            int index = Math.clamp(position.index() + delta, 0, position.rowSize() - 1);
            push(docking(selected().id(), position.edge(), position.row(), index));
        }
    }

    /** Moves the selected button one row outward (starting a new row if needed) or back inward. */
    void moveSelectedToNextRow(boolean outward) {
        DockPosition position = selectedDockPosition();
        if (position == null || (outward ? !position.canMoveOutward() : position.row() == 0)) {
            return;
        }
        // Taking the only button out of a row removes that row, so the next one takes its number.
        int outwardRow = position.rowSize() == 1 ? position.row() : position.row() + 1;
        push(docking(
                selected().id(),
                position.edge(),
                outward ? outwardRow : position.row() - 1,
                position.index()));
    }

    private DockPosition selectedDockPosition() {
        ShortcutButton selected = selected();
        return selected != null ? dockPosition(selected.id()) : null;
    }

    private StoreData docking(String buttonId, DockEdge edge, int row, int index) {
        return data().mapActivePreset(preset -> withDocked(preset, buttonId, edge, row, index));
    }

    /**
     * Docks one of the preset's buttons at a row and index that are counted without it. One row past
     * the last starts a new row. The edge is renumbered, so saved orders never tie.
     */
    private static Preset withDocked(Preset preset, String buttonId, DockEdge edge, int row, int index) {
        ShortcutButton button = preset.findButton(buttonId);
        if (button == null) {
            return preset;
        }
        List<ShortcutButton> others =
                preset.buttons().stream().filter(other -> !other.id().equals(buttonId)).toList();
        List<List<ShortcutButton>> rows = new ArrayList<>(ButtonLayout.dockRows(others, edge));
        if (row >= rows.size()) {
            rows.add(List.of(button));
        } else {
            List<ShortcutButton> items = new ArrayList<>(rows.get(row));
            items.add(Math.clamp(index, 0, items.size()), button);
            rows.set(row, items);
        }
        return renumbered(preset, rows, edge, buttonId);
    }

    /** Numbers {@code rows} from 0, keeping nudge offsets except for {@code movedId}. */
    private static Preset renumbered(
            Preset preset, List<List<ShortcutButton>> rows, DockEdge edge, String movedId) {
        Map<String, Docked> placements = new HashMap<>();
        for (int row = 0; row < rows.size(); row++) {
            for (int index = 0; index < rows.get(row).size(); index++) {
                ShortcutButton button = rows.get(row).get(index);
                boolean keepNudge = !button.id().equals(movedId) && button.placement() instanceof Docked;
                Docked old = keepNudge ? (Docked) button.placement() : null;
                placements.put(button.id(), new Docked(
                        edge, row, index, old != null ? old.offsetX() : 0, old != null ? old.offsetY() : 0));
            }
        }
        return mapButtons(
                preset, placements.keySet(), button -> button.withPlacement(placements.get(button.id())));
    }

    // ── Dragging & live changes ───────────────────────────────────────────────────────────────

    void beginLiveEdit() {
        beforeLiveEdit = data();
    }

    /** Moves a button live without recording undo steps until {@link #commitLiveEdit()}. */
    void previewDrag(String buttonId, Placement placement) {
        history.replaceCurrent(mapButtons(Set.of(buttonId), button -> button.withPlacement(placement)));
    }

    /** Like {@link #previewDrag}, for the selected button's color. */
    void previewSelectedColor(int color) {
        history.replaceCurrent(mapButtons(selectedIds, button -> button.withColor(color)));
    }

    /**
     * Like {@link #previewDrag}. Buttons with a color of their own keep it. This always starts from the
     * layout before the edit, so passing over such a color does not make its button follow along.
     */
    void previewDefaultColor(int color) {
        history.replaceCurrent(beforeLiveEdit.mapActivePreset(preset -> preset.withDefaultColor(color)));
    }

    /** Docks the dragged button at the drop position; still part of the drag's single undo step. */
    void dropDocked(String buttonId, DockTarget target) {
        history.replaceCurrent(docking(buttonId, target.edge(), target.row(), target.index()));
    }

    /** Records everything since {@link #beginLiveEdit()} as one undo step. */
    void commitLiveEdit() {
        if (beforeLiveEdit == null) {
            return;
        }
        StoreData dragged = data();
        history.replaceCurrent(beforeLiveEdit);
        push(dragged);
        beforeLiveEdit = null;
    }

    void cancelLiveEdit() {
        if (beforeLiveEdit != null) {
            history.replaceCurrent(beforeLiveEdit);
            beforeLiveEdit = null;
        }
    }

    // ── Presets ────────────────────────────────────────────────────────────────

    Preset activePreset() {
        return data().activePreset();
    }

    /** The preset that was active when the editor opened. It may have been deleted since. */
    String openedPresetId() {
        return openedPresetId;
    }

    void selectPreset(String presetId) {
        if (activePreset().id().equals(presetId)) {
            return;
        }
        push(data().withActivePreset(presetId));
        clearSelection();
    }

    /** Adds and activates a preset that starts out with {@code buttons}. */
    void createPreset(String name, List<ShortcutButton> buttons) {
        appendAndActivate(
                new Preset(ButtonModel.newId(ButtonModel.PRESET_ID_PREFIX), newName(name), List.of(), buttons));
    }

    /**
     * Adds and activates a preset from somewhere else. Islands that another preset has stay there. If that
     * leaves none, it is not activated: it was not made for everywhere, but would become the normal preset.
     * It keeps its id if that is free, so that presets that switch to each other can be imported one by one.
     */
    void importPreset(Preset preset) {
        Preset imported = withFreeId(preset).withName(newName(preset.name())).withAreas(
                preset.areas().stream().filter(island -> data().presetFor(island) == null).toList());
        append(imported, hasOnlyTakenIslands(preset) ? activePreset().id() : imported.id());
    }

    private Preset withFreeId(Preset preset) {
        if (data().findById(preset.id()) == null) {
            return preset;
        }
        String id = ButtonModel.newId(ButtonModel.PRESET_ID_PREFIX);
        SwitchPreset toItself = new SwitchPreset(preset.id());
        List<ShortcutButton> buttons = new ArrayList<>();
        for (ShortcutButton button : preset.buttons()) {
            ShortcutButton updated = button;
            for (ClickTrigger trigger : button.actions().keySet()) {
                if (toItself.equals(button.actionFor(trigger))) {
                    updated = updated.withAction(trigger, new SwitchPreset(id));
                }
            }
            buttons.add(updated);
        }
        return preset.withId(id).withButtons(buttons);
    }

    /** Whether the preset is only for islands that other presets already have. */
    boolean hasOnlyTakenIslands(Preset preset) {
        return !preset.areas().isEmpty()
                && preset.areas().stream().allMatch(island -> data().presetFor(island) != null);
    }

    /** Can be called for every typed character: a run of renames is one undo step. */
    void renameActivePreset(String name) {
        String trimmed = name.trim();
        if (!trimmed.isEmpty()) {
            Preset active = activePreset();
            String free = freeName(trimmed, active);
            apply("preset_name:" + active.id(), data().mapActivePreset(preset -> preset.withName(free)));
        }
    }

    /** For a preset that is about to be added. */
    private String newName(String name) {
        return freeName(cut(name.trim(), ButtonModel.MAX_PRESET_NAME), null);
    }

    /**
     * With a number if another preset than {@code own} has this name, since presets can be switched to by name,
     * which ignores case.
     */
    private String freeName(String name, Preset own) {
        String free = name;
        for (int number = 2; isNameTaken(free, own); number++) {
            String suffix = " " + number;
            int room = Math.max(name.length(), ButtonModel.MAX_PRESET_NAME) - suffix.length();
            free = cut(name, room) + suffix;
        }
        return free;
    }

    private boolean isNameTaken(String name, Preset own) {
        return data().presets().stream().anyMatch(preset -> preset != own && preset.name().equalsIgnoreCase(name));
    }

    private static String cut(String name, int maxLength) {
        return name.length() > maxLength ? name.substring(0, maxLength).trim() : name;
    }

    /** Gives a SkyBlock island to the active preset, or takes it away. Another preset's stays there. */
    void toggleIsland(String island) {
        Preset active = activePreset();
        Preset owner = data().presetFor(island);
        if (owner == null || owner == active) {
            push(data().withIsland(island, owner == null ? active.id() : null));
        }
    }

    /** False if the button's islands are all ones that the preset is not shown on. */
    boolean isShownOnAnyIsland(ShortcutButton button) {
        return data().isShownAnywhere(activePreset(), button.islands());
    }

    /** The copy is not bound to any SkyBlock area, since two presets cannot share one. */
    void duplicateActivePreset(String name) {
        Preset active = activePreset();
        appendAndActivate(new Preset(
                ButtonModel.newId(ButtonModel.PRESET_ID_PREFIX),
                newName(name),
                List.of(),
                active.buttons(),
                active.defaultStyle(),
                active.defaultSize(),
                active.defaultColor(),
                active.defaultShowIn(),
                active.showIn()));
    }

    /** Goes back to the preset that the editor opened with, if there still is one. */
    void deleteActivePreset() {
        if (data().presets().size() <= 1) {
            return;
        }
        Preset active = activePreset();
        List<Preset> remaining =
                data().presets().stream().filter(preset -> !preset.id().equals(active.id())).toList();
        StoreData updated = data().withPresets(openedPresetId, remaining);
        push(updated.withActivePreset(ButtonStore.startingPreset(updated, openedPresetId).id()));
        clearSelection();
    }

    /** A useful default for Switch Preset: the first preset that is not already active. */
    String firstOtherPresetId() {
        Preset active = activePreset();
        return data().presets().stream()
                .filter(preset -> preset != active)
                .findFirst()
                .orElse(active)
                .id();
    }

    /** The name of a preset, or null if it does not exist, such as after deleting it. */
    String presetDisplayName(String presetId) {
        Preset preset = ButtonStore.findPreset(data().presets(), presetId);
        return preset != null ? preset.name() : null;
    }

    private void appendAndActivate(Preset preset) {
        append(preset, preset.id());
    }

    private void append(Preset preset, String activePresetId) {
        List<Preset> presets = new ArrayList<>(data().presets());
        presets.add(preset);
        push(data().withPresets(activePresetId, presets));
        clearSelection();
    }

    // ── Undo / Redo ────────────────────────────────────────────────────────────

    boolean canUndo() {
        return history.canUndo();
    }

    boolean canRedo() {
        return history.canRedo();
    }

    void undo() {
        history.undo();
        afterHistoryStep();
    }

    void redo() {
        history.redo();
        afterHistoryStep();
    }

    private void afterHistoryStep() {
        endTypingRun();
        selectedIds.removeIf(id -> findButton(id) == null);
    }

    private void push(StoreData next) {
        endTypingRun();
        history.push(next);
    }

    /** Bounded Undo/Redo snapshot stack for editor state. */
    static final class History<T> {

        private final T initial;
        private final int maxDepth;
        private final Deque<T> undoStack = new ArrayDeque<>();
        private final Deque<T> redoStack = new ArrayDeque<>();
        private T current;
        private T dirtyCheckedState;
        private boolean cachedDirty;

        public History(T initial, int maxDepth) {
            this.initial = Objects.requireNonNull(initial, "initial");
            this.current = initial;
            this.dirtyCheckedState = initial;
            this.cachedDirty = false;
            this.maxDepth = Math.max(1, maxDepth);
        }

        public T current() {
            return current;
        }

        public boolean isDirty() {
            if (current == initial) {
                return false;
            }
            if (current != dirtyCheckedState) {
                dirtyCheckedState = current;
                cachedDirty = !Objects.equals(initial, current);
            }
            return cachedDirty;
        }

        public boolean canUndo() {
            return !undoStack.isEmpty();
        }

        public boolean canRedo() {
            return !redoStack.isEmpty();
        }

        public void push(T next) {
            Objects.requireNonNull(next, "next");
            if (Objects.equals(current, next)) {
                return;
            }
            undoStack.push(current);
            while (undoStack.size() > maxDepth) {
                undoStack.removeLast();
            }
            current = next;
            redoStack.clear();
        }

        /** Updates the current snapshot in place (for live drag/typing previews before commit). */
        public void replaceCurrent(T state) {
            this.current = Objects.requireNonNull(state, "state");
        }

        public T undo() {
            if (undoStack.isEmpty()) {
                return current;
            }
            redoStack.push(current);
            current = undoStack.pop();
            return current;
        }

        public T redo() {
            if (redoStack.isEmpty()) {
                return current;
            }
            undoStack.push(current);
            current = redoStack.pop();
            return current;
        }
    }
}
