package com.github.kd_gaming1.skyblockenhancements.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Base of the screens made with this package. Hides the rendering differences between Minecraft versions. */
public abstract class UiScreen extends Screen {

    protected UiScreen(Component title) {
        super(title);
    }

    /** Draws behind the widgets. */
    protected void renderBehind(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

    /** Draws in front of the widgets, such as an open {@code UiPopupMenu} or {@code UiColorPicker}. */
    protected void renderInFront(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {}

    /** While true, widgets get no mouse position, so nothing behind the popup reacts to hovering. */
    protected boolean isPopupOpen() {
        return false;
    }

    //? if >=26.4 {
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        renderBehind(graphics, graphics.mouseX(), graphics.mouseY());
        if (isPopupOpen()) {
            graphics.extractWithoutMouse(() -> super.extractRenderState(graphics));
        } else {
            super.extractRenderState(graphics);
        }
        renderInFront(graphics, graphics.mouseX(), graphics.mouseY());
    }
    //?} else {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        renderBehind(graphics, mouseX, mouseY);
        if (isPopupOpen()) {
            super.extractRenderState(graphics, Integer.MIN_VALUE, Integer.MIN_VALUE, partialTick);
        } else {
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        renderInFront(graphics, mouseX, mouseY);
    }
    *///?}

    /** The back button of a mouse. Goes up one level. */
    protected void goBack() {
        onClose();
    }

    /** The forward button of a mouse. Opens again what {@link #goBack} closed. */
    protected void goForward() {}

    /** Call this first when overriding {@link #mouseClicked}. Returns whether it was one of those buttons. */
    protected final boolean navigate(MouseButtonEvent event) {
        switch (event.button()) {
            case InputConstants.MOUSE_BUTTON_4 -> goBack();
            case InputConstants.MOUSE_BUTTON_5 -> goForward();
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return navigate(event) || super.mouseClicked(event, doubleClick);
    }

    /**
     * Ignores widgets that are no longer shown. Vanilla focuses a clicked widget after its handler has
     * run, which would otherwise leave keyboard input going to one the handler has replaced.
     */
    @Override
    public void setFocused(GuiEventListener listener) {
        if (listener == null || children().contains(listener)) {
            super.setFocused(listener);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
