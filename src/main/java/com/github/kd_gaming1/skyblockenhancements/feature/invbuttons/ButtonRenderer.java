package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ButtonIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchSlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayoutList;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.util.ColorUtil;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.github.kdgaming0.enhancedui.UiGraphic;
import com.github.kdgaming0.enhancedui.UiTheme;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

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

    /** Left free beside the icon in total, as in a button of the default size. */
    private static final int ICON_MARGIN = ButtonModel.DEFAULT_BUTTON_SIZE - UiTheme.ICON_SIZE;
    private static final int MAX_TOOLTIP_PREVIEW_LEN = 42;
    private static final ClickTrigger[] CLICK_TRIGGERS = ClickTrigger.values();

    private static long cachedTooltipRevision = Long.MIN_VALUE;
    private static final Map<ShortcutButton, CachedTooltip> TOOLTIP_CACHE = new IdentityHashMap<>();

    /** {@code toggleStates} is what {@link #toggleStates} was for it. */
    private record CachedTooltip(List<Component> lines, int toggleStates) {}

    // Parallel icon cache keyed on the immutable resolved button list + icon cache generation.
    private static long cachedIconsRevision = Long.MIN_VALUE;
    private static long cachedIconsGeneration = Long.MIN_VALUE;
    private static List<ResolvedButton> cachedIconsButtons;
    private static UiGraphic[] cachedIcons;

    // Cached feedback-augmented tooltip to avoid per-frame ArrayList allocation while feedback is active.
    private static List<Component> cachedFeedbackBase;
    private static Component cachedFeedbackLine;
    private static List<Component> cachedFeedbackResult;

    private ButtonRenderer() {}

    static void clearCache() {
        cachedTooltipRevision = Long.MIN_VALUE;
        TOOLTIP_CACHE.clear();
        cachedIconsRevision = Long.MIN_VALUE;
        cachedIconsGeneration = Long.MIN_VALUE;
        cachedIconsButtons = null;
        cachedIcons = null;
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
        UiGraphic[] icons = resolveIcons(storeRevision, buttons);

        // The game compares each element with all earlier ones in its stratum, so start a new one.
        graphics.nextStratum();
        for (int i = 0, n = buttons.size(); i < n; i++) {
            ResolvedButton button = buttons.get(i);
            drawBackground(graphics, button, button == hovered);
            drawIcon(graphics, button, icons[i]);
            if (switchesToActiveLayout(button.button())) {
                drawActiveLine(graphics, button);
            }
        }

        if (hovered != null) {
            ShortcutButton hoveredBtn = hovered.button();
            int toggleStates = toggleStates(hoveredBtn);
            CachedTooltip tooltip = TOOLTIP_CACHE.get(hoveredBtn);
            if (tooltip == null || tooltip.toggleStates() != toggleStates) {
                tooltip = new CachedTooltip(
                        buildShortTooltip(hoveredBtn, InventoryButtons::resolvePresetDisplayName), toggleStates);
                TOOLTIP_CACHE.put(hoveredBtn, tooltip);
            }
            List<Component> lines = tooltip.lines();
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

    /** Only for the left click, or a button with a layout for every click would always be marked. */
    private static boolean switchesToActiveLayout(ShortcutButton button) {
        return button.actionFor(ClickTrigger.LEFT) instanceof SwitchSlotLayout(var layoutId)
                && layoutId.equals(SlotManager.activeLayoutId());
    }

    private static void drawActiveLine(GuiGraphicsExtractor graphics, ResolvedButton button) {
        int inset = button.width() / 4;
        int bottom = button.y() + button.height() - 2;
        graphics.fill(
                button.x() + inset, bottom - 1, button.x() + button.width() - inset, bottom, UiTheme.ON_DARK.accent());
    }

    private static UiGraphic[] resolveIcons(long storeRevision, List<ResolvedButton> buttons) {
        long generation = ButtonIcons.getCacheGeneration();
        if (cachedIconsButtons == buttons
                && cachedIconsRevision == storeRevision
                && cachedIconsGeneration == generation) {
            return cachedIcons;
        }
        int n = buttons.size();
        UiGraphic[] icons = new UiGraphic[n];
        for (int i = 0; i < n; i++) {
            icons[i] = ButtonIcons.graphic(buttons.get(i).button().icon());
        }
        cachedIconsRevision = storeRevision;
        cachedIconsGeneration = generation;
        cachedIconsButtons = buttons;
        cachedIcons = icons;
        return icons;
    }

    public static void drawBackground(GuiGraphicsExtractor graphics, ResolvedButton resolved, boolean hovered) {
        ShortcutButton button = resolved.button();
        drawBackground(graphics, button.style(), button.color(), resolved.x(), resolved.y(), resolved.width(),
                resolved.height(), hovered, button.isDisabledUnknown());
    }

    static void drawIcon(GuiGraphicsExtractor graphics, ResolvedButton resolved) {
        drawIcon(graphics, resolved, ButtonIcons.graphic(resolved.button().icon()));
    }

    public static void drawIcon(GuiGraphicsExtractor graphics, ResolvedButton resolved, UiGraphic icon) {
        int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        float scale = iconScale(Math.min(resolved.width(), resolved.height()), guiScale);
        if (scale == 1) {
            icon.draw(
                    graphics,
                    resolved.x() + (resolved.width() - UiTheme.ICON_SIZE) / 2,
                    resolved.y() + (resolved.height() - UiTheme.ICON_SIZE) / 2);
            return;
        }
        float size = UiTheme.ICON_SIZE * scale;
        graphics.pose().pushMatrix();
        graphics.pose().translate(
                resolved.x() + centered(resolved.width(), size, guiScale),
                resolved.y() + centered(resolved.height(), size, guiScale));
        graphics.pose().scale(scale, scale);
        icon.draw(graphics, 0, 0);
        graphics.pose().popMatrix();
    }

    /**
     * How much larger than usual the icon of a button this large is. The pixels of an icon stay equally large,
     * since they get a whole number of the screen's pixels. So how well it fills the button depends on
     * {@code guiScale}.
     */
    public static float iconScale(int buttonSize, int guiScale) {
        int screenPixels = (buttonSize - ICON_MARGIN) * guiScale / UiTheme.ICON_SIZE;
        return Math.max(guiScale, screenPixels) / (float) guiScale;
    }

    /** Starts at a whole pixel of the screen too. */
    private static float centered(int space, float size, int guiScale) {
        return (float) Math.floor((space - size) / 2 * guiScale) / guiScale;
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

    /** Only the name of the button if that says enough, or otherwise the same as {@link #buildTooltip}. */
    static List<Component> buildShortTooltip(ShortcutButton button, UnaryOperator<String> presetName) {
        boolean nameSaysEnough = !button.label().isBlank()
                && button.actions().keySet().equals(Set.of(ClickTrigger.LEFT))
                && canLeaveOut(button.actionFor(ClickTrigger.LEFT), presetName);
        return nameSaysEnough ? List.of(nameLine(button)) : buildTooltip(button, presetName);
    }

    /** False if the line for the action shows a state or a problem. */
    private static boolean canLeaveOut(ButtonAction action, UnaryOperator<String> presetName) {
        return switch (action) {
            case RunCommand _, CopyText _, OpenUrl _ -> true;
            case SwitchPreset(var presetId) -> presetName.apply(presetId) != null;
            case OpenScreen(var target) -> ButtonScreens.label(target) != null;
            case SwitchSlotLayout _, ToggleSetting _, UnknownAction _ -> false;
        };
    }

    private static Component nameLine(ShortcutButton button) {
        return Component.literal(button.label()).withStyle(ChatFormatting.WHITE);
    }

    /**
     * {@code presetName} turns a preset id into its name, which may only exist in the editor so far, or
     * into null if there is no such preset.
     */
    public static List<Component> buildTooltip(ShortcutButton button, UnaryOperator<String> presetName) {
        List<Component> lines = new ArrayList<>(button.actions().size() + 1);
        if (!button.label().isBlank()) {
            lines.add(nameLine(button));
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
            Component summary = describeAction(action, presetName, ButtonRenderer::truncate);
            if (summary == null) {
                continue;
            }
            if (action instanceof ToggleSetting(var id)) {
                summary = withState(summary, ButtonSettings.find(id));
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
        if (actions.values().stream().anyMatch(SwitchSlotLayout.class::isInstance)) {
            String active = SlotManager.layoutName(SlotManager.activeLayoutId());
            if (active != null) {
                lines.add(Component.translatable("skyblock_enhancements.invbuttons.tooltip.slot_layout_now", active)
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return List.copyOf(lines);
    }

    private static Component withState(Component summary, ButtonSettings.Setting setting) {
        if (setting == null) {
            return summary;
        }
        Component state = setting.isOn()
                ? CommonComponents.OPTION_ON.copy().withStyle(ChatFormatting.GREEN)
                : CommonComponents.OPTION_OFF.copy().withStyle(ChatFormatting.RED);
        return Component.translatable("skyblock_enhancements.invbuttons.tooltip.state", summary, state)
                .withStyle(ChatFormatting.GRAY);
    }

    /** Changes when a setting or slot layout that the button switches does, which other screens can do too. */
    private static int toggleStates(ShortcutButton button) {
        int states = 0;
        for (ButtonAction action : button.actions().values()) {
            if (action instanceof ToggleSetting(var id)) {
                ButtonSettings.Setting setting = ButtonSettings.find(id);
                states = states * 3 + (setting == null ? 0 : setting.isOn() ? 1 : 2);
            } else if (action instanceof SwitchSlotLayout) {
                states = states * 31 + SlotManager.layoutRevision();
            }
        }
        return states;
    }

    /** What the button does, in full and without colors. Actions that are not filled in are left out. */
    public static List<Component> describeActions(ShortcutButton button, UnaryOperator<String> presetName) {
        boolean leftOnly = button.actions().keySet().equals(Set.of(ClickTrigger.LEFT));
        List<Component> lines = new ArrayList<>();
        button.actions().forEach((trigger, action) -> {
            Component summary = describeAction(action, presetName, UnaryOperator.identity());
            if (summary != null) {
                String prefix = leftOnly ? "" : Component.translatable(triggerKey(trigger)).getString() + ": ";
                lines.add(Component.literal(prefix + summary.getString()));
            }
        });
        return lines;
    }

    /** The label on one short line, so that a shared one cannot push the actions out of a tooltip. */
    public static String shortLabel(ShortcutButton button) {
        return shorten(button.label());
    }

    /** Any text from a share code on one short line. */
    public static String shorten(String text) {
        return truncate(TextUtil.toReadable(text).replace('\n', ' ').strip());
    }

    /** Why the button cannot do something. */
    public static Component problem(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.invbuttons.tooltip." + key, args)
                .withStyle(ChatFormatting.RED);
    }

    private static Component describeAction(
            ButtonAction action, UnaryOperator<String> presetName, UnaryOperator<String> shorten) {
        return switch (action) {
            case RunCommand(var command) -> {
                String cmd = ButtonActions.toReadableCommand(command);
                yield cmd.isEmpty() ? null : Component.literal(shorten.apply(cmd)).withStyle(ChatFormatting.GRAY);
            }
            case CopyText(var text) -> text.isBlank()
                    ? null
                    : Component.translatable(
                                    "skyblock_enhancements.invbuttons.tooltip.action.copy",
                                    shorten.apply(TextUtil.toReadable(text)))
                            .withStyle(ChatFormatting.GRAY);
            case OpenUrl(var url) -> url.isBlank()
                    ? null
                    : Component.translatable(
                                    "skyblock_enhancements.invbuttons.tooltip.action.url",
                                    shorten.apply(TextUtil.toReadable(url)))
                            .withStyle(ChatFormatting.AQUA);
            case SwitchPreset(var presetId) -> {
                String name = presetName.apply(presetId);
                yield name == null
                        ? problem("missing_preset")
                        : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.preset", name)
                                .withStyle(ChatFormatting.GOLD);
            }
            case SwitchSlotLayout(var layoutId) -> {
                if (SlotLayoutList.NEXT.equals(layoutId)) {
                    yield Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.next_slot_layout")
                            .withStyle(ChatFormatting.GOLD);
                }
                String name = SlotManager.layoutName(layoutId);
                yield name == null
                        ? problem("missing_slot_layout")
                        : Component.translatable("skyblock_enhancements.invbuttons.tooltip.action.slot_layout", name)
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
