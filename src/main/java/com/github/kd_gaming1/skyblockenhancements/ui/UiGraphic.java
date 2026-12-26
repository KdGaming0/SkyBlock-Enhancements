package com.github.kd_gaming1.skyblockenhancements.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Something to draw in a slot, {@link UiTheme#ICON_SIZE} wide and high: an item or an image. */
@FunctionalInterface
public interface UiGraphic {

    void draw(GuiGraphicsExtractor graphics, int x, int y);

    static UiGraphic of(ItemStack item) {
        return (graphics, x, y) -> graphics.item(item, x, y);
    }

    /** The whole texture, as large as fits. {@code width} and {@code height} are only used for its shape. */
    static UiGraphic of(Identifier texture, int width, int height) {
        int size = UiTheme.ICON_SIZE;
        int longest = Math.max(width, height);
        int w = Math.max(1, Math.round((float) size * width / longest));
        int h = Math.max(1, Math.round((float) size * height / longest));
        return (graphics, x, y) -> graphics.blit(
                GuiPipeline.TEXTURED, texture, x + (size - w) / 2, y + (size - h) / 2, 0f, 0f, w, h, w, h);
    }
}
