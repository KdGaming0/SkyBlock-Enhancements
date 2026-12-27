package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconFilter;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconFilter.Section;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconSearch;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.SkyblockGroup;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.SkyblockItemCatalog;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.VanillaIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiModal;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiColorPicker;
import com.github.kd_gaming1.skyblockenhancements.ui.popup.UiPopupMenu;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiSegmentedControl;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiSegmentedControl.Segment;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

public final class IconPickerScreen extends UiScreen {

    private static final UiTheme THEME = ButtonEditorScreen.THEME;
    private static final int SLOT = IconGrid.SLOT;
    private static final int MAX_COLUMNS = 18;
    private static final int MAX_ROWS = 9;
    /** Space beside the slots for the frame and the scrollbar, and above and below them for the controls. */
    private static final int SIDE_SPACE = 2 * UiModal.PADDING + 3 + UiScrollArea.SCROLLBAR_W;
    private static final int TABS_H = UiTheme.CONTROL_H + UiTheme.GAP;
    private static final int FILTER_H = UiTheme.CONTROL_H + UiTheme.GAP;
    private static final int CONTROL_SPACE = UiModal.HEADER_H + TABS_H + FILTER_H + 20 + 26;

    private static final int HELD_W = 116;
    private static final int DYE_W = 84;
    /** Where the color picker starts for undyed leather. */
    private static final int LEATHER_COLOR = 0xA06540;
    private static final int MAX_SORT_W = 88;
    private static final Component SHOW_LABEL = text("show");
    private static final Component SORT_LABEL = text("sort");

    // Kept until the game closes.
    private static final IconFilter SKYBLOCK_FILTER = new IconFilter(false);
    private static final IconFilter VANILLA_FILTER = new IconFilter(true);

    private static final Component DYE_LABEL = text("dye");
    private static final Component[] MSG_DROP_FILES = {text("drop_files"), text("drop_files.limits")};
    private static final Component[] MSG_LOAD_FAILED = {text("load_failed"), text("load_failed.hint")};
    private static final Component[] MSG_LOADING_LIST = {text("loading_list")};
    private static final Component[] MSG_NO_MATCHES = {text("no_matches")};
    private static final Component[] MSG_NO_MATCHES_CUSTOM = {text("no_matches.custom")};
    private static final Component[] MSG_NO_MATCHES_HIDDEN = {text("no_matches"), text("no_matches.hidden")};
    private static final Component NEEDS_PACK_LINE = text("needs_pack").copy().withStyle(ChatFormatting.GRAY);

    private enum Tab {
        SKYBLOCK,
        VANILLA,
        CUSTOM
    }

    private final Screen parent;
    private final Consumer<IconSpec> onSelect;
    private final IconSpec current;

    private final SkyblockItemCatalog catalog = SkyblockItemCatalog.get();
    private final CustomIconTab customTab = new CustomIconTab(this::pickHead);
    private Tab tab;

    private VanillaIcons vanilla;
    private List<IconEntry> skyblockEntries = List.of();
    /** What the entries were made from, to notice when it changes. */
    private List<SkyblockItemCatalog.Entry> shownCatalogItems = List.of();
    private SkyblockItemCatalog.Status shownStatus;
    /** Whether the result of the refresh button is shown. */
    private boolean refreshed;
    private int matches;
    /** Unlike {@link #matches}, this counts files that cannot be used. */
    private boolean listEmpty;
    private Component info = Component.empty();
    private long iconGeneration = ButtonIcons.getCacheGeneration();

    /** The item without the changes below. Null until one is picked, if the current icon is not from a tab. */
    private IconSpec picked;
    private boolean glint;
    private Integer dyeColor;
    private String searchQuery = "";
    private UiGraphic preview;

    private UiModal modal;
    private IconGrid grid;
    private int rows;
    private UiSegmentedControl tabs;
    private UiTextField searchField;
    private UiButton refreshButton;
    private UiButton groupsButton;
    private UiButton sortButton;
    private int sortLabelX;
    private UiButton heldButton;
    private UiButton glintButton;
    private UiButton dyeButton;
    private UiButton removeDyeButton;
    private final UiPopupMenu popup = new UiPopupMenu(THEME);
    private final UiColorPicker colorPicker = new UiColorPicker(THEME, text("dye"));
    private UiButton selectButton;
    private Component refreshTip;
    private long lastRefreshCheckedAt = Long.MIN_VALUE;
    private long lastRefreshMinutes = Long.MIN_VALUE;
    private IconEntry cachedTooltipEntry;
    private long cachedTooltipGeneration = -1L;
    private List<Component> cachedTooltipLines = List.of();
    private int dyeLabelX;
    private int footerY;

    public IconPickerScreen(Screen parent, IconSpec current, Consumer<IconSpec> onSelect) {
        super(text("title"));
        this.parent = parent;
        this.onSelect = onSelect;
        this.current = current;
        switch (current) {
            case VanillaIcon icon -> pick(icon);
            case SkyblockIcon icon when !icon.skyblockId().isEmpty() -> pick(icon);
            case CustomImageIcon icon -> pick(icon);
            case SkullIcon icon -> {
                pick(icon);
                customTab.setHead(icon);
            }
            case null, default -> {}
        }
        tab = switch (picked) {
            case SkyblockIcon _ -> Tab.SKYBLOCK;
            case CustomImageIcon _, SkullIcon _ -> Tab.CUSTOM;
            case null, default -> Tab.VANILLA;
        };
        if (current instanceof VanillaIcon icon) {
            glint = icon.glint();
            dyeColor = icon.dyeColor();
        }
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        colorPicker.close();
        popup.close();
        if (vanilla == null) {
            vanilla = VanillaIcons.load(minecraft);
        }
        catalog.ensureLoaded();
        readCatalog();
        customTab.readFiles();
        int columns = Math.clamp((width - 24 - SIDE_SPACE) / SLOT, 9, MAX_COLUMNS);
        rows = Math.clamp((height - 24 - CONTROL_SPACE) / SLOT, 4, MAX_ROWS);
        modal = UiModal.centered(width, height, columns * SLOT + SIDE_SPACE, rows * SLOT + CONTROL_SPACE);
        footerY = modal.y() + modal.h() - UiModal.PADDING - UiTheme.CONTROL_H;

        addTabs();
        addSearchRow();
        addFilterRow();
        addGrid(columns);
        addFooter();
        updateTab();
        updateControls();
        setInitialFocus(searchField);
    }

    private void addTabs() {
        List<Segment> segments = Arrays.stream(Tab.values())
                .map(value -> new Segment(text("tab." + value.name().toLowerCase(Locale.ROOT))))
                .toList();
        tabs = addRenderableWidget(new UiSegmentedControl(
                THEME,
                modal.x() + UiModal.PADDING,
                modal.y() + UiModal.HEADER_H,
                modal.w() - 2 * UiModal.PADDING,
                UiTheme.CONTROL_H,
                text("tabs"),
                segments,
                tab.ordinal(),
                index -> openTab(Tab.values()[index])));
    }

    private void openTab(Tab newTab) {
        tab = newTab;
        updateTab();
        applyFilter();
        grid.scrollToSelected();
    }

    private void addSearchRow() {
        int y = modal.y() + UiModal.HEADER_H + TABS_H;
        int x = modal.x() + UiModal.PADDING;
        int searchW = searchWidth();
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

        refreshTip = null;
        refreshButton = addRenderableWidget(new UiButton(
                        THEME, Variant.NEUTRAL, x + searchW - UiTheme.CONTROL_H, y, UiTheme.CONTROL_H,
                        UiTheme.CONTROL_H, text("refresh"), this::refreshCatalog)
                .withIcon(THEME.icon("refresh")));

        ItemStack held = heldStack();
        heldButton = new UiButton(
                        THEME, Variant.NEUTRAL, x + searchW + UiTheme.GAP, y, HELD_W, UiTheme.CONTROL_H,
                        text("use_held"), this::captureHeldItem)
                .withItem(held);
        heldButton.active = !held.isEmpty();
        heldButton.setSilent(); // Plays its own sound.
        setTip(heldButton, held.isEmpty() ? "use_held_empty" : "use_held");
        addRenderableWidget(heldButton);
        addRenderableWidget(customTab.createFolderButton(x + searchW + UiTheme.GAP, y, HELD_W));
    }

    private void addFilterRow() {
        int x = modal.x() + UiModal.PADDING;
        int y = searchField.getY() + FILTER_H;
        int right = modal.x() + modal.w() - UiModal.PADDING;
        int groupsX = x + 1 + font.width(SHOW_LABEL) + 5;
        int sortLabelW = font.width(SORT_LABEL) + 5;
        int room = right - groupsX - 8 - sortLabelW;
        int sortW = Math.min(MAX_SORT_W, room * 2 / 5);
        groupsButton = addRenderableWidget(new UiButton(
                        THEME, Variant.NEUTRAL, groupsX, y, room - sortW, UiTheme.CONTROL_H, Component.empty(),
                        this::openGroups)
                .asDropdown());
        setTip(groupsButton, "groups");
        sortButton = addRenderableWidget(new UiButton(
                        THEME, Variant.NEUTRAL, right - sortW, y, sortW, UiTheme.CONTROL_H, Component.empty(),
                        this::openSorting)
                .asDropdown());
        setTip(sortButton, "sort");
        sortLabelX = right - sortW - sortLabelW;
    }

    /** Null on the Custom tab, which has no groups. */
    private IconFilter filter() {
        return switch (tab) {
            case SKYBLOCK -> SKYBLOCK_FILTER;
            case VANILLA -> VANILLA_FILTER;
            case CUSTOM -> null;
        };
    }

    private List<IconEntry.Group> groups() {
        return tab == Tab.SKYBLOCK ? SkyblockGroup.headings() : vanilla.groups();
    }

    private void openGroups() {
        popup.openChecklist(font, groupsButton, this::groupItems, width, height);
    }

    private List<UiPopupMenu.Item> groupItems() {
        IconFilter filter = filter();
        List<IconEntry.Group> groups = groups();
        List<UiPopupMenu.Item> items = new ArrayList<>();
        items.add(UiPopupMenu.Item.option(text("groups.all"), filter.showsAll(), () -> {
            filter.showAll();
            onFilterChanged();
        }));
        for (IconEntry.Group group : groups) {
            UiPopupMenu.Item item = UiPopupMenu.Item.check(group.name(), filter.isChosen(group), () -> {
                filter.toggle(group, groups);
                onFilterChanged();
            });
            items.add(items.size() == 1 ? item.withDivider() : item);
        }
        return items;
    }

    private void openSorting() {
        IconFilter filter = filter();
        popup.open(
                font,
                sortButton,
                List.of(sortItem(filter, tab == Tab.VANILLA), sortItem(filter, tab != Tab.VANILLA)),
                width,
                height);
    }

    private UiPopupMenu.Item sortItem(IconFilter filter, boolean byRank) {
        return UiPopupMenu.Item.option(sortName(byRank), filter.isByRank() == byRank, () -> {
            filter.setByRank(byRank);
            onFilterChanged();
        });
    }

    private Component sortName(boolean byRank) {
        return text(!byRank ? "sort.name" : tab == Tab.SKYBLOCK ? "sort.rarity" : "sort.game");
    }

    private void onFilterChanged() {
        updateFilterRow();
        applyFilter();
        grid.setScrollAmount(0);
    }

    private void updateFilterRow() {
        IconFilter filter = filter();
        groupsButton.setShown(filter != null);
        sortButton.setShown(filter != null);
        if (filter == null) {
            return;
        }
        List<IconEntry.Group> chosen = filter.chosen(groups());
        groupsButton.setMessage(
                chosen.isEmpty()
                        ? text("groups.all")
                        : chosen.size() == 1 ? chosen.getFirst().name() : text("groups.some", chosen.size()));
        sortButton.setMessage(sortName(filter.isByRank()));
    }

    /** Without the refresh button, which is on top of the right end of this space. */
    private int searchWidth() {
        return modal.w() - 2 * UiModal.PADDING - HELD_W - UiTheme.GAP;
    }

    /** Shows the controls that belong to the open tab. */
    private void updateTab() {
        boolean canDownload = tab == Tab.SKYBLOCK;
        boolean custom = tab == Tab.CUSTOM;
        if (!custom && getFocused() == customTab.headField()) {
            setFocused(searchField);
        }
        refreshButton.setShown(canDownload);
        searchField.setWidth(searchWidth() - (canDownload ? UiTheme.CONTROL_H + UiTheme.GAP : 0));
        searchField.setPlaceholder(text(custom ? "search_custom" : "search"));
        heldButton.setShown(!custom);
        glintButton.setShown(!custom);
        dyeButton.setShown(!custom);
        removeDyeButton.setShown(!custom);
        customTab.setShown(custom);
        grid.setPlace(gridY(), rows);
        updateFilterRow();
        updateRefreshButton();
    }

    /** The Custom tab has a field for a head below the slots, instead of the row for groups above them. */
    private int gridY() {
        int y = modal.y() + UiModal.HEADER_H + TABS_H + 20;
        return tab == Tab.CUSTOM ? y : y + FILTER_H;
    }

    private void updateRefreshButton() {
        refreshButton.active = catalog.canRefresh();
        long checkedAt = catalog.checkedAt();
        long minutes = checkedAt > 0 ? Math.max(0L, (System.currentTimeMillis() - checkedAt) / 60_000L) : -1L;
        if (checkedAt == lastRefreshCheckedAt && minutes == lastRefreshMinutes && refreshTip != null) {
            return;
        }
        lastRefreshCheckedAt = checkedAt;
        lastRefreshMinutes = minutes;
        Component when = checkedAt > 0
                ? text("checked", timeAgoMinutes(minutes))
                : text("never_checked");
        Component tip = text("tip.refresh").copy().append("\n").append(when.copy().withStyle(ChatFormatting.GRAY));
        if (!tip.equals(refreshTip)) {
            refreshTip = tip;
            refreshButton.setTooltip(Tooltip.create(tip));
        }
    }

    private static Component timeAgoMinutes(long minutes) {
        if (minutes == 0) {
            return text("ago.now");
        }
        if (minutes < 60) {
            return timeAgo("minute", minutes);
        }
        long hours = minutes / 60;
        return hours < 24 ? timeAgo("hour", hours) : timeAgo("day", hours / 24);
    }

    private static Component timeAgo(String unit, long count) {
        return text("ago." + unit + (count == 1 ? "" : "s"), count);
    }

    private void addGrid(int columns) {
        double scroll = grid != null ? grid.scrollAmount() : -1;
        grid = addRenderableWidget(new IconGrid(
                modal.x() + UiModal.PADDING,
                gridY(),
                columns,
                rows,
                text("title")));
        grid.setSelected(selectedId());
        applyFilter();
        if (scroll >= 0) {
            grid.setScrollAmount(scroll);
        } else {
            grid.scrollToSelected();
        }
    }

    private void addFooter() {
        int y = footerY;
        addRenderableWidget(customTab.createHeadField(
                font,
                modal.x() + UiModal.PADDING,
                y - UiTheme.CONTROL_H - UiTheme.GAP,
                modal.w() - 2 * UiModal.PADDING));
        int x = modal.x() + UiModal.PADDING + SLOT + 4;

        glintButton = addRenderableWidget(new UiButton(
                THEME, Variant.NEUTRAL, x, y, 36, UiTheme.CONTROL_H, text("glint"), () -> {
                    glint = !glint;
                    updateControls();
                }));
        setTip(glintButton, "glint");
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
        boolean isItem = picked instanceof VanillaIcon || picked instanceof SkyblockIcon;
        glintButton.active = isItem;
        glintButton.setSelected(isItem && glint);
        boolean dyeable = isDyeable();
        dyeButton.active = dyeable;
        if (dyeable && dyeColor != null) {
            dyeButton.withColor(dyeColor);
        } else {
            dyeButton.withoutColor(text("no_dye"));
        }
        setTip(dyeButton, dyeable ? "dye" : "dye_unavailable");
        removeDyeButton.active = dyeable && dyeColor != null;
        selectButton.active = picked != null;
        refreshPreview();
    }

    private void refreshPreview() {
        preview = ButtonIcons.createGraphic(chosenIcon());
    }

    private boolean isDyeable() {
        return switch (picked) {
            case VanillaIcon icon -> ButtonIcons.isDyeable(icon.itemId());
            // Models of their own have their own colors.
            case SkyblockIcon icon -> icon.itemModel() == null && ButtonIcons.isDyeable(icon.itemId());
            case null, default -> false;
        };
    }

    // ── Choosing ───────────────────────────────────────────────────────────────

    private void pick(IconSpec icon) {
        if (icon instanceof SkyblockIcon item) {
            // Clicking the same item again keeps the changes made to it.
            if (!(picked instanceof SkyblockIcon old) || !old.skyblockId().equals(item.skyblockId())) {
                glint = item.glint();
                dyeColor = item.dyeColor();
            }
        } else if (picked instanceof SkyblockIcon) {
            glint = false; // Those were the other item's own.
            dyeColor = null;
        }
        picked = icon;
    }

    /** {@code head} is null while the text is not one. */
    private void pickHead(SkullIcon head) {
        if (head != null) {
            pick(head);
        } else if (picked instanceof SkullIcon) {
            picked = null;
        }
        grid.setSelected(selectedId());
        updateControls();
    }

    private String selectedId() {
        return switch (picked) {
            case VanillaIcon icon -> icon.itemId();
            case SkyblockIcon icon -> icon.skyblockId();
            case CustomImageIcon icon -> icon.fileName();
            case null, default -> null;
        };
    }

    private IconSpec chosenIcon() {
        return switch (picked) {
            case VanillaIcon(var itemId, _, _) -> new VanillaIcon(itemId, glint, isDyeable() ? dyeColor : null);
            case SkyblockIcon(var id, var itemId, var model, var modelData, var texture, _, _) ->
                new SkyblockIcon(id, itemId, model, modelData, texture, dyeColor, glint);
            case CustomImageIcon icon -> icon;
            case SkullIcon icon -> icon;
            case null, default -> current;
        };
    }

    // ── Rendering ──────────────────────────────────────────────────────────────

    @Override
    protected boolean isPopupOpen() {
        return colorPicker.isOpen() || popup.isOpen();
    }

    @Override
    protected void renderInFront(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (tab == Tab.CUSTOM && (customTab.entries().isEmpty() || listEmpty)) {
            renderMessage(graphics, customTab.entries().isEmpty() ? MSG_DROP_FILES : MSG_NO_MATCHES_CUSTOM);
        }
        if (tab == Tab.SKYBLOCK && catalog.items().isEmpty()) {
            if (catalog.status() == SkyblockItemCatalog.Status.FAILED) {
                renderMessage(graphics, MSG_LOAD_FAILED);
            } else {
                renderMessage(graphics, MSG_LOADING_LIST);
            }
        } else if (tab != Tab.CUSTOM && matches == 0) {
            renderMessage(graphics, filter().showsAll() ? MSG_NO_MATCHES : MSG_NO_MATCHES_HIDDEN);
        }
        if (colorPicker.isOpen()) {
            colorPicker.render(graphics, mouseX, mouseY);
        } else if (popup.isOpen()) {
            popup.render(graphics, font, mouseX, mouseY);
        } else {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        modal.render(graphics, THEME, font, title, info, width, height);

        int previewX = modal.x() + UiModal.PADDING;
        int previewY = footerY - 1;
        UiDraw.sprite(graphics, THEME.slot(), previewX, previewY, SLOT, SLOT);
        preview.draw(graphics, previewX + 1, previewY + 1);
        if (tab == Tab.CUSTOM) {
            int noticeX = previewX + SLOT + 6;
            customTab.render(graphics, font, noticeX, footerY, selectButton.getX() - 50 - noticeX);
            return;
        }
        int filterTextY = UiDraw.textY(groupsButton.getY(), UiTheme.CONTROL_H);
        THEME.drawText(
                graphics, font, SHOW_LABEL, modal.x() + UiModal.PADDING + 1, filterTextY, THEME.colors().text());
        THEME.drawText(graphics, font, SORT_LABEL, sortLabelX, filterTextY, THEME.colors().text());
        THEME.drawText(
                graphics,
                font,
                DYE_LABEL,
                dyeLabelX,
                UiDraw.textY(footerY, UiTheme.CONTROL_H),
                isDyeable() ? THEME.colors().text() : THEME.colors().textFaint());
    }

    /** A card in the middle of the empty slots. */
    private void renderMessage(GuiGraphicsExtractor graphics, Component... lines) {
        int maxW = grid.getWidth() - 4;
        int textW = 0;
        for (Component line : lines) {
            textW = Math.max(textW, font.width(line));
        }
        int w = Math.min(maxW, textW + 20);
        int h = lines.length * 12 + 12;
        int x = grid.getX() + (grid.getWidth() - w) / 2;
        int y = grid.getY() + (grid.getHeight() - h) / 2;
        graphics.nextStratum();
        UiDraw.sprite(graphics, THEME.popupCard(), x, y, w, h);
        for (int i = 0; i < lines.length; i++) {
            int color = i == 0 ? THEME.colors().text() : THEME.colors().textMuted();
            THEME.drawCenteredText(graphics, font, lines[i], x + 4, y + 6 + i * 12, w - 8, 12, color);
        }
    }

    private void renderTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        IconEntry hovered = grid.entryAt(mouseX, mouseY);
        if (hovered == null) {
            return;
        }
        long gen = ButtonIcons.getCacheGeneration();
        if (hovered != cachedTooltipEntry || gen != cachedTooltipGeneration) {
            List<Component> lines = new ArrayList<>(3);
            lines.add(hovered.displayName().copy().withStyle(ChatFormatting.WHITE));
            Component problem = hovered.problem();
            if (problem != null) {
                lines.add(problem.copy().withStyle(ChatFormatting.RED));
            } else if (!hovered.id.equals(hovered.name)) {
                lines.add(Component.literal(hovered.id).withStyle(ChatFormatting.DARK_GRAY));
            }
            if (hovered.icon instanceof SkyblockIcon icon && ButtonIcons.isModelMissing(icon)) {
                lines.add(NEEDS_PACK_LINE);
            }
            cachedTooltipEntry = hovered;
            cachedTooltipGeneration = gen;
            cachedTooltipLines = lines;
        }
        graphics.setTooltipForNextFrame(font, cachedTooltipLines, Optional.empty(), mouseX, mouseY);
    }

    // ── Input ──────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (navigate(event)) {
            return true;
        }
        if (colorPicker.isOpen()) {
            colorPicker.mouseClicked(event, doubleClick);
            return true;
        }
        if (popup.isOpen()) {
            popup.mouseClicked(event);
            return true;
        }
        // Handled here rather than in the grid, so the search field keeps its focus.
        IconEntry clicked =
                event.button() == InputConstants.MOUSE_BUTTON_LEFT ? grid.entryAt(event.x(), event.y()) : null;
        if (clicked == null) {
            return super.mouseClicked(event, doubleClick);
        }
        if (clicked.problem() != null) {
            return true; // Its tooltip says why.
        }
        boolean confirms = doubleClick && clicked.id.equals(selectedId());
        if (!confirms) {
            customTab.clearHead();
            pick(clicked.icon);
        }
        grid.setSelected(clicked.id);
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
        if (popup.isOpen()) {
            popup.mouseScrolled(scrollY);
            return true;
        }
        return colorPicker.isOpen() || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (colorPicker.isOpen()) {
            colorPicker.charTyped(event);
            return true;
        }
        return popup.isOpen() || super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (colorPicker.isOpen()) {
            colorPicker.keyPressed(event);
            return true;
        }
        if (popup.isOpen()) {
            popup.keyPressed(event);
            return true;
        }
        boolean typing = getFocused() == searchField || getFocused() == customTab.headField();
        if (event.isConfirmation() && typing && picked != null) {
            // On 26.4 a field reached with the arrow keys needs Enter to start typing.
            if (!super.keyPressed(event)) {
                confirm();
            }
            return true;
        }
        return super.keyPressed(event);
    }

    /** Files dropped on the window, on any tab. */
    @Override
    public void onFilesDrop(List<Path> paths) {
        if (colorPicker.isOpen()) {
            return;
        }
        popup.close();
        CustomImageIcon imported = customTab.importFiles(paths);
        if (imported != null) {
            customTab.clearHead();
            pick(imported);
            grid.setSelected(imported.fileName());
            searchField.setValue(""); // Or the new icon may not be in the list.
        }
        tabs.setSelected(Tab.CUSTOM.ordinal());
        openTab(Tab.CUSTOM);
        if (customTab.hasRefusedDrops()) {
            grid.setScrollAmount(0); // They are at the top.
        }
        updateControls();
    }

    /** Only the icons still in use load again; heavy picker lists are released from RAM. */
    @Override
    public void removed() {
        super.removed();
        CustomIcons.release();
        SKYBLOCK_FILTER.clearIcons();
        VANILLA_FILTER.clearIcons();
        vanilla = null;
        skyblockEntries = List.of();
        shownCatalogItems = List.of();
        shownStatus = null;
        preview = null;
        cachedTooltipEntry = null;
        cachedTooltipLines = List.of();
        catalog.releaseMemory();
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

    // ── Items ──────────────────────────────────────────────────────────────────

    @Override
    public void tick() {
        super.tick();
        if (readCatalog() | (tab == Tab.CUSTOM && customTab.tick())) {
            applyFilter();
        }
        updateRefreshButton();
        if (iconGeneration != ButtonIcons.getCacheGeneration()) {
            iconGeneration = ButtonIcons.getCacheGeneration();
            refreshPreview();
        }
    }

    private void refreshCatalog() {
        refreshed = true;
        catalog.refresh();
        updateRefreshButton();
    }

    /** Returns whether anything changed since the last time. */
    private boolean readCatalog() {
        List<SkyblockItemCatalog.Entry> items = catalog.items();
        if (items == shownCatalogItems && catalog.status() == shownStatus) {
            return false;
        }
        shownStatus = catalog.status();
        if (items != shownCatalogItems) {
            shownCatalogItems = items;
            skyblockEntries = items.stream()
                    .map(item -> new IconEntry(
                            item.icon().skyblockId(),
                            item.name(),
                            item.name().toLowerCase(Locale.ROOT),
                            item.icon(),
                            item.group().heading(),
                            item.rarityRank()))
                    .toList();
        }
        return true;
    }

    private void applyFilter() {
        List<Section> sections = switch (tab) {
            case SKYBLOCK -> SKYBLOCK_FILTER.apply(skyblockEntries, groups(), searchQuery);
            case VANILLA -> VANILLA_FILTER.apply(vanilla.entries(), groups(), searchQuery);
            case CUSTOM -> IconSearch.find(List.of(new Section(null, customTab.entries())), searchQuery);
        };
        listEmpty = sections.stream().allMatch(section -> section.entries().isEmpty());
        matches = 0;
        for (Section section : sections) {
            for (IconEntry entry : section.entries()) {
                matches += entry.isListedAsUnusable() ? 0 : 1;
            }
        }
        info = describeList();
        grid.setSections(sections);
    }

    private Component describeList() {
        String countKey = tab != Tab.CUSTOM ? "count" : matches == 1 ? "count_icon" : "count_icons";
        Component count = text(countKey, String.format(Locale.ROOT, "%,d", matches));
        if (tab != Tab.SKYBLOCK) {
            return count;
        }
        boolean empty = skyblockEntries.isEmpty();
        if (!refreshed && !empty) {
            return count;
        }
        return switch (catalog.status()) {
            case LOADING -> text("loading");
            case FAILED -> empty ? text("failed") : text("failed_count", count);
            case UPDATED -> text("updated_count", count);
            case UP_TO_DATE -> text("up_to_date_count", count);
            case READY -> count;
        };
    }

    @Override
    protected void goBack() {
        if (colorPicker.isOpen()) {
            colorPicker.close();
        } else if (popup.isOpen()) {
            popup.close();
        } else {
            onClose();
            ButtonEditorScreen.canGoForwardTo(this, parent);
        }
    }

    private ItemStack heldStack() {
        return minecraft.player != null ? minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    private static void setTip(AbstractWidget widget, String key) {
        widget.setTooltip(Tooltip.create(text("tip." + key)));
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.icon_picker." + key, args);
    }
}
