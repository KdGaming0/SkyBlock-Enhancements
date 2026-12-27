package com.github.kd_gaming1.skyblockenhancements.ui.widget;

import com.github.kd_gaming1.skyblockenhancements.ui.UiTheme;
import java.time.Duration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Base of the {@code ui} widgets. Hides the rendering differences between Minecraft versions, and
 * leaves keyboard focus alone when clicked, so a screen's shortcuts keep working.
 */
public abstract class UiWidget extends AbstractWidget {

    public static final Duration TOOLTIP_DELAY = Duration.ofMillis(350);

    protected final UiTheme theme;
    protected final Font font = Minecraft.getInstance().font;
    private boolean silent;

    protected UiWidget(UiTheme theme, int x, int y, int w, int h, Component message) {
        super(x, y, w, h, message);
        this.theme = theme;
        setTooltipDelay(TOOLTIP_DELAY);
    }

    protected abstract void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    //? if >=26.4 {
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        if (isScrolledOut(graphics)) {
            return;
        }
        render(graphics, graphics.mouseX(), graphics.mouseY());
        handleCursor(graphics);
    }
    //?} else {
    /*@Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (isScrolledOut(graphics)) {
            return;
        }
        render(graphics, mouseX, mouseY);
        handleCursor(graphics);
    }
    *///?}

    /** Lists can be long, with only a few widgets in view. None is taller than the area that scrolls it. */
    private boolean isScrolledOut(GuiGraphicsExtractor graphics) {
        return !graphics.containsPointInScissor(getX(), getY())
                && !graphics.containsPointInScissor(getX(), getY() + getHeight() - 1);
    }

    /** The field is not public in every Minecraft version. */
    public final void setShown(boolean shown) {
        visible = shown;
    }

    /** Turns off the click sound, for actions that play their own. */
    public void setSilent() {
        silent = true;
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        playClick();
    }

    final void playClick() {
        if (!silent) {
            playClickSound();
        }
    }

    /** Runs {@code press} if the key is one that clicks a focused button. */
    protected final boolean pressWithKey(KeyEvent event, Runnable press) {
        if (!isActive() || !event.isSelection()) {
            return false;
        }
        playClick();
        press.run();
        return true;
    }

    public static void playClickSound() {
        Minecraft.getInstance()
                .getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f, 0.25f));
    }

    @Override
    public boolean shouldTakeFocusAfterInteraction() {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
