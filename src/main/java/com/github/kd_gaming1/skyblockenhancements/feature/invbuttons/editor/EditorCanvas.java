package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockSlot;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ScreenGeometry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.SnapGuide;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.SnapResult;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
//? if >=26.4 {
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
//?} else {
/*import net.minecraft.client.gui.screens.inventory.InventoryScreen;
*///?}
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The part of {@link ButtonEditorScreen} that shows the buttons around a menu: its preview, the
 * {@code +} places for new buttons, and dragging.
 */
final class EditorCanvas {

    /** Space around the preview that fits one docked row of default-size buttons. */
    static final int PREVIEW_MARGIN = 24;

    static final int PREVIEW_W = 176;

    private static final Identifier INVENTORY_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final Identifier CHEST_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier RECIPE_BOOK_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/recipe_book.png");
    private static final Identifier EFFECT_SPRITE =
            Identifier.withDefaultNamespace("container/inventory/effect_background");
    private static final Identifier GRID_8 =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_editor/grid_8");
    private static final Identifier GRID_9 =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_editor/grid_9");
    private static final Identifier GRID_18 =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_editor/grid_18");
    private static final Component PLUS = Component.literal("+");
    private static final Component PREVIEW_RECIPE_BOOK = ButtonEditorScreen.text("preview.recipe_book");
    private static final Component PREVIEW_EFFECTS = ButtonEditorScreen.text("preview.effects");

    private static final int INVENTORY_H = 166;
    private static final int CHEST_H = 222;
    /** Height of the slots above the player's own in the chest texture. */
    private static final int CHEST_TOP_H = 125;

    private static final int RECIPE_BOOK_W = 147;
    /** From the Recipe Book's left side to the inventory's. */
    private static final int RECIPE_BOOK_OFFSET = 149;
    /** Vanilla covers the inventory with the Recipe Book on screens narrower than this. */
    private static final int RECIPE_BOOK_MIN_SCREEN_W = 379;

    private static final int EFFECT_H = 32;
    /** Room for one docked column of default-size buttons and the screen margin. */
    private static final int COLUMN_W =
            ButtonLayout.DEFAULT_EDGE_GAP + ButtonModel.DEFAULT_BUTTON_SIZE + ButtonLayout.SCREEN_MARGIN;
    /** The outline goes around a button, in the gap to the next one. */
    private static final int OUTLINE_W = 2;
    private static final int GRID_DOT_SPACING = 8;
    private static final int DRAG_START_THRESHOLD = 3;

    private final ButtonEditorSession session;

    private boolean chest;
    private boolean recipeBook;
    private boolean effects;
    /** A button to point out, such as the one hovered in the sidebar's list, or null. */
    private String highlightedId;
    /** Shown instead of the active preset's buttons, without reacting to the mouse, or null. */
    private List<ShortcutButton> previewOnly;
    /** Snap distance in pixels, or 0 when the grid is off. */
    private int gridStep;
    /** Whether free buttons line up with the menu and other buttons while dragging. */
    private boolean aligning;

    private int width;
    private int top;
    private int bottom;
    private int previewLeft;
    private int previewTop;
    /** Space above and below the preview that the docked rows need. */
    private int topRoom = PREVIEW_MARGIN;
    private int bottomRoom = PREVIEW_MARGIN;

    /** What {@link #resolved} and {@link #slots} were made from. */
    private List<ShortcutButton> resolvedFrom;
    private ScreenGeometry resolvedGeometry;
    private int resolvedSlotSize;
    private List<ResolvedButton> resolved = List.of();
    private UiGraphic[] resolvedIcons = new UiGraphic[0];
    private long resolvedIconsGeneration = -1L;
    /** The {@code +} places, or null until they are needed. */
    private List<DockSlot> slots;

    /** Cached hover tooltip so hovering a button does not rebuild components every frame. */
    private ShortcutButton cachedTooltipButton;
    private List<Preset> cachedTooltipPresets;
    private List<Component> cachedTooltipLines = List.of();
    @SuppressWarnings("unchecked")
    private static final List<Component>[] ADD_SLOT_TOOLTIPS = new List[DockEdge.values().length];

    // Drag state
    private String draggingButtonId;
    private double dragPressX;
    private double dragPressY;
    private int dragOriginX;
    private int dragOriginY;
    private boolean dragActive;
    /** Only buttons that were docked can dock by dragging, so free ones stay where they are put. */
    private boolean dragCanDock;
    private ScreenGeometry dragGeometry;
    private List<ShortcutButton> dragOthers;
    private List<SnapGuide> activeGuides = List.of();
    private DockTarget dockTarget;

    EditorCanvas(ButtonEditorSession session) {
        this.session = session;
    }

    // ── Preview options ────────────────────────────────────────────────────────

    boolean isChest() {
        return chest;
    }

    void setChest(boolean chest) {
        this.chest = chest;
    }

    /** The chest has no Recipe Book, and vanilla has no room for it on narrow screens. */
    boolean canShowRecipeBook() {
        return !chest && width >= RECIPE_BOOK_MIN_SCREEN_W;
    }

    boolean showsRecipeBook() {
        return recipeBook && canShowRecipeBook();
    }

    void toggleRecipeBook() {
        recipeBook = !recipeBook;
        if (recipeBook && !fitsBothPanels()) {
            effects = false;
        }
    }

    boolean canShowEffects() {
        return !chest;
    }

    boolean showsEffects() {
        return effects && canShowEffects();
    }

    void toggleEffects() {
        effects = !effects;
        if (effects && !fitsBothPanels()) {
            recipeBook = false;
        }
    }

    /** Whether the Recipe Book, the effects and a column of buttons on each side fit beside the sidebar. */
    private boolean fitsBothPanels() {
        return width >= 2 * COLUMN_W
                + InventoryButtons.RECIPE_BOOK_CLEARANCE
                + PREVIEW_W
                + InventoryButtons.EFFECTS_GAP
                + InventoryButtons.EFFECTS_COMPACT_WIDTH;
    }

    /** Whether the preset is shown there at all. At least one of the two previews always is. */
    boolean canPreview(boolean inventory) {
        Preset active = session.activePreset();
        return previewOnly != null || active.showIn().includes(inventory, null);
    }

    /** Leaves a preview the preset is not shown in. */
    void updatePreview() {
        if (!canPreview(!chest)) {
            chest = !chest;
        }
    }

    /** Changes the preview if the button is hidden in this one, so it does not vanish while editing it. */
    void switchToShow(ShortcutButton button) {
        if (button != null && !ButtonLayout.isVisibleInScope(button, geometry())) {
            chest = !chest;
        }
    }

    int gridStep() {
        return gridStep;
    }

    void setGridStep(int gridStep) {
        this.gridStep = gridStep;
    }

    boolean isAligning() {
        return aligning;
    }

    void toggleAligning() {
        aligning = !aligning;
    }

    void setHighlighted(String buttonId) {
        highlightedId = buttonId;
    }

    void setPreviewOnly(List<ShortcutButton> buttons) {
        previewOnly = buttons;
    }

    // ── Layout ─────────────────────────────────────────────────────────────────

    int previewHeight() {
        return chest ? CHEST_H : INVENTORY_H;
    }

    /**
     * Height that fits the preview and all docked rows. It stays the same during a drag, which would
     * otherwise move the preview away from under the mouse.
     */
    int neededHeight() {
        if (!isHoldingButton()) {
            topRoom = roomFor(DockEdge.TOP);
            bottomRoom = roomFor(DockEdge.BOTTOM);
        }
        return topRoom + previewHeight() + bottomRoom;
    }

    private int roomFor(DockEdge edge) {
        return Math.max(PREVIEW_MARGIN, ButtonLayout.dockDepth(buttons(), edge, geometry()));
    }

    void layout(int canvasWidth, int canvasTop, int canvasBottom) {
        width = canvasWidth;
        top = canvasTop;
        bottom = canvasBottom;
        if (recipeBook && effects && !fitsBothPanels()) {
            effects = false; // The window got smaller.
        }
        previewLeft = showsRecipeBook() ? previewLeftWithRecipeBook() : (width - PREVIEW_W) / 2;
        int centered = top + Math.max(PREVIEW_MARGIN, (bottom - top - previewHeight()) / 2);
        int highest = top + topRoom;
        int lowest = bottom - bottomRoom - previewHeight();
        previewTop = highest <= lowest ? Math.clamp(centered, highest, lowest) : centered;
    }

    /**
     * Vanilla moves the inventory right to center it together with the open Recipe Book. This has less
     * width than the real screen, so it may need to move a bit more to leave room for buttons.
     */
    private int previewLeftWithRecipeBook() {
        int centered = InventoryButtons.RECIPE_BOOK_CLEARANCE + (width - PREVIEW_W - 200) / 2;
        int min = InventoryButtons.RECIPE_BOOK_CLEARANCE + COLUMN_W;
        int max = width - PREVIEW_W - COLUMN_W
                - (showsEffects() ? InventoryButtons.EFFECTS_GAP + InventoryButtons.EFFECTS_COMPACT_WIDTH : 0);
        return min <= max ? Math.clamp(centered, min, max) : centered;
    }

    ScreenGeometry geometry() {
        return geometry(!chest);
    }

    private ScreenGeometry geometry(boolean playerInventory) {
        int effectsWidth = effectBoxWidth();
        return new ScreenGeometry(
                width,
                bottom,
                previewLeft,
                previewTop,
                PREVIEW_W,
                previewHeight(),
                showsRecipeBook() ? InventoryButtons.RECIPE_BOOK_CLEARANCE : 0,
                effectsWidth > 0 ? InventoryButtons.EFFECTS_GAP + effectsWidth : 0,
                playerInventory)
                // Buttons keep a margin to the edge of the screen, but may touch the edge of the canvas.
                .withScreenTop(top - ButtonLayout.SCREEN_MARGIN);
    }

    /** Like vanilla: full width if it fits (here with buttons beside it), else icons only, else nothing. */
    private int effectBoxWidth() {
        int available = width - (previewLeft + PREVIEW_W + InventoryButtons.EFFECTS_GAP);
        if (!showsEffects() || available < InventoryButtons.EFFECTS_COMPACT_WIDTH) {
            return 0;
        }
        return available < InventoryButtons.EFFECTS_FULL_THRESHOLD + COLUMN_W
                ? InventoryButtons.EFFECTS_COMPACT_WIDTH
                : InventoryButtons.EFFECTS_FULL_THRESHOLD;
    }

    private List<ShortcutButton> buttons() {
        return previewOnly != null ? previewOnly : session.activePreset().buttons();
    }

    private List<ResolvedButton> resolve() {
        updateLayout();
        return resolved;
    }

    /** Both lists are needed several times per frame, but only change with an edit or the preview. */
    private void updateLayout() {
        List<ShortcutButton> buttons = buttons();
        int size = session.defaultSize();
        int previewH = previewHeight();
        int recipeW = showsRecipeBook() ? InventoryButtons.RECIPE_BOOK_CLEARANCE : 0;
        int effectsBoxW = effectBoxWidth();
        int effectsColW = effectsBoxW > 0 ? InventoryButtons.EFFECTS_GAP + effectsBoxW : 0;
        boolean playerInv = !chest;
        int screenTop = top - ButtonLayout.SCREEN_MARGIN;
        ScreenGeometry g = resolvedGeometry;
        // An edit always makes a new list, so there is no need to compare every button.
        if (buttons == resolvedFrom
                && size == resolvedSlotSize
                && g != null
                && g.screenWidth() == width
                && g.screenHeight() == bottom
                && g.leftPos() == previewLeft
                && g.topPos() == previewTop
                && g.imageWidth() == PREVIEW_W
                && g.imageHeight() == previewH
                && g.recipeBookWidth() == recipeW
                && g.effectsColumnWidth() == effectsColW
                && g.tabHeight() == 0
                && g.playerInventory() == playerInv
                && g.screenTop() == screenTop
                && g.menuTitle() == null) {
            return;
        }
        ScreenGeometry geometry = new ScreenGeometry(
                width, bottom, previewLeft, previewTop, PREVIEW_W, previewH,
                recipeW, effectsColW, 0, playerInv, screenTop, null);
        resolvedFrom = buttons;
        resolvedSlotSize = size;
        resolvedGeometry = geometry;
        resolved = ButtonLayout.resolve(buttons, geometry);
        resolvedIconsGeneration = -1L;
        slots = null;
    }

    private UiGraphic[] resolvedIcons(List<ResolvedButton> list) {
        long gen = ButtonIcons.getCacheGeneration();
        if (resolvedIconsGeneration == gen && resolvedIcons.length == list.size()) {
            return resolvedIcons;
        }
        UiGraphic[] icons = new UiGraphic[list.size()];
        for (int i = 0, n = list.size(); i < n; i++) {
            icons[i] = ButtonIcons.graphic(list.get(i).button().icon());
        }
        resolvedIcons = icons;
        resolvedIconsGeneration = gen;
        return icons;
    }

    ResolvedButton buttonAt(double mouseX, double mouseY) {
        return ButtonLayout.hitTest(resolve(), mouseX, mouseY);
    }

    /** The {@code +} place under the mouse, or null. */
    DockSlot slotAt(double mouseX, double mouseY) {
        for (DockSlot slot : slots()) {
            if (slot.contains(mouseX, mouseY)) {
                return slot;
            }
        }
        return null;
    }

    /** Where a new button on {@code edge} goes, even if its {@code +} is not shown. */
    DockSlot nextSlot(DockEdge edge) {
        return ButtonLayout.nextSlot(edge, buttons(), session.defaultSize(), geometry());
    }

    private List<DockSlot> slots() {
        if (previewOnly != null) {
            return List.of();
        }
        updateLayout();
        if (slots == null) {
            slots = ButtonLayout.dockSlots(resolvedFrom, resolvedSlotSize, resolvedGeometry).stream()
                    .filter(slot -> slot.y() >= top && slot.y() + slot.size() <= bottom)
                    .toList();
        }
        return slots;
    }

    /** A free placement for a new button centered on the mouse. */
    Anchored placementAt(double mouseX, double mouseY) {
        int size = session.defaultSize();
        SnapResult snapped = snap(mouseX - size / 2.0, mouseY - size / 2.0, size, buttons());
        return ButtonLayout.toNearestAnchor(snapped.x(), snapped.y(), size, geometry());
    }

    /** Applies the grid and lining up, where they are on. */
    private SnapResult snap(double x, double y, int size, List<ShortcutButton> others) {
        ScreenGeometry geometry = geometry();
        return ButtonLayout.computeSnap(
                (int) Math.round(x),
                (int) Math.round(y),
                size,
                geometry,
                ButtonLayout.resolve(others, geometry),
                gridStep,
                aligning ? ButtonLayout.DEFAULT_SNAP_THRESHOLD : 0);
    }

    /** A free placement at the button's current position, also if this preview hides the button. */
    Anchored anchorAtCurrentPosition(ShortcutButton button) {
        for (boolean playerInventory : new boolean[] {true, false}) {
            ScreenGeometry geometry = geometry(playerInventory);
            for (ResolvedButton item : ButtonLayout.resolve(buttons(), geometry)) {
                if (item.button().id().equals(button.id())) {
                    return ButtonLayout.toNearestAnchor(item.x(), item.y(), button.size(), geometry);
                }
            }
        }
        return Anchored.DEFAULT;
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    /** {@code hoverable} is false while something else is under the mouse, such as an open menu. */
    void render(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, boolean hoverable) {
        renderGrid(graphics);
        if (chest) {
            renderChest(graphics);
        } else {
            renderInventory(graphics, mouseX, mouseY);
        }
        if (showsRecipeBook()) {
            renderRecipeBook(graphics, font);
        }
        renderEffects(graphics, font);

        List<ResolvedButton> resolved = resolve();
        // The dragged button is drawn last, so it is not hidden by the row it is moving over.
        ResolvedButton dragged = findResolvedById(resolved, draggingButtonId);
        ResolvedButton hovered = hoverable
                ? (dragged != null && dragged.contains(mouseX, mouseY)
                        ? dragged
                        : ButtonLayout.hitTest(resolved, mouseX, mouseY))
                : null;
        if (!dragActive) {
            renderSlots(graphics, font, mouseX, mouseY, hoverable && hovered == null);
        }
        renderAnchorLine(graphics, resolved);
        // The game compares each element with all earlier ones in its stratum, so start a new one.
        graphics.nextStratum();
        renderButtons(graphics, resolved, dragged, hovered);
        renderSnapGuides(graphics);
        renderDockTarget(graphics);
    }

    private static ResolvedButton findResolvedById(List<ResolvedButton> resolved, String id) {
        if (id == null) {
            return null;
        }
        for (int i = 0, n = resolved.size(); i < n; i++) {
            ResolvedButton item = resolved.get(i);
            if (item.button().id().equals(id)) {
                return item;
            }
        }
        return null;
    }

    void renderTooltip(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        if (draggingButtonId != null) {
            return;
        }
        ResolvedButton hovered = buttonAt(mouseX, mouseY);
        List<Component> lines = List.of();
        if (hovered != null) {
            ShortcutButton btn = hovered.button();
            List<Preset> presets = session.data().presets();
            if (btn != cachedTooltipButton || presets != cachedTooltipPresets) {
                cachedTooltipButton = btn;
                cachedTooltipPresets = presets;
                cachedTooltipLines = ButtonRenderer.buildTooltip(btn, session::presetDisplayName);
            }
            lines = cachedTooltipLines;
        } else {
            DockSlot slot = slotAt(mouseX, mouseY);
            if (slot != null) {
                int ord = slot.edge().ordinal();
                List<Component> tip = ADD_SLOT_TOOLTIPS[ord];
                if (tip == null) {
                    tip = List.of(ButtonInspector.enumLabel("add_slot", slot.edge()));
                    ADD_SLOT_TOOLTIPS[ord] = tip;
                }
                lines = tip;
            }
        }
        if (!lines.isEmpty()) {
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }

    private void renderGrid(GuiGraphicsExtractor graphics) {
        if (gridStep == 0) {
            return;
        }
        int color = gridStep < 4 ? 0x1EFFFFFF : 0x30FFFFFF;
        int spacing = Math.max(gridStep, GRID_DOT_SPACING);
        int offset = ButtonLayout.gridOffset(gridStep);
        int startX = (previewLeft + offset) % spacing;
        int startY = top + (previewTop + offset - top) % spacing;
        // One repeating sprite, since the game compares every element drawn with all the ones before it.
        graphics.blitSprite(
                GuiPipeline.TEXTURED, gridSprite(spacing), startX, startY, width - startX, bottom - startY, color);
    }

    /** A dot in the top left corner of a square. There is one for every spacing the grid can have. */
    private static Identifier gridSprite(int spacing) {
        return switch (spacing) {
            case 8 -> GRID_8;
            case 9 -> GRID_9;
            case 18 -> GRID_18;
            default -> Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_editor/grid_" + spacing);
        };
    }

    private void renderInventory(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        blit(graphics, INVENTORY_TEXTURE, previewLeft, previewTop, 0, 0, PREVIEW_W, INVENTORY_H);
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        // Same area and scale as vanilla's inventory.
        int left = previewLeft + 26;
        int right = previewLeft + 75;
        int boxTop = previewTop + 8;
        int boxBottom = previewTop + 78;
        //? if >=26.4 {
        EntityPortraitWidget.extractEntityInInventoryFollowsMouse(
                graphics, left, boxTop, right, boxBottom, 30.0f, 0.0625f, player);
        //?} else {
        /*InventoryScreen.extractEntityInInventoryFollowsMouse(
                graphics, left, boxTop, right, boxBottom, 30, 0.0625f, mouseX, mouseY, player);
        *///?}
    }

    private void renderChest(GuiGraphicsExtractor graphics) {
        blit(graphics, CHEST_TEXTURE, previewLeft, previewTop, 0, 0, PREVIEW_W, CHEST_TOP_H);
        blit(graphics, CHEST_TEXTURE, previewLeft, previewTop + CHEST_TOP_H, 0, 126, PREVIEW_W, 96);
    }

    private void renderRecipeBook(GuiGraphicsExtractor graphics, Font font) {
        int x = previewLeft - RECIPE_BOOK_OFFSET;
        blit(graphics, RECIPE_BOOK_TEXTURE, x, previewTop, 1, 1, RECIPE_BOOK_W, INVENTORY_H);
        UiDraw.centeredText(
                graphics,
                font,
                PREVIEW_RECIPE_BOOK,
                x,
                previewTop,
                RECIPE_BOOK_W,
                INVENTORY_H,
                UiTheme.ON_DARK.textStrong());
    }

    private void renderEffects(GuiGraphicsExtractor graphics, Font font) {
        int w = effectBoxWidth();
        if (w == 0) {
            return;
        }
        int x = previewLeft + PREVIEW_W + InventoryButtons.EFFECTS_GAP;
        for (int i = 0; i < 2; i++) {
            graphics.blitSprite(
                    GuiPipeline.TEXTURED, EFFECT_SPRITE, x, previewTop + i * (EFFECT_H + 1), w, EFFECT_H);
        }
        if (w > InventoryButtons.EFFECTS_COMPACT_WIDTH) {
            UiDraw.centeredText(
                    graphics, font, PREVIEW_EFFECTS,
                    x, previewTop, w, EFFECT_H, UiTheme.ON_DARK.textStrong());
        }
    }

    private static void blit(
            GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int u, int v, int w, int h) {
        graphics.blit(GuiPipeline.TEXTURED, texture, x, y, (float) u, (float) v, w, h, 256, 256);
    }

    private void renderSlots(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, boolean hoverable) {
        for (DockSlot slot : slots()) {
            boolean hovered = hoverable && slot.contains(mouseX, mouseY);
            int x = slot.x();
            int y = slot.y();
            int size = slot.size();
            UiTheme theme = ButtonEditorScreen.THEME;
            UiDraw.sprite(graphics, hovered ? theme.outlineHover : theme.outlineEmpty, x, y, size, size);
            UiDraw.centeredText(
                    graphics, font, PLUS, x, y, size, size,
                    hovered ? UiTheme.ON_DARK.textStrong() : UiTheme.ON_DARK.textMuted());
        }
    }

    private void renderButtons(
            GuiGraphicsExtractor graphics,
            List<ResolvedButton> resolved,
            ResolvedButton dragged,
            ResolvedButton hovered) {
        UiGraphic[] icons = resolvedIcons(resolved);
        int draggedIndex = -1;
        for (int i = 0, n = resolved.size(); i < n; i++) {
            ResolvedButton item = resolved.get(i);
            if (item == dragged) {
                draggedIndex = i;
            } else {
                renderSingleButton(graphics, item, icons[i], hovered);
            }
        }
        if (draggedIndex >= 0) {
            renderSingleButton(graphics, dragged, icons[draggedIndex], hovered);
        }
    }

    private void renderSingleButton(
            GuiGraphicsExtractor graphics, ResolvedButton item, UiGraphic icon, ResolvedButton hovered) {
        ShortcutButton button = item.button();
        boolean selected = session.isSelected(button.id());
        boolean highlighted = item == hovered || selected || button.id().equals(highlightedId);
        ButtonRenderer.drawBackground(graphics, item, highlighted);
        if (button.style() == ButtonStyle.TRANSPARENT && !highlighted) {
            UiDraw.sprite(
                    graphics,
                    ButtonEditorScreen.THEME.outlineEmpty,
                    item.x(),
                    item.y(),
                    item.width(),
                    item.height());
        }
        ButtonRenderer.drawIcon(graphics, item, icon);
        if (highlighted) {
            UiTheme theme = ButtonEditorScreen.THEME;
            UiDraw.sprite(
                    graphics,
                    selected ? theme.outlineSelected : theme.outlineHover,
                    item.x() - OUTLINE_W,
                    item.y() - OUTLINE_W,
                    item.width() + 2 * OUTLINE_W,
                    item.height() + 2 * OUTLINE_W);
        }
    }

    /** Shows which corner the selected free button follows, and its X and Y distance from there. */
    private void renderAnchorLine(GuiGraphicsExtractor graphics, List<ResolvedButton> resolved) {
        boolean startedStratum = false;
        ScreenGeometry geometry = resolvedGeometry;
        for (int i = 0, n = resolved.size(); i < n; i++) {
            ResolvedButton item = resolved.get(i);
            if (!session.isSelected(item.button().id())
                    || !(item.button().placement() instanceof Anchored placement)) {
                continue;
            }
            if (geometry == null) {
                geometry = geometry();
            }
            if (!startedStratum) {
                graphics.nextStratum();
                startedStratum = true;
            }
            int cornerX = ButtonLayout.anchorX(placement.anchor(), geometry);
            int cornerY = ButtonLayout.anchorY(placement.anchor(), geometry);
            int minX = Math.min(cornerX, item.x());
            int maxX = Math.max(cornerX, item.x());
            int minY = Math.min(cornerY, item.y());
            int maxY = Math.max(cornerY, item.y());
            int accent = UiTheme.ON_DARK.accent();
            for (int x = minX; x < maxX; x += 4) {
                graphics.fill(x, cornerY, x + 2, cornerY + 1, accent);
            }
            for (int y = minY; y < maxY; y += 4) {
                graphics.fill(item.x(), y, item.x() + 1, y + 2, accent);
            }
            graphics.fill(cornerX - 2, cornerY - 2, cornerX + 3, cornerY + 3, 0xFF000000);
            graphics.fill(cornerX - 1, cornerY - 1, cornerX + 2, cornerY + 2, accent);
        }
    }

    private void renderSnapGuides(GuiGraphicsExtractor graphics) {
        for (SnapGuide guide : activeGuides) {
            int pos = guide.position();
            if (guide.vertical()) {
                graphics.fill(pos, top, pos + 1, bottom, 0xAAF5C842);
            } else {
                graphics.fill(0, pos, width, pos + 1, 0xAAF5C842);
            }
        }
    }

    private void renderDockTarget(GuiGraphicsExtractor graphics) {
        if (dockTarget == null) {
            return;
        }
        int x = dockTarget.markerX();
        int y = dockTarget.markerY();
        int w = dockTarget.markerW();
        int h = dockTarget.markerH();
        graphics.fill(x, y, x + w, y + h, 0x66F5C842);
        graphics.outline(x, y, w, h, UiTheme.ON_DARK.accent());
    }

    // ── Dragging ───────────────────────────────────────────────────────────────

    /** Whether a button is held, even if it has not moved yet. */
    boolean isHoldingButton() {
        return draggingButtonId != null;
    }

    boolean isDragging() {
        return dragActive;
    }

    boolean canDock() {
        return dragCanDock;
    }

    boolean willDock() {
        return dockTarget != null;
    }

    void press(ResolvedButton button, MouseButtonEvent event) {
        session.beginLiveEdit();
        draggingButtonId = button.button().id();
        dragCanDock = button.button().placement() instanceof Docked;
        dragPressX = event.x();
        dragPressY = event.y();
        dragOriginX = button.x();
        dragOriginY = button.y();
        dragActive = false;
        dragGeometry = geometry();
        List<ShortcutButton> all = buttons();
        List<ShortcutButton> others = new ArrayList<>(Math.max(0, all.size() - 1));
        for (int i = 0, n = all.size(); i < n; i++) {
            ShortcutButton other = all.get(i);
            if (!other.id().equals(draggingButtonId)) {
                others.add(other);
            }
        }
        dragOthers = others;
    }

    void drag(MouseButtonEvent event) {
        if (Math.abs(event.x() - dragPressX) >= DRAG_START_THRESHOLD
                || Math.abs(event.y() - dragPressY) >= DRAG_START_THRESHOLD) {
            dragActive = true;
        }
        if (dragActive) {
            moveTo(event);
        }
    }

    void release(MouseButtonEvent event) {
        if (dragActive) {
            moveTo(event); // Alt may have changed since the mouse last moved.
        }
        finishDrag();
    }

    /** Moves the dragged button to the mouse. One that was docked can dock again unless Alt is held. */
    private void moveTo(MouseButtonEvent event) {
        ShortcutButton target = session.findButton(draggingButtonId);
        if (target == null) {
            return;
        }
        int size = target.size();
        double rawX = dragOriginX + event.x() - dragPressX;
        double rawY = dragOriginY + event.y() - dragPressY;
        ScreenGeometry geometry = dragGeometry != null ? dragGeometry : geometry();
        List<ShortcutButton> others = dragOthers;
        if (others == null) {
            others = buttons().stream()
                    .filter(button -> !button.id().equals(draggingButtonId))
                    .toList();
        }

        // Drag events keep the modifiers from when the button was pressed, so ask for the live state.
        dockTarget = !dragCanDock || Minecraft.getInstance().hasAltDown()
                ? null
                : ButtonLayout.findDockTarget(rawX + size / 2.0, rawY + size / 2.0, size, others, geometry);
        if (dockTarget != null) {
            int x = ButtonLayout.clampToScreen((int) Math.round(rawX), size, geometry.screenWidth());
            int y = ButtonLayout.clampY((int) Math.round(rawY), size, geometry);
            activeGuides = List.of();
            session.previewDrag(draggingButtonId, placementAt(target, x, y, geometry));
            return;
        }
        SnapResult snapped = snap(rawX, rawY, size, others);
        activeGuides = snapped.guides();
        session.previewDrag(draggingButtonId, placementAt(target, snapped.x(), snapped.y(), geometry));
    }

    private static Anchored placementAt(ShortcutButton button, int x, int y, ScreenGeometry geometry) {
        return button.placement() instanceof Anchored free
                ? ButtonLayout.moveTo(free, x, y, button.size(), geometry)
                : ButtonLayout.toNearestAnchor(x, y, button.size(), geometry);
    }

    /** Ends any drag in progress as one undo step. */
    void finishDrag() {
        if (dockTarget != null) {
            session.dropDocked(draggingButtonId, dockTarget);
        }
        session.commitLiveEdit();
        clearDrag();
    }

    void cancelDrag() {
        session.cancelLiveEdit();
        clearDrag();
    }

    private void clearDrag() {
        draggingButtonId = null;
        dragActive = false;
        dragGeometry = null;
        dragOthers = null;
        activeGuides = List.of();
        dockTarget = null;
    }
}
