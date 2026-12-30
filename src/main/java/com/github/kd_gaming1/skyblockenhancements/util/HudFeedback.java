package com.github.kd_gaming1.skyblockenhancements.util;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Thin helper for consistent action-bar and chat messages, and UI sound feedback across features.
 */
public final class HudFeedback {

    private static final int VANILLA_OVERLAY_TICKS = 60;

    private static boolean internalOverlayUpdate;
    private static boolean overlayPinned;
    private static int pendingOverlayTicks = -1;

    private HudFeedback() {}

    public static void showOverlay(String translationKey, Object... args) {
        showOverlay(Component.translatable(translationKey, args));
    }

    public static void showOverlay(Component message) {
        showOverlay(message, VANILLA_OVERLAY_TICKS, false);
    }

    /**
     * Shows an action-bar message for {@code durationTicks} (20 ticks = 1 second) and prevents
     * external server action-bar updates (such as Hypixel SkyBlock's stats bar) from overwriting
     * it until the timer expires or {@link #clearOverlay()} is called.
     */
    public static void showPinnedOverlay(Component message, int durationTicks) {
        showOverlay(message, Math.max(1, durationTicks), true);
    }

    /** Clears the current action-bar message and releases any active pin immediately. */
    public static void clearOverlay() {
        showOverlay(Component.empty(), 0, false);
    }

    private static void showOverlay(Component message, int durationTicks, boolean pin) {
        Minecraft client = Minecraft.getInstance();
        if (client.gui == null) {
            return;
        }
        overlayPinned = pin;
        internalOverlayUpdate = true;
        pendingOverlayTicks = durationTicks;
        try {
            client.gui.hud.setOverlayMessage(message, false);
        } finally {
            pendingOverlayTicks = -1;
            internalOverlayUpdate = false;
        }
    }

    /** A red message in the chat, for when no screen can show it. Can be called on any thread. */
    public static void sendError(String translationKey, Object... args) {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (client.player != null) {
                client.player.sendSystemMessage(
                        Component.translatable(translationKey, args).withStyle(ChatFormatting.RED));
            }
        });
    }

    /** Used by {@code HudOverlayMixin} to ignore server action-bar overwrites while pinned. */
    public static boolean shouldBlockExternalOverlay(int remainingTicks) {
        if (internalOverlayUpdate || !overlayPinned) {
            return false;
        }
        if (remainingTicks > 0) {
            return true;
        }
        overlayPinned = false;
        return false;
    }

    /** Used by {@code HudOverlayMixin} to apply a custom tick duration, or {@code -1} for vanilla default. */
    public static int consumePendingOverlayTicks() {
        int ticks = pendingOverlayTicks;
        if (ticks >= 0) {
            pendingOverlayTicks = -1;
        }
        return ticks;
    }

    public static void playUiSound(Holder<SoundEvent> sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.25f));
    }

    public static void playUiSound(SoundEvent sound, float pitch) {
        playUiSound(Holder.direct(sound), pitch);
    }

    /** Plays a subtle positive (higher pitch) or negative (lower pitch) UI click sound. */
    public static void playClick(boolean positive) {
        playUiSound(SoundEvents.UI_BUTTON_CLICK, positive ? 1.4f : 0.8f);
    }
}
