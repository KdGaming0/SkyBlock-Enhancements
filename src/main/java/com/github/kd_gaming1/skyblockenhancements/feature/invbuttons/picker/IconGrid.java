package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconFilter.Section;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import com.github.kd_gaming1.skyblockenhancements.ui.layout.UiScrollArea;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Scrollable slots with the icons that match the search, like a chest. They can be under headings. */
final class IconGrid extends UiScrollArea {

    private static final UiTheme THEME = ButtonEditorScreen.THEME;
    static final int SLOT = UiTheme.SLOT_SIZE;
    private static final int HEADING_H = 14;
    private static final int GROUP_GAP = 4;

    /** A section and where its slots start, counted from the top of the content. */
    private record Block(Section section, Component count, int slotsY, int rows) {
        int bottom() {
            return slotsY + rows * SLOT;
        }
    }

    private final Font font = Minecraft.getInstance().font;
    private final int columns;
    private List<Block> blocks = List.of();
    private String selectedId;

    /** {@code x} and {@code y} are those of the first slot. */
    IconGrid(int x, int y, int columns, int rows, Component name) {
        // One pixel larger than the slots on each side, for the outline of the selected one.
        super(THEME, x - 1, y - 1, columns * SLOT + 1 + 3 + SCROLLBAR_W, rows * SLOT + 2, name);
        this.columns = columns;
    }

    void setPlace(int y, int rows) {
        setY(y - 1);
        setHeight(rows * SLOT + 2);
    }

    void setSections(List<Section> sections) {
        List<Block> placed = new ArrayList<>();
        int y = 0;
        for (Section section : sections) {
            if (section.group() != null) {
                y += (placed.isEmpty() ? 0 : GROUP_GAP) + HEADING_H;
            }
            int size = section.entries().size();
            Block block = new Block(
                    section,
                    Component.literal(String.format(Locale.ROOT, "%,d", size)),
                    y,
                    Math.ceilDiv(size, columns));
            placed.add(block);
            y = block.bottom();
        }
        blocks = List.copyOf(placed);
        setContentHeight(y + 2);
        setScrollAmount(scrollAmount()); // The list may have become shorter.
    }

    /** {@code id} can be null. */
    void setSelected(String id) {
        selectedId = id;
    }

    /** Scrolls to the selected icon, or to the top if it is not in the list. */
    void scrollToSelected() {
        for (Block block : blocks) {
            List<IconEntry> entries = block.section().entries();
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).id.equals(selectedId)) {
                    int rowsAbove = (getHeight() / SLOT - 1) / 2;
                    setScrollAmount(block.slotsY() + (i / columns - rowsAbove) * SLOT);
                    return;
                }
            }
        }
        setScrollAmount(0);
    }

    /** Two whole rows. */
    @Override
    protected double scrollRate() {
        return 2 * SLOT;
    }

    @Override
    protected void renderContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int scroll) {
        int left = getX() + 1;
        int top = getY() + 1 - scroll;
        int bottom = getY() + getHeight();
        boolean grouped = !blocks.isEmpty() && blocks.getFirst().section().group() != null;
        if (!grouped) {
            // Also draws slots without an icon, so a short list still looks like a chest.
            int slotsTop = getY() + 1 - scroll % SLOT;
            UiDraw.sprite(
                    graphics, THEME.slot(), left, slotsTop, columns * SLOT, Math.ceilDiv(bottom - slotsTop, SLOT) * SLOT);
        }

        IconEntry hovered = entryAt(mouseX, mouseY);
        int selectedX = -1;
        int selectedY = -1;
        for (Block block : blocks) {
            int slotsY = top + block.slotsY();
            if (slotsY >= bottom + HEADING_H) {
                break;
            }
            if (top + block.bottom() <= getY()) {
                continue;
            }
            List<IconEntry> entries = block.section().entries();
            if (grouped) {
                renderHeading(graphics, block, left, slotsY - HEADING_H);
            }
            int firstRow = Math.max(0, (getY() - slotsY) / SLOT);
            int lastRow = Math.min(block.rows(), Math.ceilDiv(bottom - slotsY, SLOT));
            for (int row = firstRow; row < lastRow; row++) {
                int y = slotsY + row * SLOT;
                int first = row * columns;
                int last = Math.min(entries.size(), first + columns);
                if (grouped) {
                    UiDraw.sprite(graphics, THEME.slot(), left, y, (last - first) * SLOT, SLOT);
                }
                for (int i = first; i < last; i++) {
                    IconEntry entry = entries.get(i);
                    int x = left + (i - first) * SLOT;
                    if (entry == hovered) {
                        graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, UiTheme.SLOT_HOVER_FILL);
                    }
                    entry.preview().draw(graphics, x + 1, y + 1);
                    if (entry.id.equals(selectedId)) {
                        selectedX = x;
                        selectedY = y;
                    }
                }
            }
        }
        if (selectedX >= 0) {
            UiDraw.sprite(graphics, THEME.selection, selectedX - 1, selectedY - 1, SLOT + 2, SLOT + 2);
        }
    }

    private void renderHeading(GuiGraphicsExtractor graphics, Block block, int x, int y) {
        int textY = UiDraw.textY(y, HEADING_H);
        int countX = x + columns * SLOT - 1 - font.width(block.count());
        THEME.drawText(graphics, font, block.count(), countX, textY, THEME.colors().textMuted());
        Component name = UiDraw.fitText(font, block.section().group().name(), countX - x - 5);
        THEME.drawText(graphics, font, name, x + 1, textY, THEME.colors().text());
    }

    /** The icon at this position, or null outside the slots. */
    IconEntry entryAt(double mouseX, double mouseY) {
        int dx = (int) mouseX - getX() - 1;
        int dy = (int) mouseY - getY() - 1 + (int) scrollAmount();
        if (!isMouseOver(mouseX, mouseY) || dx < 0 || dy < 0 || dx >= columns * SLOT) {
            return null;
        }
        for (Block block : blocks) {
            if (dy >= block.slotsY() && dy < block.bottom()) {
                int index = (dy - block.slotsY()) / SLOT * columns + dx / SLOT;
                List<IconEntry> entries = block.section().entries();
                return index < entries.size() ? entries.get(index) : null;
            }
        }
        return null;
    }
}
