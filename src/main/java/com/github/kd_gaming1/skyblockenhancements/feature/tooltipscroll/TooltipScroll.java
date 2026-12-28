package com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.mixin.tooltipscroll.ClientTextTooltipAccessor;
import com.github.kd_gaming1.skyblockenhancements.mixin.tooltipscroll.HoveredSlotAccessor;
import com.github.kd_gaming1.skyblockenhancements.util.KeybindCategories;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?}
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.inventory.Slot;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.lwjgl.sdl.SDLMouse;

/**
 * Smooth, soft-clamped tooltip scrolling with a rebindable priority keybind and configurable
 * horizontal scroll modifier.
 */
public final class TooltipScroll {

    private static final TooltipScrollController CONTROLLER = new TooltipScrollController();
    private static final Vector2i ANCHORED_POS = new Vector2i();
    private static final Identifier SCROLL_PHASE =
            Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "tooltip_scroll");

    private static KeyMapping priorityKey;

    private TooltipScroll() {}

    public static void init() {
        priorityKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.skyblock_enhancements.tooltip_scroll_priority",
                InputConstants.KEY_LALT,
                KeybindCategories.GENERAL));

        // Always registered: an inventory button can turn the feature on while the screen is open.
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ScreenEvents.beforeExtract(screen).register(TooltipScroll::onBeforeExtract);
            ScreenEvents.remove(screen).register(TooltipScroll::onScreenRemove);

            ScreenMouseEvents.allowMouseScroll(screen).register(TooltipScroll::allowScreenScroll);

            // Runs before other mods' listeners, so "consumed" only means the screen used the scroll.
            // Some mods (Devonian) report every scroll as consumed.
            Event<ScreenMouseEvents.AfterMouseScroll> afterScroll = ScreenMouseEvents.afterMouseScroll(screen);
            afterScroll.addPhaseOrdering(SCROLL_PHASE, Event.DEFAULT_PHASE);
            afterScroll.register(SCROLL_PHASE, TooltipScroll::afterScreenScroll);
        });
        // Fabric can fire this on the network thread, while the render thread uses the caches.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(TooltipScroll::reset));
    }

    //? if >=26.4 {
    private static void onBeforeExtract(Screen currentScreen, GuiGraphicsExtractor graphics) {
        CONTROLLER.beginFrame();
    }
    //?} else {
    /*private static void onBeforeExtract(
            Screen currentScreen,
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float tickProgress) {
        CONTROLLER.beginFrame();
    }*/
    //?}

    private static void onScreenRemove(Screen currentScreen) {
        CONTROLLER.resetAll();
    }

    /** Resets all transient scroll offsets and tracking state. */
    public static void reset() {
        CONTROLLER.resetAll();
    }

    private static boolean isEnabled() {
        return SkyblockEnhancementsConfig.modEnabled && SkyblockEnhancementsConfig.enableTooltipScroll;
    }

    public static void onTooltipHead(
            List<ClientTooltipComponent> components, int mouseX, int mouseY) {
        if (!isEnabled() || components.isEmpty()) {
            return;
        }
        Screen screen = Minecraft.getInstance().gui.screen();
        CONTROLLER.trackTooltip(
                screen, getHoveredSlotIndex(screen), extractFirstLineSequence(components), mouseX, mouseY);
    }

    public static Vector2ic adjustPositionAndUpdate(
            Vector2ic basePos,
            int screenWidth,
            int screenHeight,
            int tooltipWidth,
            int tooltipHeight) {
        if (!isEnabled()) {
            return basePos;
        }

        if (SkyblockEnhancementsConfig.anchorTooltipToTop
                && basePos.y() < TooltipScrollController.SCREEN_MARGIN) {
            basePos = ANCHORED_POS.set(basePos.x(), TooltipScrollController.SCREEN_MARGIN);
        }

        CONTROLLER.updateLayout(
                screenWidth,
                screenHeight,
                basePos.x(),
                basePos.y(),
                tooltipWidth,
                tooltipHeight,
                SkyblockEnhancementsConfig.smoothTooltipScroll);
        return basePos;
    }

    public static void applyScrollOffset(Matrix3x2fStack pose) {
        if (!isEnabled()) {
            return;
        }
        float xOffset = CONTROLLER.getXOffset();
        float yOffset = CONTROLLER.getYOffset();
        if (xOffset != 0f || yOffset != 0f) {
            pose.translate(xOffset, yOffset);
        }
    }

    // ── Mouse scroll routing ──────────────────────────────────────────────────

    private static boolean allowScreenScroll(
            Screen screen,
            double mouseX,
            double mouseY,
            double horizontalAmount,
            double verticalAmount) {
        if (canHandleScroll(screen, mouseX, mouseY, horizontalAmount, verticalAmount)
                && isPriorityKeyDown()) {
            applyScroll(horizontalAmount, verticalAmount);
            return false;
        }
        return true;
    }

    private static boolean afterScreenScroll(
            Screen screen,
            double mouseX,
            double mouseY,
            double horizontalAmount,
            double verticalAmount,
            boolean consumed) {
        if (!consumed && canHandleScroll(screen, mouseX, mouseY, horizontalAmount, verticalAmount)) {
            applyScroll(horizontalAmount, verticalAmount);
            return true;
        }
        return false;
    }

    private static boolean canHandleScroll(
            Screen screen,
            double mouseX,
            double mouseY,
            double horizontalAmount,
            double verticalAmount) {
        if (!isEnabled()) {
            return false;
        }
        boolean hasInput = verticalAmount != 0.0
                || (horizontalScrollMode() != HorizontalScrollMode.OFF && horizontalAmount != 0.0);
        return hasInput
                && CONTROLLER.isTooltipActive(screen, getHoveredSlotIndex(screen), mouseX, mouseY);
    }

    private static void applyScroll(double horizontalAmount, double verticalAmount) {
        double step = (SkyblockEnhancementsConfig.invertTooltipScroll ? -1.0 : 1.0)
                * SkyblockEnhancementsConfig.tooltipScrollSpeed;
        HorizontalScrollMode mode = horizontalScrollMode();

        if (mode != HorizontalScrollMode.OFF && horizontalAmount != 0.0) {
            CONTROLLER.scrollX(horizontalAmount * step);
        }
        if (verticalAmount != 0.0) {
            if (isHorizontalModifierDown(mode)) {
                CONTROLLER.scrollX(verticalAmount * step);
            } else {
                CONTROLLER.scrollY(verticalAmount * step);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static HorizontalScrollMode horizontalScrollMode() {
        return SkyblockEnhancementsConfig.tooltipHorizontalScrollMode != null
                ? SkyblockEnhancementsConfig.tooltipHorizontalScrollMode
                : HorizontalScrollMode.CTRL;
    }

    private static boolean isHorizontalModifierDown(HorizontalScrollMode mode) {
        return switch (mode) {
            case CTRL -> InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                    || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
            case SHIFT -> InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                    || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
            case NATIVE_ONLY, OFF -> false;
        };
    }

    private static FormattedCharSequence extractFirstLineSequence(List<ClientTooltipComponent> components) {
        if (!(components.getFirst() instanceof ClientTextTooltip textComp)) {
            return null;
        }
        return ((ClientTextTooltipAccessor) textComp).skyblockenhancements$getText();
    }

    private static int getHoveredSlotIndex(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            return -1;
        }
        //? if >=26.4 {
        SlotWidget widget = ((HoveredSlotAccessor) container).skyblockenhancements$getHoveredSlotWidget();
        Slot slot = widget != null ? widget.slot() : null;
        //?} else {
        /*Slot slot = ((HoveredSlotAccessor) container).skyblockenhancements$getHoveredSlot();*/
        //?}
        return slot != null ? slot.index : -1;
    }

    private static boolean isPriorityKeyDown() {
        if (priorityKey == null) {
            return false;
        }
        InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(priorityKey);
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
}
