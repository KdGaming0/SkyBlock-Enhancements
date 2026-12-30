package com.github.kd_gaming1.skyblockenhancements.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4 {
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
//?} else {
/*import net.minecraft.client.gui.screens.inventory.InventoryScreen;
*///?}
import net.minecraft.client.player.LocalPlayer;

/** The player in a picture of the inventory. */
public final class InventoryPlayer {

    private InventoryPlayer() {}

    /** {@code left} and {@code top} are those of the inventory. Same area and scale as vanilla's. */
    public static void draw(GuiGraphicsExtractor graphics, int left, int top, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        //? if >=26.4 {
        EntityPortraitWidget.extractEntityInInventoryFollowsMouse(
                graphics, left + 26, top + 8, left + 75, top + 78, 30.0f, 0.0625f, player);
        //?} else {
        /*InventoryScreen.extractEntityInInventoryFollowsMouse(
                graphics, left + 26, top + 8, left + 75, top + 78, 30, 0.0625f, mouseX, mouseY, player);
        *///?}
    }
}
