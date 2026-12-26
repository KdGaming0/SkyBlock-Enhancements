package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Immutable data model for Inventory Buttons. See {@link ButtonJson} for the saved format. */
public final class ButtonModel {

    public static final int CURRENT_SCHEMA_VERSION = 1;
    static final String BUTTON_ID_PREFIX = "btn_";
    static final String PRESET_ID_PREFIX = "preset_";

    public static final int DEFAULT_BUTTON_SIZE = 20;
    public static final int MIN_BUTTON_SIZE = 16;
    public static final int MAX_BUTTON_SIZE = 32;
    public static final int DEFAULT_BUTTON_COLOR = 0x4C6FA5;

    private ButtonModel() {}

    public enum Anchor {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT
    }

    public enum DockEdge {
        TOP,
        BOTTOM,
        LEFT,
        RIGHT
    }

    public enum ButtonStyle {
        VANILLA,
        SLOT,
        FLAT_DARK,
        TRANSPARENT,
        /** A background in the button's own color. */
        COLOR
    }

    public enum ScreenScope {
        ALL_CONTAINERS,
        PLAYER_INVENTORY_ONLY
    }

    public enum ClickTrigger {
        LEFT,
        RIGHT,
        SHIFT_LEFT,
        SHIFT_RIGHT,
        MIDDLE
    }

    // ── Placement ──────────────────────────────────────────────────────────────

    public sealed interface Placement permits Anchored, Docked {}

    /** {@code cornerPicked} is true once the user chose the corner, which dragging then leaves alone. */
    public record Anchored(Anchor anchor, int offsetX, int offsetY, boolean cornerPicked) implements Placement {

        public Anchored(Anchor anchor, int offsetX, int offsetY) {
            this(anchor, offsetX, offsetY, false);
        }

        public Anchored withOffset(int offsetX, int offsetY) {
            return new Anchored(anchor, offsetX, offsetY, cornerPicked);
        }

        public Anchored {
            anchor = anchor != null ? anchor : Anchor.TOP_LEFT;
        }
    }

    public record Docked(DockEdge edge, int group, int order, int offsetX, int offsetY) implements Placement {
        public Docked {
            edge = edge != null ? edge : DockEdge.TOP;
        }
    }

    // ── Icons ──────────────────────────────────────────────────────────────────

    public sealed interface IconSpec permits VanillaIcon, SkyblockIcon, SkullIcon, CustomImageIcon, UnknownIcon {}

    public record VanillaIcon(String itemId, boolean glint, Integer dyeColor) implements IconSpec {
        public VanillaIcon {
            itemId = (itemId == null || itemId.isBlank()) ? "minecraft:stone" : itemId;
        }

        public VanillaIcon(String itemId) {
            this(itemId, false, null);
        }
    }

    public record SkyblockIcon(
            String skyblockId,
            String itemId,
            String itemModel,
            Integer customModelData,
            String skullTexture,
            Integer dyeColor,
            boolean glint) implements IconSpec {
        public SkyblockIcon {
            skyblockId = skyblockId != null ? skyblockId : "";
            itemId = (itemId == null || itemId.isBlank()) ? "minecraft:stone" : itemId;
        }
    }

    public record SkullIcon(String textureBase64) implements IconSpec {
        public SkullIcon {
            textureBase64 = textureBase64 != null ? textureBase64 : "";
        }
    }

    public record CustomImageIcon(String fileName) implements IconSpec {
        public CustomImageIcon {
            fileName = fileName != null ? fileName : "";
        }
    }

    public record UnknownIcon(String type, JsonObject raw) implements IconSpec {
        public UnknownIcon {
            type = type != null ? type : "unknown";
            raw = raw != null ? raw.deepCopy() : new JsonObject();
            if (!raw.has("type")) {
                raw.addProperty("type", type);
            }
        }

        @Override
        public JsonObject raw() {
            return raw.deepCopy();
        }
    }

    static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8);
    }

    // ── Actions ────────────────────────────────────────────────────────────────

    public sealed interface ButtonAction
            permits RunCommand, CopyText, OpenUrl, SwitchPreset, OpenScreen, ToggleSetting, UnknownAction {

        default boolean isSupported() {
            return true;
        }
    }

    public record RunCommand(String command) implements ButtonAction {
        public RunCommand {
            command = command != null ? command : "";
        }
    }

    public record CopyText(String text) implements ButtonAction {
        public CopyText {
            text = text != null ? text : "";
        }
    }

    public record OpenUrl(String url) implements ButtonAction {
        public OpenUrl {
            url = url != null ? url : "";
        }
    }

    public record SwitchPreset(String presetId) implements ButtonAction {
        public SwitchPreset {
            presetId = presetId != null ? presetId : "";
        }
    }

    public record OpenScreen(String target) implements ButtonAction {
        public OpenScreen {
            target = target != null ? target : "";
        }
    }

    public record ToggleSetting(String setting) implements ButtonAction {
        public ToggleSetting {
            setting = setting != null ? setting : "";
        }
    }

    public record UnknownAction(String type, JsonObject raw) implements ButtonAction {
        public UnknownAction {
            type = type != null ? type : "unknown";
            raw = raw != null ? raw.deepCopy() : new JsonObject();
            if (!raw.has("type")) {
                raw.addProperty("type", type);
            }
        }

        @Override
        public JsonObject raw() {
            return raw.deepCopy();
        }

        @Override
        public boolean isSupported() {
            return false;
        }
    }

    // ── Button / Preset / Store ────────────────────────────────────────────────

    public record ShortcutButton(
            String id,
            String label,
            Placement placement,
            int size,
            IconSpec icon,
            ButtonStyle style,
            ScreenScope scope,
            String titleFilter,
            Map<ClickTrigger, ButtonAction> actions,
            int color) {

        public ShortcutButton {
            id = (id == null || id.isBlank()) ? "button" : id;
            label = label != null ? label : "";
            placement = placement != null ? placement : new Anchored(Anchor.TOP_LEFT, 0, -24);
            size = clampSize(size);
            icon = icon != null ? icon : new VanillaIcon("minecraft:stone");
            style = style != null ? style : ButtonStyle.VANILLA;
            color &= 0xFFFFFF;
            scope = scope != null ? scope : ScreenScope.ALL_CONTAINERS;
            if (actions == null || actions.isEmpty()) {
                actions = Map.of();
            } else {
                EnumMap<ClickTrigger, ButtonAction> copy = new EnumMap<>(ClickTrigger.class);
                for (Map.Entry<ClickTrigger, ButtonAction> entry : actions.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        copy.put(entry.getKey(), entry.getValue());
                    }
                }
                actions = Collections.unmodifiableMap(copy);
            }
        }

        public ShortcutButton(
                String id,
                String label,
                Placement placement,
                int size,
                IconSpec icon,
                ButtonStyle style,
                ScreenScope scope,
                String titleFilter,
                Map<ClickTrigger, ButtonAction> actions) {
            this(id, label, placement, size, icon, style, scope, titleFilter, actions, DEFAULT_BUTTON_COLOR);
        }

        public static int clampSize(int size) {
            return size <= 0 ? DEFAULT_BUTTON_SIZE : Math.clamp(size, MIN_BUTTON_SIZE, MAX_BUTTON_SIZE);
        }

        public ButtonAction actionFor(ClickTrigger trigger) {
            return trigger != null ? actions.get(trigger) : null;
        }

        public boolean isDisabledUnknown() {
            if (actions.isEmpty()) {
                return false;
            }
            for (ButtonAction action : actions.values()) {
                if (action.isSupported()) {
                    return false;
                }
            }
            return true;
        }

        public ShortcutButton withId(String id) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withLabel(String label) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withPlacement(Placement placement) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withSize(int size) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withIcon(IconSpec icon) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withStyle(ButtonStyle style) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        /** The background color for {@link ButtonStyle#COLOR}, as {@code 0xRRGGBB}. */
        public ShortcutButton withColor(int color) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        public ShortcutButton withScope(ScreenScope scope) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, actions, color);
        }

        /** Binds {@code action} to {@code trigger}, or clears the binding when {@code action} is null. */
        public ShortcutButton withAction(ClickTrigger trigger, ButtonAction action) {
            EnumMap<ClickTrigger, ButtonAction> updated = new EnumMap<>(ClickTrigger.class);
            updated.putAll(actions);
            if (action == null) {
                updated.remove(trigger);
            } else {
                updated.put(trigger, action);
            }
            return new ShortcutButton(id, label, placement, size, icon, style, scope, titleFilter, updated, color);
        }
    }

    /** New buttons use the default style and size, and so do all others that have no look of their own. */
    public record Preset(
            String id,
            String name,
            List<String> areas,
            List<ShortcutButton> buttons,
            ButtonStyle defaultStyle,
            int defaultSize,
            int defaultColor) {

        public Preset {
            id = (id == null || id.isBlank()) ? "default" : id;
            name = (name == null || name.isBlank()) ? id : name;
            areas = areas == null ? List.of() : List.copyOf(areas);
            buttons = buttons == null ? List.of() : List.copyOf(buttons);
            defaultStyle = defaultStyle != null ? defaultStyle : ButtonStyle.VANILLA;
            defaultSize = ShortcutButton.clampSize(defaultSize);
            defaultColor &= 0xFFFFFF;
        }

        /** Takes the most common style and size of {@code buttons} as the defaults. */
        public Preset(String id, String name, List<String> areas, List<ShortcutButton> buttons) {
            this(
                    id,
                    name,
                    areas,
                    buttons,
                    mostCommon(buttons, ShortcutButton::style, ButtonStyle.VANILLA),
                    mostCommon(buttons, ShortcutButton::size, DEFAULT_BUTTON_SIZE),
                    DEFAULT_BUTTON_COLOR);
        }

        private static <T> T mostCommon(
                List<ShortcutButton> buttons, Function<ShortcutButton, T> property, T fallback) {
            Map<T, Integer> counts = new LinkedHashMap<>();
            for (ShortcutButton button : buttons == null ? List.<ShortcutButton>of() : buttons) {
                counts.merge(property.apply(button), 1, Integer::sum);
            }
            T best = fallback;
            int bestCount = 0;
            for (Map.Entry<T, Integer> entry : counts.entrySet()) {
                if (entry.getValue() > bestCount) {
                    best = entry.getKey();
                    bestCount = entry.getValue();
                }
            }
            return best;
        }

        /** Whether a button has its own style, size or color instead of the default one. */
        public boolean isCustom(ShortcutButton button) {
            return button.style() != defaultStyle
                    || button.size() != defaultSize
                    || (button.style() == ButtonStyle.COLOR && button.color() != defaultColor);
        }

        public ShortcutButton findButton(String buttonId) {
            for (ShortcutButton button : buttons) {
                if (button.id().equals(buttonId)) {
                    return button;
                }
            }
            return null;
        }

        Preset withId(String id) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor);
        }

        public Preset withName(String name) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor);
        }

        public Preset withButtons(List<ShortcutButton> buttons) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultStyle(ButtonStyle style) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> button.style() == defaultStyle ? button.withStyle(style) : button)
                    .toList();
            return new Preset(id, name, areas, updated, style, defaultSize, defaultColor);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultColor(int color) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> button.color() == defaultColor ? button.withColor(color) : button)
                    .toList();
            return new Preset(id, name, areas, updated, defaultStyle, defaultSize, color);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultSize(int size) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> button.size() == defaultSize ? button.withSize(size) : button)
                    .toList();
            return new Preset(id, name, areas, updated, defaultStyle, size, defaultColor);
        }
    }

    public record StoreData(
            int schemaVersion,
            String activePresetId,
            boolean autoSwitchPresets,
            List<Preset> presets) {

        public StoreData {
            schemaVersion = schemaVersion > 0 ? schemaVersion : CURRENT_SCHEMA_VERSION;
            presets = presets == null ? List.of() : List.copyOf(presets);
            if (activePresetId == null || activePresetId.isBlank()) {
                activePresetId = presets.isEmpty() ? "" : presets.getFirst().id();
            }
        }

        public Preset activePreset() {
            if (presets.isEmpty()) {
                return null;
            }
            for (Preset preset : presets) {
                if (Objects.equals(preset.id(), activePresetId)) {
                    return preset;
                }
            }
            return presets.getFirst();
        }

        public StoreData withActivePreset(String presetId) {
            return withPresets(presetId, presets);
        }

        public StoreData withPresets(String activePresetId, List<Preset> presets) {
            return new StoreData(schemaVersion, activePresetId, autoSwitchPresets, presets);
        }

        /** Returns a copy with {@code transform} applied to the active preset only. */
        public StoreData mapActivePreset(UnaryOperator<Preset> transform) {
            Preset active = activePreset();
            if (active == null) {
                return this;
            }
            return withPresets(
                    activePresetId, presets.stream().map(p -> p == active ? transform.apply(p) : p).toList());
        }
    }
}
