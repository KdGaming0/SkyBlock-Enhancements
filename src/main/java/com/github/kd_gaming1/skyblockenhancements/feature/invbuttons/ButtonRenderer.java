package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Renders Inventory Buttons in every style with cached hover tooltips. */
public final class ButtonRenderer {

    private static final WidgetSprites VANILLA_SPRITES = new WidgetSprites(
            Identifier.withDefaultNamespace("widget/button"),
            Identifier.withDefaultNamespace("widget/button_disabled"),
            Identifier.withDefaultNamespace("widget/button_highlighted"));
    private static final WidgetSprites FLAT_DARK_SPRITES = new WidgetSprites(
            styleSprite("flat_dark/normal"), styleSprite("flat_dark/disabled"), styleSprite("flat_dark/hover"));
    private static final Identifier SLOT_SPRITE =
            Identifier.withDefaultNamespace("container/slot");

    /** Light grey, and colored in code. */
    private static final Identifier COLOR_SPRITE = styleSprite("color/normal");

    private static final int MAX_TOOLTIP_PREVIEW_LEN = 42;
    private static final ClickTrigger[] CLICK_TRIGGERS = ClickTrigger.values();

    private static long cachedTooltipRevision = Long.MIN_VALUE;
    private static final Map<ShortcutButton, List<Component>> TOOLTIP_CACHE = new IdentityHashMap<>();

    // Parallel ItemStack cache keyed on the immutable resolved button list + icon cache generation.
    private static long cachedStacksRevision = Long.MIN_VALUE;
    private static long cachedStacksGeneration = Long.MIN_VALUE;
    private static List<ResolvedButton> cachedStacksButtons;
    private static ItemStack[] cachedStacks;

    // Cached feedback-augmented tooltip to avoid per-frame ArrayList allocation while feedback is active.
    private static List<Component> cachedFeedbackBase;
    private static Component cachedFeedbackLine;
    private static List<Component> cachedFeedbackResult;

    private ButtonRenderer() {}

    static void clearCache() {
        cachedTooltipRevision = Long.MIN_VALUE;
        TOOLTIP_CACHE.clear();
        cachedStacksRevision = Long.MIN_VALUE;
        cachedStacksGeneration = Long.MIN_VALUE;
        cachedStacksButtons = null;
        cachedStacks = null;
        cachedFeedbackBase = null;
        cachedFeedbackLine = null;
        cachedFeedbackResult = null;
    }

    private static Identifier styleSprite(String name) {
        return Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_style/" + name);
    }

    public static void render(
            GuiGraphicsExtractor graphics,
            Font font,
            long storeRevision,
            List<ResolvedButton> buttons,
            int mouseX,
            int mouseY) {
        if (cachedTooltipRevision != storeRevision) {
            TOOLTIP_CACHE.clear();
            cachedTooltipRevision = storeRevision;
            cachedFeedbackBase = null;
            cachedFeedbackLine = null;
            cachedFeedbackResult = null;
        }

        ResolvedButton hovered = ButtonLayout.hitTest(buttons, mouseX, mouseY);
        ItemStack[] stacks = resolveIconStacks(storeRevision, buttons);

        // The game compares each element with all earlier ones in its stratum, so start a new one.
        graphics.nextStratum();
        for (int i = 0, n = buttons.size(); i < n; i++) {
            ResolvedButton button = buttons.get(i);
            drawBackground(graphics, button, button == hovered);
            drawIcon(graphics, button, stacks[i]);
        }

        if (hovered != null) {
            ShortcutButton hoveredBtn = hovered.button();
            List<Component> lines = TOOLTIP_CACHE.get(hoveredBtn);
            if (lines == null) {
                lines = buildTooltip(hoveredBtn, InventoryButtons::resolvePresetDisplayName);
                TOOLTIP_CACHE.put(hoveredBtn, lines);
            }
            Component feedback = InventoryButtons.feedbackFor(hoveredBtn.id());
            if (feedback != null) {
                if (lines != cachedFeedbackBase || feedback != cachedFeedbackLine) {
                    cachedFeedbackBase = lines;
                    cachedFeedbackLine = feedback;
                    cachedFeedbackResult = withFeedbackLine(lines, feedback);
                }
                lines = cachedFeedbackResult;
            }
            if (!lines.isEmpty()) {
                graphics.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
            }
        }
    }

    private static ItemStack[] resolveIconStacks(long storeRevision, List<ResolvedButton> buttons) {
        long generation = ButtonIcons.getCacheGeneration();
        if (cachedStacksButtons == buttons
                && cachedStacksRevision == storeRevision
                && cachedStacksGeneration == generation) {
            return cachedStacks;
        }
        int n = buttons.size();
        ItemStack[] stacks = new ItemStack[n];
        for (int i = 0; i < n; i++) {
            stacks[i] = ButtonIcons.getItemStack(buttons.get(i).button().icon());
        }
        cachedStacksRevision = storeRevision;
        cachedStacksGeneration = generation;
        cachedStacksButtons = buttons;
        cachedStacks = stacks;
        return stacks;
    }

    static void drawBackground(GuiGraphicsExtractor graphics, ResolvedButton resolved, boolean hovered) {
        ShortcutButton button = resolved.button();
        drawBackground(graphics, button.style(), button.color(), resolved.x(), resolved.y(), resolved.width(),
                resolved.height(), hovered, button.isDisabledUnknown());
    }

    static void drawIcon(GuiGraphicsExtractor graphics, ResolvedButton resolved) {
        drawIcon(graphics, resolved, ButtonIcons.getItemStack(resolved.button().icon()));
    }

    private static void drawIcon(GuiGraphicsExtractor graphics, ResolvedButton resolved, ItemStack stack) {
        graphics.item(
                stack,
                resolved.x() + (resolved.width() - 16) / 2,
                resolved.y() + (resolved.height() - 16) / 2);
    }

    /** {@code color} is only used by {@link ButtonStyle#COLOR}. */
    public static void drawBackground(
            GuiGraphicsExtractor graphics,
            ButtonStyle style,
            int color,
            int x,
            int y,
            int w,
            int h,
            boolean hovered,
            boolean disabled) {
        switch (style) {
            case VANILLA -> graphics.blitSprite(
                    GuiPipeline.TEXTURED, VANILLA_SPRITES.get(!disabled, hovered), x, y, w, h);
            case SLOT -> {
                graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, x, y, w, h);
                if (disabled) {
                    graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x88101010);
                } else if (hovered) {
                    graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x55FFFFFF);
                }
            }
            case FLAT_DARK -> graphics.blitSprite(
                    GuiPipeline.TEXTURED, FLAT_DARK_SPRITES.get(!disabled, hovered), x, y, w, h);
            case TRANSPARENT -> {
                if (disabled) {
                    graphics.fill(x, y, x + w, y + h, 0x55101010);
                } else if (hovered) {
                    graphics.fill(x, y, x + w, y + h, 0x3AFFFFFF);
                    graphics.outline(x, y, w, h, 0x77FFFFFF);
                }
            }
            case COLOR -> graphics.blitSprite(
                    GuiPipeline.TEXTURED, COLOR_SPRITE, x, y, w, h, stateColor(color, hovered, disabled));
        }
    }

    /** Lighter while hovered, and see-through while disabled. */
    private static int stateColor(int color, boolean hovered, boolean disabled) {
        if (disabled) {
            return 0x66000000 | color;
        }
        return 0xFF000000 | (hovered ? ColorUtil.lighten(color, 0.3f) : color);
    }

    private static List<Component> withFeedbackLine(List<Component> base, Component feedback) {
        List<Component> out = new ArrayList<>(base.size() + 1);
        if (!base.isEmpty()) {
            out.add(base.getFirst());
            out.add(feedback);
            for (int i = 1; i < base.size(); i++) {
                out.add(base.get(i));
            }
        } else {
            out.add(feedback);
        }
        return out;
    }

    /**
     * {@code presetName} turns a preset id into its name, which may only exist in the editor so far, or
     * into null if there is no such preset.
     */
    static List<Component> buildTooltip(ShortcutButton button, UnaryOperator<String> presetName) {
        List<Component> lines = new ArrayList<>(button.actions().size() + 1);
        if (!button.label().isBlank()) {
            lines.add(Component.literal(button.label()).withStyle(ChatFormatting.WHITE));
        }
        if (button.isDisabledUnknown()) {
            lines.add(problem("unsupported"));
            return List.copyOf(lines);
        }

        Map<ClickTrigger, ButtonAction> actions = button.actions();
        boolean singleLeftOnly = actions.size() == 1 && actions.containsKey(ClickTrigger.LEFT);

        for (ClickTrigger trigger : CLICK_TRIGGERS) {
            ButtonAction action = actions.get(trigger);
            if (action == null) {
                continue;
            }
            Component summary = describeAction(action, presetName);
            if (summary == null) {
                continue;
            }
            if (singleLeftOnly) {
                lines.add(summary);
            } else {
                Component prefix = Component.translatable(triggerKey(trigger))
                        .withStyle(ChatFormatting.DARK_GRAY);
                lines.add(Component.empty()
                        .append(prefix)
                        .append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(summary));
            }
        }
        return List.copyOf(lines);
    }

    /** Why the button cannot do something. */
    static Component problem(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.tooltip." + key, args)
                .withStyle(ChatFormatting.RED);
    }

    private static Component describeAction(ButtonAction action, UnaryOperator<String> presetName) {
        return switch (action) {
            case RunCommand(var cmd) -> cmd.isBlank()
                    ? null
                    : Component.literal(truncate(cmd)).withStyle(ChatFormatting.GRAY);
            case CopyText(var text) -> text.isBlank()
                    ? null
                    : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.copy", truncate(text))
                            .withStyle(ChatFormatting.GRAY);
            case OpenUrl(var url) -> url.isBlank()
                    ? null
                    : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.url", truncate(url))
                            .withStyle(ChatFormatting.AQUA);
            case SwitchPreset(var presetId) -> {
                String name = presetName.apply(presetId);
                yield name == null
                        ? problem("missing_preset")
                        : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.preset", name)
                                .withStyle(ChatFormatting.GOLD);
            }
            case OpenScreen(var target) -> {
                Component name = ButtonScreens.label(target);
                yield name == null
                        ? problem("missing_screen", target)
                        : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.screen", name)
                                .withStyle(ChatFormatting.YELLOW);
            }
            case ToggleSetting(var id) -> {
                ButtonSettings.Setting setting = ButtonSettings.find(id);
                yield setting == null
                        ? problem("missing_setting", id)
                        : Component.translatable(
                                        "skyblock_enhancements.invbuttons.tooltip.action.toggle", setting.name())
                                .withStyle(ChatFormatting.GREEN);
            }
            case UnknownAction _ -> problem("unsupported");
        };
    }

    private static String triggerKey(ClickTrigger trigger) {
        return "skyblock_enhancements.invbuttons.tooltip.trigger." + trigger.name().toLowerCase(Locale.ROOT);
    }

    private static String truncate(String value) {
        if (value.length() <= MAX_TOOLTIP_PREVIEW_LEN) {
            return value;
        }
        return value.substring(0, MAX_TOOLTIP_PREVIEW_LEN - 1) + "…";
    }
}
