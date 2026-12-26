package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.UiColorPicker;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiModal;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class IconPickerScreen extends UiScreen {

    private static final UiTheme THEME = ButtonEditorScreen.THEME;
    private static final int SLOT = UiTheme.SLOT_SIZE;
    private static final int MAX_COLUMNS = 18;
    private static final int MAX_ROWS = 9;
    /** Space beside the slots for the frame and the scrollbar, and above and below them for the controls. */
    private static final int SIDE_SPACE = 2 * UiModal.PADDING + 3 + UiScrollArea.SCROLLBAR_W;
    private static final int CONTROL_SPACE = UiModal.HEADER_H + 20 + 26;

    private static final int HELD_W = 116;
    private static final int DYE_W = 84;
    /** Where the color picker starts for undyed leather. */
    private static final int LEATHER_COLOR = 0xA06540;
    private static final Component DYE_LABEL = text("dye");

    /** Lazily bakes {@link ItemStack}s only for items actually scrolled into view. */
    private static final class ItemEntry {
        final Item item;
        final String id;
        final String searchText;
        private ItemStack preview;

        ItemEntry(Item item, String id, String searchText) {
            this.item = item;
            this.id = id;
            this.searchText = searchText;
        }

        ItemStack preview() {
            if (preview == null) {
                preview = new ItemStack(item);
            }
            return preview;
        }
    }

    private final Screen parent;
    private final Consumer<IconSpec> onSelect;
    private final IconSpec current;

    private List<ItemEntry> allItems = List.of();
    private List<ItemEntry> filtered = List.of();
    private Component countText = Component.empty();

    /** Null until an item is picked, if the current icon is not a plain vanilla item. */
    private String selectedItemId;
    private boolean glint;
    private Integer dyeColor;
    private String searchQuery = "";
    private ItemStack previewStack = ItemStack.EMPTY;

    private UiModal modal;
    private ItemGrid grid;
    private UiTextField searchField;
    private UiButton dyeButton;
    private UiButton removeDyeButton;
    private final UiColorPicker colorPicker = new UiColorPicker(THEME, text("dye"));
    private UiButton selectButton;
    private int dyeLabelX;
    private int footerY;

    public IconPickerScreen(Screen parent, IconSpec current, Consumer<IconSpec> onSelect) {
        super(text("title"));
        this.parent = parent;
        this.onSelect = onSelect;
        this.current = current;
        if (current instanceof VanillaIcon(var itemId, boolean currentGlint, var currentDye)) {
            selectedItemId = itemId;
            glint = currentGlint;
            dyeColor = currentDye;
        }
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        colorPicker.close();
        if (allItems.isEmpty()) {
            allItems = loadVanillaItems();
        }
        int columns = Math.clamp((width - 24 - SIDE_SPACE) / SLOT, 9, MAX_COLUMNS);
        int rows = Math.clamp((height - 24 - CONTROL_SPACE) / SLOT, 4, MAX_ROWS);
        modal = UiModal.centered(width, height, columns * SLOT + SIDE_SPACE, rows * SLOT + CONTROL_SPACE);
        footerY = modal.y() + modal.h() - UiModal.PADDING - UiTheme.CONTROL_H;

        addSearchRow();
        addGrid(columns, rows);
        addFooter();
        updateControls();
        setInitialFocus(searchField);
    }

    private void addSearchRow() {
        int y = modal.y() + UiModal.HEADER_H;
        int x = modal.x() + UiModal.PADDING;
        int searchW = modal.w() - 2 * UiModal.PADDING - HELD_W - UiTheme.GAP;
        searchField = new UiTextField(
                x, y, searchW, UiTheme.CONTROL_H, text("search"), text("search"), true);
        searchField.setMaxLength(64);
        searchField.setValue(searchQuery);
        searchField.setResponder(query -> {
            searchQuery = query;
            applyFilter();
            grid.setScrollAmount(0);
        });
        addRenderableWidget(searchField);

        ItemStack held = heldStack();
        UiButton heldButton = new UiButton(
                        THEME, Variant.NEUTRAL, x + searchW + UiTheme.GAP, y, HELD_W, UiTheme.CONTROL_H,
                        text("use_held"), this::captureHeldItem)
                .withItem(held);
        heldButton.active = !held.isEmpty();
        heldButton.setSilent(); // Plays its own sound.
        setTip(heldButton, held.isEmpty() ? "use_held_empty" : "use_held");
        addRenderableWidget(heldButton);
    }

    private void addGrid(int columns, int rows) {
        double scroll = grid != null ? grid.scrollAmount() : -1;
        // One pixel larger than the slots on each side, for the outline of the selected one.
        grid = addRenderableWidget(new ItemGrid(
                modal.x() + UiModal.PADDING - 1,
                modal.y() + UiModal.HEADER_H + 19,
                columns * SLOT + 1 + 3 + UiScrollArea.SCROLLBAR_W,
                rows * SLOT + 2,
                columns));
        applyFilter();
        if (scroll >= 0) {
            grid.setScrollAmount(scroll);
        } else {
            grid.scrollToSelected();
        }
    }

    private void addFooter() {
        int y = footerY;
        int x = modal.x() + UiModal.PADDING + SLOT + 4;

        UiButton[] glintButton = new UiButton[1];
        glintButton[0] = addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, x, y, 36, UiTheme.CONTROL_H, text("glint"), () -> {
                    glint = !glint;
                    glintButton[0].setSelected(glint);
                    refreshPreviewStack();
                }));
        glintButton[0].setSelected(glint);
        setTip(glintButton[0], "glint");
        x += 36 + 6;

        dyeLabelX = x;
        x += font.width(text("dye")) + 4;
        dyeButton = addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, x, y, DYE_W, UiTheme.CONTROL_H, text("no_dye"), this::openDyePicker));
        removeDyeButton = addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, x + DYE_W + 1, y, UiTheme.CONTROL_H, UiTheme.CONTROL_H,
                Component.literal("×"), () -> setDye(null)));
        setTip(removeDyeButton, "remove_dye");

        int buttonW = 43;
        int selectX = modal.x() + modal.w() - UiModal.PADDING - buttonW;
        selectButton = addRenderableWidget(new UiButton(
                THEME, Variant.PRIMARY, selectX, y, buttonW, UiTheme.CONTROL_H, text("select"), this::confirm));
        addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, selectX - buttonW - 1, y, buttonW, UiTheme.CONTROL_H,
                CommonComponents.GUI_CANCEL, this::onClose));
    }

    private void openDyePicker() {
        Integer before = dyeColor;
        colorPicker.open(dyeButton, before != null ? before : LEATHER_COLOR, false, new UiColorPicker.Listener() {
            @Override
            public void onChange(int color) {
                setDye(color & 0xFFFFFF);
            }

            @Override
            public void onClose(boolean keep) {
                if (!keep) {
                    setDye(before);
                }
                if (getFocused() == searchField) {
                    searchField.setFocused(true); // The picker's own text field may have ended typing.
                }
            }
        }, width, height);
    }

    private void setDye(Integer color) {
        dyeColor = color;
        updateControls();
    }

    /** Enables what applies to the selected item. */
    private void updateControls() {
        boolean dyeable = isDyeable();
        dyeButton.active = dyeable;
        if (dyeColor != null) {
            dyeButton.withColor(dyeColor);
        } else {
            dyeButton.withoutColor(text("no_dye"));
        }
        setTip(dyeButton, dyeable ? "dye" : "dye_unavailable");
        removeDyeButton.active = dyeable && dyeColor != null;
        selectButton.active = selectedItemId != null;
        refreshPreviewStack();
    }

    private void refreshPreviewStack() {
        previewStack = ButtonIcons.bakeStack(chosenIcon());
    }

    private boolean isDyeable() {
        return selectedItemId != null && ButtonIcons.isDyeable(selectedItemId);
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected boolean isPopupOpen() {
        return colorPicker.isOpen();
    }

    @Override
    protected void renderInFront(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (colorPicker.isOpen()) {
            colorPicker.render(graphics, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        modal.render(graphics, THEME, font, title, countText, width, height);

        int previewX = modal.x() + UiModal.PADDING;
        int previewY = footerY - 1;
        UiDraw.sprite(graphics, THEME.slot(), previewX, previewY, SLOT, SLOT);
        graphics.item(previewStack, previewX + 1, previewY + 1);
        THEME.drawText(
                graphics,
                font,
                DYE_LABEL,
                dyeLabelX,
                UiDraw.textY(footerY, UiTheme.CONTROL_H),
                isDyeable() ? THEME.colors().text() : THEME.colors().textFaint());
    }

    private void renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        ItemEntry hovered = grid.itemAt(mouseX, mouseY);
        if (hovered != null) {
            List<Component> lines = List.of(
                    hovered.preview().getHoverName().copy().withStyle(ChatFormatting.WHITE),
                    Component.literal(hovered.id).withStyle(ChatFormatting.DARK_GRAY));
            graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
        }
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (colorPicker.isOpen()) {
            colorPicker.mouseClicked(event, doubleClick);
            return true;
        }
        // Handled here rather than in the grid, so the search field keeps its focus.
        ItemEntry clicked =
                event.button() == InputConstants.MOUSE_BUTTON_LEFT ? grid.itemAt(event.x(), event.y()) : null;
        if (clicked == null) {
            return super.mouseClicked(event, doubleClick);
        }
        boolean confirms = doubleClick && clicked.id.equals(selectedItemId);
        selectedItemId = clicked.id;
        updateControls();
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.1f);
        if (confirms) {
            confirm();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (colorPicker.isOpen()) {
            colorPicker.mouseDragged(event, dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        colorPicker.mouseReleased();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return colorPicker.isOpen() || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (colorPicker.isOpen()) {
            colorPicker.charTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (colorPicker.isOpen()) {
            colorPicker.keyPressed(event);
            return true;
        }
        if (event.isConfirmation() && getFocused() == searchField && selectedItemId != null) {
            // On 26.4 a field reached with the arrow keys needs Enter to start typing.
            if (!super.keyPressed(event)) {
                confirm();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private void captureHeldItem() {
        IconSpec captured = ButtonIcons.captureFromItemStack(heldStack());
        if (captured != null) {
            HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.25f);
            onSelect.accept(captured);
            onClose();
        }
    }

    private void confirm() {
        onSelect.accept(chosenIcon());
        onClose();
    }

    private IconSpec chosenIcon() {
        return selectedItemId != null
                ? new VanillaIcon(selectedItemId, glint, isDyeable() ? dyeColor : null)
                : current;
    }

    // ── Items ──────────────────────────────────────────────────────────────────

    private void applyFilter() {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            filtered = allItems;
        } else {
            List<ItemEntry> matches = new ArrayList<>();
            for (int i = 0, n = allItems.size(); i < n; i++) {
                ItemEntry entry = allItems.get(i);
                if (entry.searchText.contains(query)) {
                    matches.add(entry);
                }
            }
            filtered = matches;
        }
        countText = Component.translatable(
                "skyblock_enhancements.invbuttons.icon_picker.count",
                String.format(Locale.ROOT, "%,d", filtered.size()));
        grid.updateContentHeight();
    }

    private ItemStack heldStack() {
        return minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    private static List<ItemEntry> loadVanillaItems() {
        List<ItemEntry> list = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            String name = item.components()
                    .getOrDefault(DataComponents.ITEM_NAME, CommonComponents.EMPTY)
                    .getString()
                    .toLowerCase(Locale.ROOT);
            list.add(new ItemEntry(item, id, name + " " + id));
        }
        return list;
    }

    private static void setTip(AbstractWidget widget, String key) {
        widget.setTooltip(Tooltip.create(text("tip." + key)));
    }

    private static Component text(String key) {
        return Component.translatable("skyblock_enhancements.invbuttons.icon_picker." + key);
    }

    /** Scrollable slots with the items that match the search, like a chest. */
    private final class ItemGrid extends UiScrollArea {

        private final int columns;

        ItemGrid(int x, int y, int w, int h, int columns) {
            super(THEME, x, y, w, h, text("title"));
            this.columns = columns;
        }

        void updateContentHeight() {
            setContentHeight(Math.ceilDiv(filtered.size(), columns) * SLOT + 2);
        }

        void scrollToSelected() {
            for (int i = 0; i < filtered.size(); i++) {
                if (filtered.get(i).id.equals(selectedItemId)) {
                    int rowsAbove = (getHeight() / SLOT - 1) / 2;
                    setScrollAmount((i / columns - rowsAbove) * SLOT);
                    return;
                }
            }
        }

        /** Two whole rows. */
        @Override
        protected double scrollRate() {
            return 2 * SLOT;
        }

        @Override
        protected void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int scroll) {
            int left = getX() + 1;
            int top = getY() + 1;
            // Also draws slots without an item, so a short list still looks like a chest.
            int slotsTop = top - scroll % SLOT;
            int slotsH = Math.ceilDiv(getY() + getHeight() - slotsTop, SLOT) * SLOT;
            UiDraw.sprite(graphics, THEME.slot(), left, slotsTop, columns * SLOT, slotsH);

            ItemEntry hovered = itemAt(mouseX, mouseY);
            int first = scroll / SLOT * columns;
            int last = Math.min(filtered.size(), first + (slotsH / SLOT + 1) * columns);
            int selected = -1;
            for (int i = first; i < last; i++) {
                ItemEntry entry = filtered.get(i);
                int x = left + i % columns * SLOT;
                int y = top + i / columns * SLOT - scroll;
                if (entry == hovered) {
                    graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, UiTheme.SLOT_HOVER_FILL);
                }
                graphics.item(entry.preview(), x + 1, y + 1);
                if (entry.id.equals(selectedItemId)) {
                    selected = i;
                }
            }
            if (selected >= 0) {
                int x = left + selected % columns * SLOT;
                int y = top + selected / columns * SLOT - scroll;
                UiDraw.sprite(graphics, THEME.selection, x - 1, y - 1, SLOT + 2, SLOT + 2);
            }
        }

        /** The item at this position, or null outside the slots. */
        ItemEntry itemAt(double mouseX, double mouseY) {
            int dx = (int) mouseX - getX() - 1;
            int dy = (int) mouseY - getY() - 1 + (int) scrollAmount();
            if (!isMouseOver(mouseX, mouseY) || dx < 0 || dy < 0 || dx >= columns * SLOT) {
                return null;
            }
            int index = dy / SLOT * columns + dx / SLOT;
            return index < filtered.size() ? filtered.get(index) : null;
        }
    }
}
