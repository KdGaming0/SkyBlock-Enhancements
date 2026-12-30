package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Immutable data model for Inventory Buttons. See {@link ButtonJson} for the saved format. */
public final class ButtonModel {

    public static final int CURRENT_SCHEMA_VERSION = 1;
    public static final String BUTTON_ID_PREFIX = "btn_";
    public static final String PRESET_ID_PREFIX = "preset_";

    public static final int MAX_PRESET_NAME = 32;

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

    public enum TitleMatch {
        /** The whole title. */
        EXACT,
        /** Anywhere in the title. */
        CONTAINS,
        REGEX
    }

    /** Matches menus by their title, ignoring case. Except for expressions, its page number can be left out. */
    public record MenuTitle(String text, TitleMatch match) {

        public MenuTitle {
            text = text != null ? text.trim() : "";
        }

        public static MenuTitle exactly(String text) {
            return new MenuTitle(text, TitleMatch.EXACT);
        }

        public static MenuTitle containing(String text) {
            return new MenuTitle(text, TitleMatch.CONTAINS);
        }

        public static MenuTitle matching(String regex) {
            return new MenuTitle(regex, TitleMatch.REGEX);
        }

        public boolean isRegex() {
            return match == TitleMatch.REGEX;
        }

        /**
         * A title without its page number, so that it matches every page.
         * Equivalent to {@code title.replaceAll("\\s*\\(\\d+/\\d+\\)\\s*", " ").trim()} without regex overhead.
         */
        public static String withoutPage(String title) {
            if (!hasPageCandidate(title)) {
                return title.trim();
            }
            int len = title.length();
            StringBuilder out = null;
            int copied = 0;
            int i = 0;
            while (i < len) {
                int wsStart = i;
                while (i < len && isRegexWhitespace(title.charAt(i))) {
                    i++;
                }
                int matchEnd = matchPageToken(title, i, len);
                if (matchEnd > 0) {
                    while (matchEnd < len && isRegexWhitespace(title.charAt(matchEnd))) {
                        matchEnd++;
                    }
                    if (out == null) {
                        if (matchEnd == len) {
                            return trimRange(title, 0, wsStart);
                        }
                        if (wsStart == 0 && title.indexOf('(', matchEnd) < 0) {
                            return trimRange(title, matchEnd, len);
                        }
                        out = new StringBuilder(len);
                    }
                    out.append(title, copied, wsStart);
                    out.append(' ');
                    copied = matchEnd;
                    i = matchEnd;
                } else {
                    i++;
                }
            }
            if (out == null) {
                return title.trim();
            }
            out.append(title, copied, len);
            int start = 0;
            int end = out.length();
            while (start < end && out.charAt(start) <= ' ') {
                start++;
            }
            while (end > start && out.charAt(end - 1) <= ' ') {
                end--;
            }
            return out.substring(start, end);
        }

        private static String trimRange(String s, int start, int end) {
            while (start < end && s.charAt(start) <= ' ') {
                start++;
            }
            while (end > start && s.charAt(end - 1) <= ' ') {
                end--;
            }
            return start == 0 && end == s.length() ? s : s.substring(start, end);
        }

        /** Matches {@code \(\d+/\d+\)} at {@code pos}, returning the index past {@code ')'} or {@code -1}. */
        private static int matchPageToken(String s, int pos, int len) {
            if (pos >= len || s.charAt(pos) != '(') {
                return -1;
            }
            int i = pos + 1;
            int digits1 = i;
            while (i < len && isAsciiDigit(s.charAt(i))) {
                i++;
            }
            if (i == digits1 || i >= len || s.charAt(i) != '/') {
                return -1;
            }
            i++;
            int digits2 = i;
            while (i < len && isAsciiDigit(s.charAt(i))) {
                i++;
            }
            if (i == digits2 || i >= len || s.charAt(i) != ')') {
                return -1;
            }
            return i + 1;
        }

        private static boolean isAsciiDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static boolean isRegexWhitespace(char c) {
            return c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r';
        }

        /** False for a regular expression with a mistake in it, which matches nothing. */
        public boolean isValid() {
            return !text.isEmpty() && (!isRegex() || MenuRegex.of(text).isValid());
        }

        public boolean matches(String title) {
            return matches(title, null);
        }

        /** Matches against {@code title}, reusing {@code preStripped} when already computed by the caller. */
        boolean matches(String title, String preStripped) {
            if (text.isEmpty()) {
                return false;
            }
            if (isRegex()) {
                return MenuRegex.of(text).matches(title);
            }
            if (matchesText(title)) {
                return true;
            }
            if (preStripped != null) {
                return preStripped != title && matchesText(preStripped);
            }
            return hasPageCandidate(title) && matchesText(withoutPage(title));
        }

        private boolean matchesText(String title) {
            return match == TitleMatch.EXACT ? title.equalsIgnoreCase(text) : containsIgnoreCase(title, text);
        }

        static boolean hasPageCandidate(String title) {
            int open = title.indexOf('(');
            return open >= 0 && title.indexOf('/', open + 1) >= 0;
        }

        private static boolean containsIgnoreCase(String haystack, String needle) {
            int needleLen = needle.length();
            int max = haystack.length() - needleLen;
            if (max < 0) {
                return false;
            }
            char first = needle.charAt(0);
            char firstLower = Character.toLowerCase(first);
            char firstUpper = Character.toUpperCase(first);
            for (int i = 0; i <= max; i++) {
                char c = haystack.charAt(i);
                if ((c == firstLower || c == firstUpper)
                        && haystack.regionMatches(true, i, needle, 0, needleLen)) {
                    return true;
                }
            }
            return false;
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
            return switch (scope) {
                case ALL_CONTAINERS -> true;
                case PLAYER_INVENTORY_ONLY -> playerInventory;
                case ONLY_IN -> {
                    String name = playerInventory ? INVENTORY_TITLE : title;
                    if (name == null) {
                        yield true;
                    }
                    yield matchesAny(name);
                }
                case NOT_IN -> {
                    String name = playerInventory ? INVENTORY_TITLE : title;
                    if (name == null) {
                        yield true;
                    }
                    yield !matchesAny(name);
                }
            };
        }

        /** Whether no menu was chosen, although it is only shown in chosen ones. */
        public boolean isNowhere() {
            return scope == ScreenScope.ONLY_IN && menus.isEmpty();
        }

        /**
         * Whether {@code other} includes a menu that this does not. Regular expressions are left out, since
         * the titles they match are not known.
         */
        public boolean leavesOutSomeOf(ShowIn other) {
            if (other.includes(true, null) && !includes(true, null)) {
                return true;
            }
            if (other.includesUnnamedMenus() && !includesUnnamedMenus()) {
                return true;
            }
            return Stream.concat(menus.stream(), other.menus.stream())
                    .filter(menu -> !menu.isRegex() && !menu.text().equalsIgnoreCase(INVENTORY_TITLE))
                    .anyMatch(menu -> other.includes(false, menu.text())
                            && (!includes(false, menu.text()) || other.includesMoreWith(menu, this)));
        }

        /** Whether {@code menu} stands for any title with its text in it, but {@code limit} only has that title. */
        private boolean includesMoreWith(MenuTitle menu, ShowIn limit) {
            return scope == ScreenScope.ONLY_IN
                    && limit.scope == ScreenScope.ONLY_IN
                    && menu.match() == TitleMatch.CONTAINS
                    && menus.contains(menu)
                    && limit.menus.stream()
                            .noneMatch(other -> other.match() != TitleMatch.EXACT && other.matches(menu.text()));
        }

        /** Whether it includes menus that are not in {@link #menus}, other than the player's inventory. */
        private boolean includesUnnamedMenus() {
            return scope == ScreenScope.ALL_CONTAINERS || scope == ScreenScope.NOT_IN;
        }

        private boolean matchesAny(String name) {
            String stripped = null;
            boolean checkedPage = false;
            for (int i = 0, size = menus.size(); i < size; i++) {
                MenuTitle menu = menus.get(i);
                if (!menu.isRegex() && !checkedPage) {
                    checkedPage = true;
                    stripped = MenuTitle.hasPageCandidate(name) ? MenuTitle.withoutPage(name) : name;
                }
                if (menu.matches(name, stripped)) {
                    return true;
                }
            }
            return false;
        }

        public ShowIn without(MenuTitle menu) {
            return new ShowIn(scope, menus.stream().filter(other -> !other.equals(menu)).toList());
        }
    }

    // ── Islands ────────────────────────────────────────────────────────────────

    public enum IslandScope {
        ALL,
        ONLY_ON,
        NOT_ON
    }

    /** Which SkyBlock islands a button is shown on. {@code islands} is empty for {@link IslandScope#ALL}. */
    public record ShowOn(IslandScope scope, List<String> islands) {

        public static final ShowOn EVERYWHERE = new ShowOn(IslandScope.ALL, List.of());

        public ShowOn {
            scope = scope != null ? scope : IslandScope.ALL;
            islands = islands == null || scope == IslandScope.ALL
                    ? List.of()
                    : List.copyOf(new LinkedHashSet<>(islands)); // Shared ones can have an island twice.
        }

        /** {@code island} is null when not on SkyBlock, which is none of the islands. */
        public boolean includes(String island) {
            return switch (scope) {
                case ALL -> true;
                case ONLY_ON -> island != null && islands.contains(island);
                case NOT_ON -> island == null || !islands.contains(island);
            };
        }

        /** Adds an island, or removes it if it is there. */
        public ShowOn toggle(String island) {
            List<String> updated = new ArrayList<>(islands);
            if (!updated.remove(island)) {
                updated.add(island);
            }
            return new ShowOn(scope, updated);
        }
    }

    // ── Placement ──────────────────────────────────────────────────────────────

    public sealed interface Placement permits Anchored, Docked {}

    /** {@code cornerPicked} is true once the user chose the corner, which dragging then leaves alone. */
    public record Anchored(Anchor anchor, int offsetX, int offsetY, boolean cornerPicked) implements Placement {

        /** Just above the menu. */
        public static final Anchored DEFAULT = new Anchored(Anchor.TOP_LEFT, 0, -24);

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

    public sealed interface IconSpec permits VanillaIcon, SkyblockIcon, SkullIcon, CustomImageIcon, MissingIcon, UnknownIcon {}

    public record VanillaIcon(String itemId, boolean glint, Integer dyeColor) implements IconSpec {

        private static final String DEFAULT_ITEM = "minecraft:stone";
        public static final VanillaIcon DEFAULT = new VanillaIcon(DEFAULT_ITEM);

        public VanillaIcon {
            itemId = (itemId == null || itemId.isBlank()) ? DEFAULT_ITEM : itemId;
        }

        public VanillaIcon(String itemId) {
            this(itemId, false, null);
        }
    }

    public record SkyblockIcon(
            String skyblockId,
            String itemId,
            String itemModel,
            Float customModelData,
            String skullTexture,
            Integer dyeColor,
            boolean glint) implements IconSpec {
        public SkyblockIcon {
            skyblockId = skyblockId != null ? skyblockId : "";
            itemId = (itemId == null || itemId.isBlank()) ? VanillaIcon.DEFAULT_ITEM : itemId;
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

    /** An icon of another mod that was not found. It keeps the name, so that it can still be found later. */
    public record MissingIcon(String name) implements IconSpec {
        public MissingIcon {
            name = name != null ? name : "";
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

    public static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8);
    }

    // ── Actions ────────────────────────────────────────────────────────────────

    public sealed interface ButtonAction
            permits RunCommand, CopyText, OpenUrl, SwitchPreset, SwitchSlotLayout, OpenScreen, ToggleSetting,
                    UnknownAction {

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

    /** {@code layoutId} can also be {@code SlotLayoutList.NEXT}. */
    public record SwitchSlotLayout(String layoutId) implements ButtonAction {
        public SwitchSlotLayout {
            layoutId = layoutId != null ? layoutId : "";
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
            ShowIn showIn,
            Map<ClickTrigger, ButtonAction> actions,
            int color,
            ShowOn islands) {

        public ShortcutButton {
            islands = islands != null ? islands : ShowOn.EVERYWHERE;
            id = (id == null || id.isBlank()) ? "button" : id;
            label = label != null ? label : "";
            placement = placement != null ? placement : Anchored.DEFAULT;
            size = clampSize(size);
            icon = icon != null ? icon : VanillaIcon.DEFAULT;
            style = style != null ? style : ButtonStyle.VANILLA;
            color &= 0xFFFFFF;
            showIn = showIn != null ? showIn : ShowIn.EVERYWHERE;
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
                ShowIn showIn,
                Map<ClickTrigger, ButtonAction> actions) {
            this(id, label, placement, size, icon, style, showIn, actions, DEFAULT_BUTTON_COLOR);
        }

        public ShortcutButton(
                String id,
                String label,
                Placement placement,
                int size,
                IconSpec icon,
                ButtonStyle style,
                ShowIn showIn,
                Map<ClickTrigger, ButtonAction> actions,
                int color) {
            this(id, label, placement, size, icon, style, showIn, actions, color, ShowOn.EVERYWHERE);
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
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withLabel(String label) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withPlacement(Placement placement) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withSize(int size) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withIcon(IconSpec icon) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withStyle(ButtonStyle style) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        /** The background color for {@link ButtonStyle#COLOR}, as {@code 0xRRGGBB}. */
        public ShortcutButton withColor(int color) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withShowIn(ShowIn showIn) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
        }

        public ShortcutButton withIslands(ShowOn islands) {
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color, islands);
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
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, updated, color, islands);
        }
    }

    /**
     * New buttons use the defaults, and so do all others that have no look or menus of their own.
     * {@code showIn} limits the whole preset: no button is shown outside of it, whatever its own menus are.
     * With {@code areas}, the preset is only shown on those SkyBlock islands, see {@link StoreData#normalPreset}.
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

        public Preset withId(String id) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        public Preset withName(String name) {
            return new Preset(id, name, areas, buttons, defaultStyle, defaultSize, defaultColor, defaultShowIn, showIn);
        }

        public Preset withAreas(List<String> areas) {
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

        /** False if the menus of the preset and the button leave none to show it in. */
        public boolean isShownInAnyMenu(ShortcutButton button) {
            return !showIn.isNowhere()
                    && !button.showIn().isNowhere()
                    && (shows(button, true, null) || shows(button, false, null));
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
            List<Preset> presets) {

        public StoreData {
            schemaVersion = schemaVersion > 0 ? schemaVersion : CURRENT_SCHEMA_VERSION;
            presets = presets == null ? List.of() : List.copyOf(presets);
            if (activePresetId == null || activePresetId.isBlank()) {
                activePresetId = presets.isEmpty() ? "" : presets.getFirst().id();
            }
        }

        public Preset findById(String presetId) {
            for (Preset preset : presets) {
                if (Objects.equals(preset.id(), presetId)) {
                    return preset;
                }
            }
            return null;
        }

        /** The preset to show on this SkyBlock island, or null if none was chosen for it or {@code island} is null. */
        public Preset presetFor(String island) {
            if (island == null) {
                return null; // List.contains does not accept it.
            }
            for (Preset preset : presets) {
                if (preset.areas().contains(island)) {
                    return preset;
                }
            }
            return null;
        }

        /** The islands that have a preset of their own, where those without islands are not shown. */
        public List<String> islandsWithPreset() {
            return presets.stream().flatMap(preset -> preset.areas().stream()).distinct().toList();
        }

        /** Whether a preset is shown on an island: one of its own, or if it has none, one that is not taken. */
        public boolean isShownOn(Preset preset, String island) {
            Preset owner = presetFor(island);
            return owner != null ? owner == preset : preset.areas().isEmpty();
        }

        /** Whether there is any place where both the preset and a button in it with these islands are shown. */
        public boolean isShownAnywhere(Preset preset, ShowOn islands) {
            return switch (islands.scope()) {
                case ALL -> true;
                case ONLY_ON -> islands.islands().stream().anyMatch(island -> isShownOn(preset, island));
                case NOT_ON -> preset.areas().isEmpty() || !islands.islands().containsAll(preset.areas());
            };
        }

        /** Gives an island to a preset, and takes it from any other one, or gives it to none if that is null. */
        public StoreData withIsland(String island, String presetId) {
            return withPresets(activePresetId, presets.stream()
                    .map(preset -> {
                        List<String> areas = new ArrayList<>(preset.areas());
                        areas.removeIf(island::equals);
                        if (preset.id().equals(presetId)) {
                            areas.add(island);
                        }
                        return areas.equals(preset.areas()) ? preset : preset.withAreas(areas);
                    })
                    .toList());
        }

        /**
         * The preset for everywhere without one of its own: the active one, or the first other one if that
         * has islands, since those are only shown there. Null if all of them do.
         */
        public Preset normalPreset() {
            Preset active = activePreset();
            if (active == null || active.areas().isEmpty()) {
                return active;
            }
            return presets.stream().filter(preset -> preset.areas().isEmpty()).findFirst().orElse(null);
        }

        /** Null only without presets, which {@link ButtonStore} never loads and the editor never leaves behind. */
        public Preset activePreset() {
            if (presets.isEmpty()) {
                return null;
            }
            Preset active = findById(activePresetId);
            return active != null ? active : presets.getFirst();
        }

        public StoreData withActivePreset(String presetId) {
            return withPresets(presetId, presets);
        }

        public StoreData withPresets(String activePresetId, List<Preset> presets) {
            return new StoreData(schemaVersion, activePresetId, presets);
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
