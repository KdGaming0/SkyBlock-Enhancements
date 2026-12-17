package com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * Per-{@link PauseScreen} controller that guards multiplayer disconnect clicks according to
 * {@link SkyblockEnhancementsConfig#confirmDisconnect}.
 */
public final class ConfirmDisconnect {

    private final DisconnectClickTracker tracker = new DisconnectClickTracker();
    private @Nullable Button pendingButton;
    private @Nullable Component originalLabel;

    /**
     * Wraps the vanilla disconnect button callback. Resets any stale pending click state from a
     * previous {@link PauseScreen#init()} pass (such as after a window resize or sub-screen).
     */
    public Button.OnPress wrapDisconnectAction(
            PauseScreen screen, Minecraft minecraft, Button.OnPress original) {
        reset();
        return button -> handlePress(screen, minecraft, button, original);
    }

    private void handlePress(
            PauseScreen screen, Minecraft minecraft, Button button, Button.OnPress original) {
        ConfirmDisconnectMode mode = SkyblockEnhancementsConfig.confirmDisconnect;
        if (!SkyblockEnhancementsConfig.modEnabled
                || mode == null
                || mode == ConfirmDisconnectMode.OFF
                || minecraft.isLocalServer()) {
            original.onPress(button);
            return;
        }

        if (mode == ConfirmDisconnectMode.CONFIRM_SCREEN) {
            resetPendingLabel();
            minecraft.gui.setScreen(
                    new ConfirmScreen(
                            confirmed -> {
                                if (confirmed) {
                                    original.onPress(button);
                                } else {
                                    minecraft.gui.setScreen(screen);
                                }
                            },
                            Component.translatable("skyblock_enhancements.confirm_disconnect.title"),
                            Component.translatable("skyblock_enhancements.confirm_disconnect.message"),
                            CommonComponents.GUI_DISCONNECT,
                            CommonComponents.GUI_CANCEL));
            return;
        }

        int remaining = tracker.recordClick(mode.requiredClicks());
        if (remaining <= 0) {
            resetPendingLabel();
            original.onPress(button);
            return;
        }

        if (pendingButton != button) {
            pendingButton = button;
            originalLabel = button.getMessage();
        }
        button.setMessage(remainingLabel(remaining));
    }

    /** Restores the disconnect button's original label once a pending click window expires. */
    public void onTick() {
        if (tracker.checkExpired()) {
            resetPendingLabel();
        }
    }

    public void reset() {
        pendingButton = null;
        originalLabel = null;
        tracker.reset();
    }

    private void resetPendingLabel() {
        if (pendingButton != null && originalLabel != null) {
            pendingButton.setMessage(originalLabel);
        }
        reset();
    }

    private static Component remainingLabel(int remaining) {
        if (remaining == 1) {
            return Component.translatable("skyblock_enhancements.confirm_disconnect.click_again");
        }
        return Component.translatable("skyblock_enhancements.confirm_disconnect.click_more", remaining);
    }
}
