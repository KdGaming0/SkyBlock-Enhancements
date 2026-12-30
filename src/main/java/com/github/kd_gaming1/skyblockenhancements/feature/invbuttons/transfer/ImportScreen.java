package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.NeuItemIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.SkyblockItemCatalog;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.SkyblockItemCatalog.Status;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.ImportException;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Problem;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Result;
import com.github.kdgaming0.enhancedui.UiGraphic;
import com.github.kdgaming0.enhancedui.UiTheme;
import com.github.kdgaming0.enhancedui.dialog.UiSearchDialog;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import com.github.kdgaming0.enhancedui.widget.UiButton.Variant;
import com.github.kdgaming0.enhancedui.widget.UiRow;
import com.github.kdgaming0.enhancedui.widget.UiRowContent;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Shows what a share code or a layout of Inventory Buttons contains before it is added as a new preset.
 * Every action is listed in full, since a code can come from anyone.
 */
public final class ImportScreen extends UiSearchDialog {

    private static final int PASTE_W = 38;

    @FunctionalInterface
    private interface Reader {
        List<Result> read(ImportedIcons icons) throws ImportException;
    }

    private final boolean fromClipboard;
    private final UnaryOperator<String> presetName;
    private final Predicate<Preset> hasOnlyTakenIslands;
    private final Consumer<Preset> onImport;

    private Reader reader;
    /** Empty if there is a {@link #problem}. */
    private List<Result> results = List.of();
    /** The chosen one of {@link #results}, or null if there are none. */
    private Result result;
    private Problem problem;

    /** The SkyBlock items that {@link #result} was read with. */
    private List<SkyblockItemCatalog.Entry> items = List.of();
    private Map<String, SkyblockIcon> iconsById = Map.of();
    /** The items that only NEU and Firmament have, and how many of its lookups {@link #result} was read with. */
    private NeuItemIcons neuIcons = NeuItemIcons.create();
    private int neuLookups;
    /** Only for {@link #iconGeneration}, since the textures of older ones may be gone. */
    private final Map<IconSpec, UiGraphic> localIcons = new HashMap<>();
    private long iconGeneration = ButtonIcons.getCacheGeneration();
    private Component cachedInfo = Component.empty();
    private Result cachedInfoResult;
    private boolean waiting;
    /** Where the list starts. */
    private int listX;

    /** Reads the clipboard if {@code layout} is null. */
    public ImportScreen(
            Screen parent,
            InventoryButtonsMod.Layout layout,
            UnaryOperator<String> presetName,
            Predicate<Preset> hasOnlyTakenIslands,
            Consumer<Preset> onImport) {
        super(ButtonEditorScreen.THEME, text("import.title"), parent, text("import.name"));
        this.fromClipboard = layout == null;
        this.presetName = presetName;
        this.hasOnlyTakenIslands = hasOnlyTakenIslands;
        this.onImport = onImport;
        if (layout == null) {
            readClipboard();
        } else {
            reader = icons -> List.of(InventoryButtonsMod.read(layout, icons));
            read();
        }
    }

    /** The items were released if the screen was closed before, so they may have to load again. */
    @Override
    protected void buildContent(int x, int y, int w, int h) {
        listX = x;
        updateWaiting();
        super.buildContent(x, y, w, h);
    }

    // ── Reading ────────────────────────────────────────────────────────────────

    private void readClipboard() {
        CustomIcons.release(); // Missing pictures may have been added since the last time.
        String text = Minecraft.getInstance().keyboardHandler.getClipboard();
        reader = icons -> ButtonImportExport.parseAll(text, icons);
        result = null;
        neuIcons = NeuItemIcons.create(); // Tries again what could not be downloaded.
        read();
    }

    private void paste() {
        readClipboard();
        rebuildList(false);
    }

    /** What a preset is called in the list. */
    private String nameOf(Result of) {
        if (of != null && of.name() != null) {
            return ButtonRenderer.shorten(of.name());
        }
        List<Result> unnamed = results.stream().filter(other -> other.name() == null).toList();
        return unnamed.size() > 1
                ? text("import.default_name.numbered", unnamed.indexOf(of) + 1).getString()
                : text("import.default_name").getString();
    }

    private void choose(Result chosen) {
        result = chosen;
        updateWaiting();
        rebuildList(true);
    }

    private void retry() {
        neuIcons.forgetFailed();
        updateWaiting();
        rebuildList(true);
    }

    private void read() {
        SkyblockItemCatalog catalog = SkyblockItemCatalog.get();
        if (catalog.items() != items) {
            items = catalog.items();
            iconsById = new HashMap<>();
            items.forEach(item -> iconsById.put(item.icon().skyblockId(), item.icon()));
        }
        neuLookups = neuIcons.finishedLookups();
        // The same text gives the same presets again. An immutable list cannot be searched for null.
        int chosen = result != null ? Math.max(0, results.indexOf(result)) : 0;
        problem = null;
        try {
            results = reader.read(new ImportedIcons(
                    SkyblockItemCatalog::isMinecraftItem, iconsById::get, neuIcons::get, ButtonIcons::fromItemText));
            result = results.get(Math.min(chosen, results.size() - 1));
        } catch (ImportException e) {
            results = List.of();
            result = null;
            problem = e.problem();
        }
        updateWaiting();
    }

    private void updateWaiting() {
        if (hasUnknownItems()) {
            SkyblockItemCatalog.get().ensureLoaded();
            if (!isLoadingItems()) { // Hypixel has most of them, in one file.
                neuIcons.lookUp(result.unknownItems());
            }
        }
        waiting = isLoadingIcons();
    }

    private boolean hasUnknownItems() {
        return result != null && !result.unknownItems().isEmpty();
    }

    private boolean isLoadingIcons() {
        return isLoadingItems() || (hasUnknownItems() && neuIcons.isLoading());
    }

    /** The saved items are good enough while it checks for newer ones. */
    private boolean isLoadingItems() {
        SkyblockItemCatalog catalog = SkyblockItemCatalog.get();
        return hasUnknownItems() && catalog.items().isEmpty() && catalog.status() == Status.LOADING;
    }

    @Override
    public void tick() {
        super.tick();
        if (hasUnknownItems()
                && (SkyblockItemCatalog.get().items() != items || neuIcons.finishedLookups() != neuLookups)) {
            read();
            rebuildList(true);
        } else if (waiting != isLoadingIcons()) {
            updateWaiting();
            rebuildList(true);
        } else if (iconGeneration != ButtonIcons.getCacheGeneration()) {
            rebuildList(true);
        }
    }

    // ── List ───────────────────────────────────────────────────────────────────

    @Override
    protected int searchControlsWidth() {
        return fromClipboard ? PASTE_W : 0;
    }

    @Override
    protected void addSearchControls(int x, int y) {
        if (fromClipboard) {
            UiButton paste = add("paste", new UiButton(
                    theme(), Variant.NEUTRAL, x, y, PASTE_W, UiTheme.CONTROL_H, text("import.paste"),
                    this::paste));
            paste.setTooltip(Tooltip.create(text("import.paste_tip")));
        }
    }

    @Override
    protected int maxQueryLength() {
        return ButtonModel.MAX_PRESET_NAME;
    }

    /** The list does not depend on the name. */
    @Override
    protected void onTyped() {
        updateConfirm();
    }

    @Override
    protected void addRows() {
        if (iconGeneration != ButtonIcons.getCacheGeneration()) {
            iconGeneration = ButtonIcons.getCacheGeneration();
            localIcons.clear();
        }
        if (result == null) {
            addHint(text("import.problem." + problem.name().toLowerCase(Locale.ROOT)));
            if (fromClipboard) {
                addHint(text("import.help"));
            }
            return;
        }
        if (results.size() > 1) {
            addGroup(text("import.found", results.size()));
            for (Result found : results) {
                UiRowContent content = new UiRowContent(Component.literal(nameOf(found))).withInfo(describe(found));
                addRow(content, _ -> choose(found)).setSelected(found == result);
            }
            addGap();
            addGroup(text("import.content"));
        } else if (result.name() != null) {
            addHint(text(fromClipboard ? "import.shared_name" : "import.layout_name", nameOf(result)));
        }
        if (waiting) {
            addHint(text("import.loading"));
        } else if (neuIcons.hasFailed(result.unknownItems())) {
            addHint(text("import.icons_failed"));
            Component retry = text("import.retry");
            addToList(new UiButton(theme(), Variant.NEUTRAL, listX, nextY(), UiButton.widthFor(font, retry),
                    UiTheme.CONTROL_H, retry, this::retry));
            addGap();
        }
        if (hasOnlyTakenIslands.test(result.preset())) {
            addHint(text("import.islands_taken"));
        }
        for (ShortcutButton button : result.preset().buttons()) {
            List<Component> actions = ButtonRenderer.describeActions(button, this::presetNameOf);
            if (actions.isEmpty()) {
                addButtonRow(button, text("import.no_action"));
            }
            actions.forEach(action -> addButtonRow(button, action));
        }
    }

    /** The imported preset is not in the editor yet, but its buttons can switch to it. */
    private String presetNameOf(String presetId) {
        return result.preset().id().equals(presetId) ? nameOf(result) : presetName.apply(presetId);
    }

    private void addButtonRow(ShortcutButton button, Component action) {
        UiGraphic icon = localIcons.computeIfAbsent(button.icon(), ButtonIcons::createGraphic);
        UiRow row = addRow(new UiRowContent(action).withSlot(icon).withInfo(iconInfo(button)), _ -> {});
        MutableComponent tip = Component.empty();
        String label = ButtonRenderer.shortLabel(button);
        if (!label.isEmpty()) {
            tip.append(label).append("\n");
        }
        tip.append(action);
        if (!waiting && button.icon() instanceof MissingIcon(var name)) {
            tip.append("\n").append(text("import.icon_name", ButtonRenderer.shorten(name)));
        }
        row.setTooltip(Tooltip.create(tip));
        row.active = false; // Only there to read.
    }

    private Component iconInfo(ShortcutButton button) {
        if (button.icon() instanceof CustomImageIcon(var fileName) && CustomIcons.get(fileName) == null) {
            return text("import.picture_missing");
        }
        if (!waiting && button.icon() instanceof MissingIcon) {
            return text("import.icon_missing");
        }
        return !waiting && result.replacedIcons().contains(button.id())
                ? text("import.icon_replaced")
                : Component.empty();
    }

    @Override
    protected Component info() {
        if (result == null) {
            cachedInfoResult = null;
            cachedInfo = Component.empty();
        } else if (result != cachedInfoResult) {
            cachedInfoResult = result;
            cachedInfo = describe(result);
        }
        return cachedInfo;
    }

    @Override
    public void removed() {
        super.removed();
        localIcons.clear();
        iconsById = Map.of();
        items = List.of();
        CustomIcons.release();
        SkyblockItemCatalog.releaseIfLoaded();
    }

    private static Component describe(Result result) {
        return text(
                "import.info",
                text("import.source." + result.source().name().toLowerCase(Locale.ROOT)),
                result.preset().buttons().size());
    }

    @Override
    protected boolean canConfirm() {
        return result != null && !waiting && !query.isBlank();
    }

    @Override
    protected Component confirmProblem() {
        return result != null && !waiting ? text("import.name_needed") : null;
    }

    @Override
    protected Component confirmText() {
        return text("import.confirm");
    }

    @Override
    protected void confirm() {
        onImport.accept(result.preset().withName(query.strip()));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.picker." + key, args);
    }
}
