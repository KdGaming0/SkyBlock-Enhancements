package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiColor;
import com.github.kd_gaming1.skyblockenhancements.ui.UiDraw;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Button showing text, an item, a one-color icon, an item with text, or a color. */
public final class UiButton extends UiWidget {

    private static final int ITEM_SIZE = 16;
    private static final int SWATCH_W = 18;

    public enum Variant {
        NEUTRAL,
        /** The main action of a screen, in gold. Use at most one. */
        PRIMARY,
        DANGER,
        /** An item slot. */
        SLOT
    }

    private static final int DROPDOWN_TEXT_X = 6;
    private static final int DROPDOWN_ARROW_W = 14;

    private final Variant variant;
    private final Runnable onPress;
    /** Null if this shows something else. */
    private UiGraphic item;
    private Identifier icon;
    private boolean textAfterIcon;
    private Identifier picture;
    private boolean dropdown;
    /** The color to show, or null if this is not a color button. */
    private Integer color;
    private boolean selected;
    private boolean emphasized = true;
    private boolean switchedOn;

    public UiButton(
            UiTheme theme, Variant variant, int x, int y, int w, int h, Component text, Runnable onPress) {
        super(theme, x, y, w, h, text);
        this.variant = variant;
        this.onPress = onPress;
    }

    /** Shows an item before the text, or on its own if the text is empty. */
    public UiButton withItem(ItemStack item) {
        this.item = item.isEmpty() ? null : UiGraphic.of(item);
        return this;
    }

    public UiButton withItem(UiGraphic item) {
        this.item = item;
        return this;
    }

    /** Shows an icon from {@link UiTheme#icon} instead of the text, which is still narrated. */
    public UiButton withIcon(Identifier icon) {
        this.icon = icon;
        return this;
    }

    /** Shows an icon before the text, both aligned left. See {@link #widthWithIcon}. */
    public UiButton withIconAndText(Identifier icon) {
        textAfterIcon = true;
        return withIcon(icon);
    }

    /** Width of a button that fits an icon and this text. */
    public static int widthWithIcon(Font font, Component text) {
        return UiTheme.ICON_SIZE + font.width(text) + 6;
    }

    /** Like {@link #withIcon}, for an icon with colors of its own. */
    public UiButton withPicture(Identifier picture) {
        this.picture = picture;
        return this;
    }

    /** Aligns the text left and adds an arrow, for buttons that open a list. */
    public UiButton asDropdown() {
        dropdown = true;
        return this;
    }

    /** How wide the text of a dropdown of this width can be before it is cut off. */
    public static int dropdownTextWidth(int w) {
        return w - DROPDOWN_TEXT_X - DROPDOWN_ARROW_W;
    }

    /** Shows a color and its hex code, for buttons that open a {@code UiColorPicker}. */
    public UiButton withColor(int color) {
        setColor(color);
        return asDropdown();
    }

    /** Shows {@code text} instead, for when no color is set. */
    public void withoutColor(Component text) {
        color = null;
        setMessage(text);
        dropdown = true;
    }

    public void setColor(int color) {
        this.color = color;
        setMessage(Component.literal(UiColor.toHex(color, false)));
    }

    /** Makes this look pressed in, for the chosen option and for switches that show the same when on and off. */
    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    /** Only makes the text gold, for buttons that say {@code On} or {@code Off}. */
    public void setSwitchedOn(boolean switchedOn) {
        this.switchedOn = switchedOn;
    }

    /** Whether a {@link Variant#PRIMARY} button is gold right now, such as only when there is work to save. */
    public void setEmphasized(boolean emphasized) {
        this.emphasized = emphasized;
    }

    @Override
    protected void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        boolean hovered = active && isHovered();

        if (variant == Variant.SLOT) {
            UiDraw.sprite(graphics, theme.slot(), x, y, w, h);
            if (hovered) {
                graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, UiTheme.SLOT_HOVER_FILL);
            }
            if (item != null) {
                item.draw(graphics, x + (w - ITEM_SIZE) / 2, y + (h - ITEM_SIZE) / 2);
            }
        } else {
            boolean gold = active && variant == Variant.PRIMARY && emphasized;
            UiDraw.sprite(graphics, selected ? theme.inset() : gold ? theme.cardSelected() : theme.card(), x, y, w, h);
            if (hovered && !gold) {
                UiDraw.sprite(graphics, theme.cardHover(), x, y, w, h);
            }
            renderContents(graphics, textColor(hovered, gold));
        }
        if (isFocused()) {
            UiDraw.sprite(graphics, theme.selection, x, y, w, h);
        }
    }

    private int textColor(boolean hovered, boolean gold) {
        if (!active) {
            return theme.colors().textFaint();
        }
        if (selected || switchedOn) {
            return theme.colors().textSelected(); // Also while hovered, so it stays clear what is on.
        }
        if (hovered) {
            return theme.colors().textStrong();
        }
        if (variant == Variant.DANGER) {
            return theme.colors().danger();
        }
        return gold ? theme.colors().textSelected() : theme.colors().text();
    }

    private void renderContents(GuiGraphicsExtractor graphics, int color) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();
        if (picture != null) {
            int size = UiTheme.ICON_SIZE;
            UiDraw.sprite(graphics, picture, x + (w - size) / 2, y + (h - size) / 2, size, size);
            return;
        }
        if (icon != null && textAfterIcon) {
            int textX = UiTheme.ICON_SIZE;
            theme.drawIcon(graphics, icon, x, y + (h - UiTheme.ICON_SIZE) / 2, color);
            Component text = UiDraw.fitText(font, getMessage(), w - textX - 5);
            theme.drawText(graphics, font, text, x + textX, UiDraw.textY(y, h), color);
            return;
        }
        if (icon != null) {
            theme.drawIcon(graphics, icon, x + (w - UiTheme.ICON_SIZE) / 2, y + (h - UiTheme.ICON_SIZE) / 2, color);
            return;
        }
        if (dropdown) {
            int textX = DROPDOWN_TEXT_X;
            if (this.color != null) {
                graphics.fill(x + 3, y + 3, x + 3 + SWATCH_W, y + h - 3, 0xFF000000);
                graphics.fill(x + 4, y + 4, x + 2 + SWATCH_W, y + h - 4, 0xFF000000 | this.color);
                textX = SWATCH_W + 7;
            }
            Component text = UiDraw.fitText(font, getMessage(), w - textX - DROPDOWN_ARROW_W);
            theme.drawText(graphics, font, text, x + textX, UiDraw.textY(y, h), color);
            UiDraw.dropdownArrow(graphics, x + w, y, h, color);
            return;
        }
        if (item == null) {
            theme.drawCenteredText(graphics, font, getMessage(), x + 2, y, w - 4, h, color);
            return;
        }

        Component msg = getMessage();
        boolean itemOnly = msg == Component.empty()
                || (msg.getSiblings().isEmpty()
                        && msg.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents plain
                        && plain.text().isEmpty());
        int itemX = itemOnly ? x + (w - ITEM_SIZE) / 2 : x + 3;
        int itemY = y + (h - ITEM_SIZE) / 2;
        item.draw(graphics, itemX, itemY);
        if (!itemOnly) {
            theme.drawCenteredText(graphics, font, msg, x + 20, y, w - 24, h, color);
        } else if (selected) {
            graphics.fill(x + 5, y + h - 3, x + w - 5, y + h - 2, theme.colors().accent());
        }
        if (!active) {
            graphics.fill(itemX, itemY, itemX + ITEM_SIZE, itemY + ITEM_SIZE, theme.colors().cover());
        }
    }

    /** Does what a click does, without the sound. */
    public void press() {
        onPress.run();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        press();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return pressWithKey(event, onPress);
    }
}
