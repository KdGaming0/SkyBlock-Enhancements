package com.github.kd_gaming1.skyblockenhancements.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** A list entry that can be selected, with an optional check box or picture before its name. */
public final class UiOptionRow extends UiWidget {

    public static final int HEIGHT = 16;

    private static final int BOX = 12;

    private enum Lead {
        NONE,
        CHECK_BOX,
        ADD,
        PICTURE
    }

    private final Component info;
    private final boolean infoOn;
    private final Consumer<Boolean> onPress;
    private Lead lead = Lead.NONE;
    private ItemStack item = ItemStack.EMPTY;
    private Supplier<Identifier> picture = () -> null;
    private boolean selected;

    /** {@code info} is shown on the right, brighter if {@code infoOn}. {@code onPress} gets whether it was a double click. */
    public UiOptionRow(
            UiTheme theme,
            int x,
            int y,
            int w,
            int h,
            Component name,
            Component info,
            boolean infoOn,
            Consumer<Boolean> onPress) {
        super(theme, x, y, w, h, name);
        this.info = info;
        this.infoOn = infoOn;
        this.onPress = onPress;
    }

    public UiOptionRow withCheckBox() {
        lead = Lead.CHECK_BOX;
        return this;
    }

    /** Shows a plus sign, for an entry that adds something to the list. */
    public UiOptionRow asAdd() {
        lead = Lead.ADD;
        return this;
    }

    /** {@code picture} is only asked once the row is on screen, and may return null. Used if {@code item} is empty. */
    public UiOptionRow withPicture(ItemStack item, Supplier<Identifier> picture) {
        lead = Lead.PICTURE;
        this.item = item;
        this.picture = picture;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        int h = getHeight();
        // Lists can be long, and only a few entries are in view.
        if (!graphics.containsPointInScissor(x, y) && !graphics.containsPointInScissor(x, y + h - 1)) {
            return;
        }
        int right = x + getWidth();
        boolean highlighted = isHovered() || isFocused();
        if (highlighted) {
            graphics.fill(x, y, right, y + h, theme.colors().hoverFill());
        }
        int textX = x + 2 + renderLead(graphics, x + 2, y, h);
        int textY = UiDraw.textY(y, h);
        int infoX = right - 3 - font.width(info);
        theme.drawText(
                graphics, font, info, infoX, textY, infoOn ? theme.colors().text() : theme.colors().textFaint());
        int color = selected
                ? theme.colors().textSelected()
                : highlighted ? theme.colors().textStrong() : theme.colors().text();
        theme.drawText(graphics, font, UiDraw.fitText(font, getMessage(), infoX - textX - 4), textX, textY, color);
    }

    /** Returns how much space it takes up. */
    private int renderLead(GuiGraphicsExtractor graphics, int x, int y, int h) {
        int boxY = y + (h - BOX) / 2;
        switch (lead) {
            case CHECK_BOX -> {
                UiDraw.sprite(graphics, theme.inset(), x, boxY, BOX, BOX);
                if (selected) {
                    theme.drawIcon(graphics, theme.icon("check"), x - 2, boxY - 2, theme.colors().accent());
                }
                return BOX + 5;
            }
            case ADD -> {
                UiDraw.sprite(graphics, theme.card(), x, boxY, BOX, BOX);
                theme.drawCenteredText(
                        graphics, font, Component.literal("+"), x, boxY, BOX, BOX, theme.colors().text());
                return BOX + 5;
            }
            case PICTURE -> {
                int size = UiTheme.ICON_SIZE;
                int iconY = y + (h - size) / 2;
                Identifier texture = item.isEmpty() ? picture.get() : null;
                if (!item.isEmpty()) {
                    graphics.item(item, x, iconY);
                } else if (texture != null) {
                    graphics.blit(GuiPipeline.TEXTURED, texture, x, iconY, 0f, 0f, size, size, size, size);
                }
                return size + 5;
            }
            default -> {
                return 0;
            }
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        onPress.accept(doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive() || !event.isSelection()) {
            return false;
        }
        playClick();
        onPress.accept(false);
        return true;
    }
}
