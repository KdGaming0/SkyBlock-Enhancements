package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder.Refused;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIconFolder.Result;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.CustomIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.HeadTexture;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiButton.Variant;
import com.github.kd_gaming1.skyblockenhancements.ui.widget.UiTextField;
import com.mojang.blaze3d.Blaze3D;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** What only the Custom tab of the icon picker has: the user's PNG files and the field for a head texture. */
final class CustomIconTab {

    private static final UiTheme THEME = ButtonEditorScreen.THEME;
    private static final int LABEL_GAP = 6;
    /** How often to look for new files, in ticks. */
    private static final int CHECK_INTERVAL = 20;
    private static final Component HEAD_LABEL = text("head");
    private static final Component FOLDER_FAILED_LABEL = text("folder_failed");

    private final CustomIconFolder folder = CustomIcons.folder();
    /** Gets the head while the text is one, and otherwise null. */
    private final Consumer<SkullIcon> onHead;

    private Result files;
    private List<IconEntry> entries = List.of();
    /** Dropped files that were not copied. They are listed until the picker closes, to say why. */
    private final Map<String, Refused> dropRefused = new LinkedHashMap<>();
    private boolean folderFailed;
    private String headText = "";
    private int ticks;

    private UiButton folderButton;
    private UiTextField headField;
    private int labelX;

    CustomIconTab(Consumer<SkullIcon> onHead) {
        this.onHead = onHead;
    }

    // ── Widgets ────────────────────────────────────────────────────────────────

    UiButton createFolderButton(int x, int y, int w) {
        folderButton = new UiButton(
                THEME, Variant.NEUTRAL, x, y, w, UiTheme.CONTROL_H, text("open_folder"), this::openFolder);
        folderButton.setTooltip(Tooltip.create(text("tip.open_folder")));
        return folderButton;
    }

    UiTextField createHeadField(Font font, int x, int y, int w) {
        labelX = x + 1;
        int labelW = 1 + font.width(text("head")) + LABEL_GAP;
        headField = new UiTextField(
                x + labelW, y, w - labelW, UiTheme.CONTROL_H, text("head"), text("head_hint"), true);
        headField.setMaxLength(HeadTexture.MAX_LENGTH);
        headField.setValue(headText);
        headField.setInvalid(isHeadInvalid());
        headField.setTooltip(Tooltip.create(text("tip.head")));
        headField.setResponder(this::onHeadTyped);
        return headField;
    }

    UiTextField headField() {
        return headField;
    }

    void setShown(boolean shown) {
        folderButton.setShown(shown);
        headField.setShown(shown);
    }

    /** The label of the head field, and a problem with the folder in the space beside the preview. */
    void render(GuiGraphicsExtractor graphics, Font font, int noticeX, int noticeY, int noticeW) {
        THEME.drawText(
                graphics,
                font,
                HEAD_LABEL,
                labelX,
                UiDraw.textY(headField.getY(), UiTheme.CONTROL_H),
                THEME.colors().text());
        if (folderFailed) {
            Component fitted = UiDraw.fitText(font, FOLDER_FAILED_LABEL, noticeW);
            THEME.drawText(
                    graphics, font, fitted, noticeX, UiDraw.textY(noticeY, UiTheme.CONTROL_H), THEME.colors().danger());
        }
    }

    // ── Heads ──────────────────────────────────────────────────────────────────

    void setHead(SkullIcon head) {
        headText = head.textureBase64();
    }

    /** Empties the field, for when something else is picked. */
    void clearHead() {
        if (!headText.isEmpty()) {
            headField.setValue("");
        }
    }

    private void onHeadTyped(String value) {
        headText = value;
        headField.setInvalid(isHeadInvalid());
        String texture = HeadTexture.parse(value);
        onHead.accept(texture != null ? new SkullIcon(texture) : null);
    }

    private boolean isHeadInvalid() {
        return !headText.isBlank() && HeadTexture.parse(headText) == null;
    }

    // ── Files ──────────────────────────────────────────────────────────────────

    List<IconEntry> entries() {
        return entries;
    }

    /** Looks for changes now and then, since files can be added while the picker is open. */
    boolean tick() {
        return ++ticks % CHECK_INTERVAL == 0 && readFiles();
    }

    /** Returns whether anything changed since the last time. */
    boolean readFiles() {
        Result current = folder.list();
        if (current == files) {
            return false;
        }
        CustomIcons.release(); // A file may have been added, or replaced by another picture.
        files = current;
        updateEntries();
        return true;
    }

    /** Files that cannot be used come first, so it is clear why they are missing from the rest. */
    private void updateEntries() {
        Map<String, Refused> refused = new LinkedHashMap<>(dropRefused);
        files.refused().forEach(file -> refused.put(file.name(), file));
        List<IconEntry> list = new ArrayList<>();
        for (Refused file : refused.values()) {
            list.add(IconEntry.unusableFile(
                    file.name(), text("refused." + file.problem().name().toLowerCase(Locale.ROOT))));
        }
        for (String name : files.names()) {
            list.add(IconEntry.file(name));
        }
        entries = List.copyOf(list);
    }

    /** Copies the files into the folder. Returns the last one that could be used, or null. */
    CustomImageIcon importFiles(List<Path> paths) {
        Result imported = folder.importFiles(paths, CustomIcons::canDecode);
        dropRefused.clear();
        imported.refused().forEach(file -> dropRefused.put(file.name(), file));
        if (!readFiles()) {
            updateEntries();
        }
        return imported.names().isEmpty() ? null : new CustomImageIcon(imported.names().getLast());
    }

    boolean hasRefusedDrops() {
        return !dropRefused.isEmpty();
    }

    private void openFolder() {
        try {
            Blaze3D.openPath(folder.open());
            folderFailed = false;
        } catch (IOException e) {
            SkyblockEnhancements.LOGGER.warn("Could not make the icons folder", e);
            folderFailed = true;
        }
    }

    private static Component text(String key, Object... args) {
        return IconPickerScreen.text(key, args);
    }
}
