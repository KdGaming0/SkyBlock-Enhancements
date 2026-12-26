package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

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
        PLAYER_INVENTORY_ONLY,
        ONLY_IN,
        NOT_IN;

        public boolean usesMenus() {
            return this == ONLY_IN || this == NOT_IN;
        }
    }

    public enum ClickTrigger {
        LEFT,
        RIGHT,
        SHIFT_LEFT,
        SHIFT_RIGHT,
        MIDDLE
    }

    // ── Menus ──────────────────────────────────────────────────────────────────

    /**
     * Matches menus with {@code text} anywhere in their title, with or without its page number and ignoring
     * case, or as a regular expression.
     */
    public record MenuTitle(String text, boolean regex) {

        private static final Pattern PAGE = Pattern.compile("\\s*\\(\\d+/\\d+\\)\\s*");

        public MenuTitle {
            text = text != null ? text.trim() : "";
        }

        public static MenuTitle containing(String text) {
            return new MenuTitle(text, false);
        }

        /** A title without its page number, so that it matches every page. */
        public static String withoutPage(String title) {
            return PAGE.matcher(title).replaceAll(" ").trim();
        }

        /** False for a regular expression with a mistake in it, which matches nothing. */
        public boolean isValid() {
            return !text.isEmpty() && (!regex || compile() != null);
        }

        public boolean matches(String title) {
            if (text.isEmpty()) {
                return false;
            }
            if (!regex) {
                return containsText(title) || containsText(withoutPage(title));
            }
            Pattern pattern = compile();
            return pattern != null && pattern.matcher(title).find();
        }

        private boolean containsText(String title) {
            return title.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT));
        }

        private Pattern compile() {
            try {
                return Pattern.compile(text, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
            } catch (PatternSyntaxException e) {
                return null;
            }
        }
    }

    /** Which menus a button is shown in. {@code menus} is only used by some scopes, and empty for the others. */
    public record ShowIn(ScreenScope scope, List<MenuTitle> menus) {

        public static final ShowIn EVERYWHERE = new ShowIn(ScreenScope.ALL_CONTAINERS, List.of());

        /** What the player's own inventory is called in {@link #menus}, whatever the language. */
        public static final String INVENTORY_TITLE = "Inventory";

        public ShowIn {
            scope = scope != null ? scope : ScreenScope.ALL_CONTAINERS;
            menus = menus != null && scope.usesMenus() ? List.copyOf(menus) : List.of();
        }

        /** {@code title} is null for a menu that stands for any other one, as in the editor's chest preview. */
        public boolean includes(boolean playerInventory, String title) {
            String name = playerInventory ? INVENTORY_TITLE : title;
            return switch (scope) {
                case ALL_CONTAINERS -> true;
                case PLAYER_INVENTORY_ONLY -> playerInventory;
                case ONLY_IN -> name == null || menus.stream().anyMatch(menu -> menu.matches(name));
                case NOT_IN -> name == null || menus.stream().noneMatch(menu -> menu.matches(name));
            };
        }

        public ShowIn without(MenuTitle menu) {
            return new ShowIn(scope, menus.stream().filter(other -> !other.equals(menu)).toList());
        }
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
            List<MenuTitle> menus,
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
            ShowIn showIn = new ShowIn(scope, menus);
            scope = showIn.scope();
            menus = showIn.menus();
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
                List<MenuTitle> menus,
                Map<ClickTrigger, ButtonAction> actions) {
            this(id, label, placement, size, icon, style, scope, menus, actions, DEFAULT_BUTTON_COLOR);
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
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withLabel(String label) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withPlacement(Placement placement) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withSize(int size) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withIcon(IconSpec icon) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withStyle(ButtonStyle style) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        /** The background color for {@link ButtonStyle#COLOR}, as {@code 0xRRGGBB}. */
        public ShortcutButton withColor(int color) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShortcutButton withScope(ScreenScope scope) {
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, actions, color);
        }

        public ShowIn showIn() {
            return new ShowIn(scope, menus);
        }

        public ShortcutButton withShowIn(ShowIn showIn) {
            return new ShortcutButton(
                    id, label, placement, size, icon, style, showIn.scope(), showIn.menus(), actions, color);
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
            return new ShortcutButton(id, label, placement, size, icon, style, scope, menus, updated, color);
        }
    }

    /**
     * New buttons use the defaults, and so do all others that have no look or menus of their own.
     * {@code showIn} limits the whole preset: no button is shown outside of it, whatever its own menus are.
     */
    public record Preset(
            String id,
            String name,
            List<String> areas,
            List<ShortcutButton> buttons,
            ButtonStyle defaultStyle,
            int defaultSize,
            int defaultColor,
            ShowIn defaultShowIn,
            ShowIn showIn) {

        public Preset {
            id = (id == null || id.isBlank()) ? "default" : id;
            name = (name == null || name.isBlank()) ? id : name;
            areas = areas == null ? List.of() : List.copyOf(areas);
            buttons = buttons == null ? List.of() : List.copyOf(buttons);
            defaultStyle = defaultStyle != null ? defaultStyle : ButtonStyle.VANILLA;
            defaultSize = ShortcutButton.clampSize(defaultSize);
            defaultColor &= 0xFFFFFF;
            defaultShowIn = defaultShowIn != null ? defaultShowIn : ShowIn.EVERYWHERE;
            showIn = showIn != null ? showIn : ShowIn.EVERYWHERE;
        }

        /** Takes the most common style, size and menus of {@code buttons} as the defaults. */
        public Preset(String id, String name, List<String> areas, List<ShortcutButton> buttons) {
            this(
                    id,
                    name,
                    areas,
                    buttons,
                    mostCommon(buttons, ShortcutButton::style, ButtonStyle.VANILLA),
                    mostCommon(buttons, ShortcutButton::size, DEFAULT_BUTTON_SIZE),
                    DEFAULT_BUTTON_COLOR,
                    mostCommon(buttons, ShortcutButton::showIn, ShowIn.EVERYWHERE),
                    ShowIn.EVERYWHERE);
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
        public boolean isCustomLook(ShortcutButton button) {
            return button.style() != defaultStyle
                    || button.size() != defaultSize
                    || (button.style() == ButtonStyle.COLOR && button.color() != defaultColor);
        }

        public boolean isCustomShowIn(ShortcutButton button) {
            return !button.showIn().equals(defaultShowIn);
        }

        public boolean isCustom(ShortcutButton button) {
            return isCustomLook(button) || isCustomShowIn(button);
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
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        public Preset withName(String name) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        public Preset withShowIn(ShowIn showIn) {
            return new Preset(
                    id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        /** Whether the preset and the button together allow this menu. See {@link ShowIn#includes}. */
        public boolean shows(ShortcutButton button, boolean playerInventory, String title) {
            return showIn.includes(playerInventory, title) && button.showIn().includes(playerInventory, title);
        }

        public Preset withButtons(List<ShortcutButton> buttons) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        /**
         * Also changes the buttons that had the old default. If that shows their color, they get the default
         * one, since a color from before did not count as custom while it was hidden.
         */
        public Preset withDefaultStyle(ButtonStyle style) {
            if (style == defaultStyle) {
                return this;
            }
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> {
                        if (button.style() != defaultStyle) {
                            return button;
                        }
                        ShortcutButton styled = button.withStyle(style);
                        return style == ButtonStyle.COLOR ? styled.withColor(defaultColor) : styled;
                    })
                    .toList();
            return new Preset(id, name, areas, updated, style, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultColor(int color) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> button.color() == defaultColor ? button.withColor(color) : button)
                    .toList();
            return new Preset(id, name, areas, updated, defaultStyle, defaultSize, color, defaultShowIn, showIn);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultShowIn(ShowIn menus) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> isCustomShowIn(button) ? button : button.withShowIn(menus))
                    .toList();
            return new Preset(id, name, areas, updated, defaultStyle, defaultSize, defaultColor, menus, showIn);
        }

        /** Also changes the buttons that had the old default. */
        public Preset withDefaultSize(int size) {
            List<ShortcutButton> updated = buttons.stream()
                    .map(button -> button.size() == defaultSize ? button.withSize(size) : button)
                    .toList();
            return new Preset(id, name, areas, updated, defaultStyle, size, defaultColor, defaultShowIn, showIn);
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
