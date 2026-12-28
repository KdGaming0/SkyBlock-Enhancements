package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.io.ProfileSession;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.KeybindCategories;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.sdl.SDLMouse;

import java.util.List;
import java.util.Objects;

/**
 * Client-side, vanilla-compliant slot management: per-position locking and many-to-one
 * inventory→hotbar binding, sharing one keybind (default {@code L}, "Slot Edit").
 *
 * <p><b>Lock:</b> quick tap of the key toggles a lock on the hovered player-inventory slot (works
 * in any container). <b>Bind:</b> hold the key in the player inventory to enter bind mode — click
 * (or drag between) an inventory slot and a hotbar slot in either order to bind; right-click
 * either end to unbind. Outside bind mode, shift+left-click swaps via a single vanilla
 * {@code ContainerInput.SWAP}, and shift+right-click unbinds either end.
 */
public final class SlotManager {

    private static final long TAP_MAX_MILLIS = 250;

    private static final SlotStore STORE = new SlotStore();

    private static KeyMapping editKey;
    private static Integer pendingBindSlot;
    private static Integer pressAnchorSlot;
    private static boolean swallowedEditPress;

    // Tap-vs-hold detection (driven by the tick handler).
    private static boolean editKeyWasDown;
    private static long editKeyDownAtMillis;
    private static boolean editModeClickConsumed;
    private static Slot contextHoveredSlot;

    private SlotManager() {}

    /** Registers the per-profile store, keybind, tick handler, and reset hooks. */
    public static void init() {
        LegacySlotMigration.migrateIfNeeded(
                FabricLoader.getInstance().getConfigDir().resolve(SkyblockEnhancements.MOD_ID));

        ProfileSession session = ProfileSession.getInstance();
        session.register(STORE);
        session.onProfileChanged(SlotManager::clearTransientUiState);
        session.onLoadFailed(store -> {
            if (store == STORE && isEnabled()) {
                HudFeedback.sendError("skyblock_enhancements.slotlock.load_failed");
            }
        });

        editKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skyblock_enhancements.lock_slot",
                InputConstants.KEY_L,
                KeybindCategories.GENERAL));

        ClientTickEvents.END_CLIENT_TICK.register(SlotManager::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(SlotManager::clearTransientUiState));
    }

    // ── Key/input state ─────────────────────────────────────────────────────────

    public static boolean isEditKeyDown() {
        if (editKey == null) {
            return false;
        }
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(editKey);
        if (key == null || key.getValue() == InputConstants.UNKNOWN.getValue()) {
            return false;
        }
        if (key.getType() == InputConstants.Type.KEYBOARD) {
            return InputConstants.isKeyDown(key.getValue());
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            int button = key.getValue();
            return button >= 1
                    && button <= 31
                    && (SDLMouse.nSDL_GetMouseState(0L, 0L) & (1 << (button - 1))) != 0;
        }
        return false;
    }

    public static boolean isShiftDown() {
        return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
    }

    /** {@code true} if a mouse press was swallowed in bind mode and its release is still pending. */
    public static boolean hasSwallowedEditPress() {
        return swallowedEditPress;
    }

    /** Records that a click was handled in bind mode so releasing the key won't toggle a lock. */
    public static void notifyEditModeClick() {
        editModeClickConsumed = true;
    }

    /** Stashes the hovered slot each frame for the tap-to-lock handler. */
    public static void setHoveredSlot(Slot slot) {
        contextHoveredSlot = slot;
    }

    // ── Queries ─────────────────────────────────────────────────────────────────

    /** Returns {@code true} if the mod and at least one slot-management feature are enabled. */
    public static boolean isEnabled() {
        return SkyblockEnhancementsConfig.modEnabled
                && (SkyblockEnhancementsConfig.enableSlotLocking
                        || SkyblockEnhancementsConfig.enableSlotBinding);
    }

    /** Ensures the profile store is loaded for rendering and returns {@code true} if ready. */
    public static boolean isReady() {
        return ensureReady(false);
    }

    /** Every slot counts as locked for the moment in which a profile loads, since any of them could be. */
    public static boolean isLocked(int containerSlot) {
        return ensureReady(false)
                ? STORE.isLocked(containerSlot)
                : ProfileSession.getInstance().isLoading();
    }

    static boolean isLockedUnchecked(int containerSlot) {
        return STORE.isLocked(containerSlot);
    }

    static boolean hasAnyLocksUnchecked() {
        return STORE.hasAnyLocks();
    }

    public static Integer getBinding(int containerSlot) {
        return ensureReady(false) ? STORE.getBinding(containerSlot) : null;
    }

    static int getBindingPrimitiveUnchecked(int containerSlot) {
        return STORE.getBindingPrimitive(containerSlot);
    }

    public static Integer getSourceBoundToHotbar(int hotbarSlot) {
        return ensureReady(false) ? STORE.getSourceBoundToHotbar(hotbarSlot) : null;
    }

    static boolean hasBindingForSourceUnchecked(int containerSlot) {
        return STORE.hasBindingForSource(containerSlot);
    }

    static boolean isHotbarBoundUnchecked(int hotbarSlot) {
        return STORE.isHotbarBound(hotbarSlot);
    }

    static boolean hasAnyBindingsUnchecked() {
        return STORE.hasAnyBindings();
    }

    /** Returns the slot currently being dragged from, or the pending click-bind slot. */
    public static Integer getActiveBindAnchorSlot() {
        return pressAnchorSlot != null ? pressAnchorSlot : pendingBindSlot;
    }

    /** Resolves the live {@link Slot} for a player-inventory {@code getContainerSlot()} index. */
    public static Slot findInventorySlot(List<Slot> slots, int containerSlot) {
        for (Slot slot : slots) {
            if (slot.container instanceof Inventory && slot.getContainerSlot() == containerSlot) {
                return slot;
            }
        }
        return null;
    }

    /** Whether the current config permits dropping a locked hotbar item with Q. */
    public static boolean isDropKeyAllowedForLocked() {
        var mode = SkyblockEnhancementsConfig.dropLockedItemsWithQ;
        if (mode == null) {
            return false;
        }
        return switch (mode) {
            case ALWAYS -> true;
            case IN_DUNGEONS -> HypixelLocationState.isInDungeon();
            case NEVER -> false;
        };
    }

    // ── Mutations ───────────────────────────────────────────────────────────────

    public static void toggleLock(int containerSlot) {
        if (!ensureReady(true)) {
            return;
        }
        boolean nowLocked = STORE.toggleLock(containerSlot);
        ProfileSession.getInstance().saveAll();
        playFeedbackClick(nowLocked);
        HudFeedback.showOverlay(nowLocked
                ? "skyblock_enhancements.slotlock.locked"
                : "skyblock_enhancements.slotlock.unlocked");
    }

    /**
     * Records a left-button press in bind mode. Resolution happens on release so click-click and
     * drag gestures behave consistently without prematurely unbinding a slot being dragged.
     */
    public static void beginBindPress(Slot slot) {
        swallowedEditPress = true;
        if (slot != null && slot.container instanceof Inventory) {
            pressAnchorSlot = slot.getContainerSlot();
        } else {
            pressAnchorSlot = null;
        }
    }

    /**
     * Completes a left-button press/drag in bind mode. Works in both directions (inventory↔hotbar)
     * for both click-click and drag gestures.
     */
    public static void finishBindRelease(Slot releasedSlot) {
        Integer anchor = pressAnchorSlot;
        pressAnchorSlot = null;
        swallowedEditPress = false;

        if (anchor == null || releasedSlot == null || !(releasedSlot.container instanceof Inventory)) {
            return;
        }
        int relSlot = releasedSlot.getContainerSlot();

        // Drag gesture: pressed on one slot, released on a different slot.
        if (relSlot != anchor) {
            tryBindPair(anchor, relSlot);
            return;
        }

        // Plain click on a single slot: two-way click-click state machine.
        if (!isEditKeyDown()) {
            pendingBindSlot = null;
            return;
        }
        if (pendingBindSlot == null) {
            pendingBindSlot = anchor;
            return;
        }
        if (Objects.equals(pendingBindSlot, anchor)) {
            pendingBindSlot = null;
            return;
        }
        if (tryBindPair(pendingBindSlot, anchor)) {
            return;
        }
        // Clicked another slot on the same side (inventory->inventory or hotbar->hotbar): move selection.
        pendingBindSlot = anchor;
    }

    /** Unbinds either end (inventory source or hotbar target) of a bound pair. */
    public static boolean unbindSlot(Slot slot) {
        if (!(slot.container instanceof Inventory) || !ensureReady(false)) {
            return false;
        }
        int containerSlot = slot.getContainerSlot();
        if (Objects.equals(pendingBindSlot, containerSlot)) {
            pendingBindSlot = null;
        }
        if (!STORE.unbindAny(containerSlot)) {
            return false;
        }
        ProfileSession.getInstance().saveAll();
        playFeedbackClick(false);
        HudFeedback.showOverlay("skyblock_enhancements.slotbind.removed");
        return true;
    }

    private static boolean tryBindPair(int slotA, int slotB) {
        boolean aHotbar = isHotbarSlot(slotA);
        boolean bHotbar = isHotbarSlot(slotB);
        if (aHotbar == bHotbar) {
            return false;
        }
        if (!ensureReady(true)) {
            return false;
        }
        int source = aHotbar ? slotB : slotA;
        int hotbar = aHotbar ? slotA : slotB;
        STORE.setBind(source, hotbar);
        pendingBindSlot = null;
        ProfileSession.getInstance().saveAll();
        playFeedbackClick(true);
        HudFeedback.showOverlay("skyblock_enhancements.slotbind.created");
        return true;
    }

    private static void playFeedbackClick(boolean positive) {
        if (SkyblockEnhancementsConfig.slotManageSounds) {
            HudFeedback.playClick(positive);
        }
    }

    // ── Tick ────────────────────────────────────────────────────────────────────

    private static void onClientTick(Minecraft client) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || (!SkyblockEnhancementsConfig.enableSlotLocking
                        && !SkyblockEnhancementsConfig.enableSlotBinding)) {
            if (pendingBindSlot != null
                    || pressAnchorSlot != null
                    || swallowedEditPress
                    || contextHoveredSlot != null
                    || editKeyWasDown) {
                clearTransientUiState();
            }
            return;
        }
        if (client.player != null) {
            ensureReady(false); // Loads outside SkyBlock before the first key press or click needs it.
        }
        if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
            if (pendingBindSlot != null
                    || pressAnchorSlot != null
                    || swallowedEditPress
                    || contextHoveredSlot != null
                    || editKeyWasDown) {
                clearTransientUiState();
            }
            return;
        }
        boolean down = isEditKeyDown();
        if (down && !editKeyWasDown) {
            editKeyDownAtMillis = Util.getMillis();
            editModeClickConsumed = false;
        } else if (!down && editKeyWasDown) {
            maybeTapLock(client);
            pendingBindSlot = null;
        }
        editKeyWasDown = down;
    }

    private static void maybeTapLock(Minecraft client) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.enableSlotLocking
                || editModeClickConsumed) {
            return;
        }
        if (Util.getMillis() - editKeyDownAtMillis > TAP_MAX_MILLIS) {
            return;
        }
        if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
            return;
        }
        Slot hovered = contextHoveredSlot;
        if (hovered != null && hovered.container instanceof Inventory) {
            toggleLock(hovered.getContainerSlot());
        }
    }

    // ── Internals ───────────────────────────────────────────────────────────────

    private static boolean ensureReady(boolean sayWhyNot) {
        ProfileSession session = ProfileSession.getInstance();
        if (!HypixelLocationState.isOnSkyblock()) {
            session.ensureOffSkyblockLoaded();
        }
        if (session.isLoaded() && STORE.isLoaded()) {
            return true;
        }
        if (sayWhyNot && STORE.hasLoadFailed()) {
            HudFeedback.showOverlay("skyblock_enhancements.slotlock.not_loaded");
        } else if (sayWhyNot && HypixelLocationState.isOnSkyblock()) {
            HudFeedback.showOverlay("skyblock_enhancements.slotlock.waiting_profile");
        }
        return false;
    }

    static boolean isHotbarSlot(int containerSlot) {
        return containerSlot >= 0 && containerSlot <= 8;
    }

    public static void clearTransientUiState() {
        pendingBindSlot = null;
        pressAnchorSlot = null;
        swallowedEditPress = false;
        contextHoveredSlot = null;
        editKeyWasDown = false;
        editModeClickConsumed = false;
    }
}
