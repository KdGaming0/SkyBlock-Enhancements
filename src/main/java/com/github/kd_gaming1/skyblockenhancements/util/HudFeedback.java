package com.github.kd_gaming1.skyblockenhancements.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Thin helper for consistent action-bar messages and UI sound feedback across features.
 */
public final class HudFeedback {

    private HudFeedback() {}

    public static void showOverlay(String translationKey, Object... args) {
        showOverlay(Component.translatable(translationKey, args));
    }

    public static void showOverlay(Component message) {
        Minecraft client = Minecraft.getInstance();
        if (client.gui != null) {
            client.gui.hud.setOverlayMessage(message, false);
        }
    }

    public static void playUiSound(Holder<SoundEvent> sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    public static void playUiSound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    /** Plays a subtle positive (higher pitch) or negative (lower pitch) UI click sound. */
    public static void playClick(boolean positive) {
        playUiSound(SoundEvents.UI_BUTTON_CLICK, positive ? 1.4f : 0.8f);
    }
}
