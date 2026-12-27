package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonJson;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Share codes for presets, and reading the buttons of Inventory Buttons, NEU and Firmament. Those three save
 * nearly the same fields, and share them as Base64 or in their config files. Codes can come from anyone, so
 * their size is limited.
 */
public final class ButtonImportExport {

    static final int MAX_LENGTH = 4_000_000;
    static final int MAX_BUTTONS = 500;
    /** Different regular expressions in the menus of a preset, and the length of each, as in the menu picker. */
    static final int MAX_EXPRESSIONS = 200;
    /** All different menus of a preset, with those that are not expressions. */
    static final int MAX_MENUS = 1_000;
    static final int MAX_EXPRESSION_LENGTH = 128;

    private static final String CODE_PREFIX = "SBEBTN:";
    private static final String CODE_VERSION = "v1:";
    private static final String NEU_PREFIX = "NEUBUTTONS/";

    /** What may be the start of a code or of JSON in a longer text. */
    private static final Pattern CANDIDATE =
            Pattern.compile("SBEBTN:v\\d++:[A-Za-z0-9+/]++={0,2}|[A-Za-z0-9+/]{16,}+={0,2}|[\\[{]");
    /** So that a long text full of codes or brackets does not take forever. */
    private static final int MAX_CANDIDATES = 100;
    private static final int MAX_UNCLOSED = 20;

    /** Size of a button in the other mods, and of the inventory that their positions are for. */
    private static final int OTHER_SIZE = 18;
    private static final int OTHER_GIANT_SIZE = 38;
    private static final int INVENTORY_W = 176;
    private static final int INVENTORY_H = 166;
    /** Inventory Buttons keeps everything from here on at the bottom of taller menus. */
    private static final int LOWER_HALF_Y = 80;
    private static final int MAX_OFFSET = 4096;

    enum Source {
        SBE,
        INVENTORY_BUTTONS,
        NEU,
        FIRMAMENT
    }

    enum Problem {
        EMPTY,
        UNREADABLE,
        NEWER_VERSION,
        TOO_LARGE,
        NO_BUTTONS
    }

    static final class ImportException extends Exception {

        private final Problem problem;

        ImportException(Problem problem) {
            super(problem.name());
            this.problem = problem;
        }

        Problem problem() {
            return problem;
        }
    }

    /**
     * {@code preset} has the id it was shared with, which buttons of other presets may switch to, or a new one
     * if it is from another mod. {@code name} is the one it was shared with, or null.
     * {@code replacedIcons} has the ids of the buttons that had to get another icon, and
     * {@code unknownItems} the names of those that could be SkyBlock items that are not loaded yet.
     */
    record Result(
            Source source, String name, Preset preset, Set<String> replacedIcons, Set<String> unknownItems) {}

    private ButtonImportExport() {}

    // ── Export ─────────────────────────────────────────────────────────────────

    public static String export(Preset preset) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            // Through a tree, which leaves out the line breaks of the saved file.
            JsonElement json = ButtonJson.GSON.toJsonTree(preset, Preset.class);
            gzip.write(json.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e); // Cannot happen in memory.
        }
        return CODE_PREFIX + CODE_VERSION + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    // ── Import ─────────────────────────────────────────────────────────────────

    /**
     * Everything in a text that can be imported, and at least one: codes and JSON with anything between them,
     * and all presets of a saved file of this mod, with its active one first.
     */
    static List<Result> parseAll(String raw, ImportedIcons icons) throws ImportException {
        Problem problem;
        try {
            return parseWhole(raw, icons);
        } catch (ImportException e) {
            problem = e.problem();
            // A code in brackets can look like a list without any buttons.
            if (problem != Problem.UNREADABLE && problem != Problem.NO_BUTTONS) {
                throw e;
            }
        }
        List<Result> found = new ArrayList<>();
        Matcher matcher = CANDIDATE.matcher(raw);
        int from = 0;
        int jsonEnd = 0;
        int unclosed = 0;
        int candidates = 0;
        while (candidates < MAX_CANDIDATES && matcher.find(from)) {
            int start = matcher.start();
            from = matcher.end();
            String candidate = matcher.group();
            boolean json = candidate.length() == 1;
            if (json) {
                // Only codes are looked for in JSON that could not be read, or it would be read once per bracket.
                if (start < jsonEnd || unclosed >= MAX_UNCLOSED) {
                    continue;
                }
                int end = endOfJson(raw, start);
                if (end < 0) {
                    unclosed++;
                    continue;
                }
                jsonEnd = end;
                candidate = raw.substring(start, end);
            }
            candidates++;
            try {
                found.addAll(parseWhole(candidate, icons));
                if (json) {
                    from = jsonEnd;
                }
            } catch (ImportException e) {
                if (candidate.startsWith(CODE_PREFIX) && problem == Problem.UNREADABLE) {
                    problem = e.problem();
                }
            }
        }
        if (found.isEmpty()) {
            throw new ImportException(problem);
        }
        return distinct(found);
    }

    /** Without those that are there twice, which may only differ in their ids. */
    private static List<Result> distinct(List<Result> results) {
        Map<List<Object>, Result> distinct = new LinkedHashMap<>();
        for (Result result : results) {
            Preset content = result.preset().withId("same").withName("same");
            distinct.putIfAbsent(List.of(String.valueOf(result.name()), content), result);
        }
        return List.copyOf(distinct.values());
    }

    /** Where the bracket at {@code start} is closed again, or -1. */
    private static int endOfJson(String text, int start) {
        int depth = 0;
        boolean quoted = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == '[' || c == '{') {
                depth++;
            } else if ((c == ']' || c == '}') && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }

    /** Reads a share code, or the JSON of any of the mods. */
    static Result parse(String raw, ImportedIcons icons) throws ImportException {
        return parseWhole(raw, icons).getFirst();
    }

    private static List<Result> parseWhole(String raw, ImportedIcons icons) throws ImportException {
        String text = withoutCodeBlock(raw != null ? raw.strip() : "");
        if (text.isEmpty()) {
            throw new ImportException(Problem.EMPTY);
        }
        if (text.length() > MAX_LENGTH) {
            throw new ImportException(Problem.TOO_LARGE);
        }
        try {
            if (text.startsWith(CODE_PREFIX)) {
                return List.of(parseNative(
                        JsonParser.parseString(decodeNative(text.substring(CODE_PREFIX.length())))));
            }
            String json = isJson(text) ? text : new String(decodeBase64(text), StandardCharsets.UTF_8).strip();
            if (json.startsWith(NEU_PREFIX)) {
                json = json.substring(NEU_PREFIX.length());
            }
            if (!isJson(json)) {
                throw new ImportException(Problem.UNREADABLE); // The parser also accepts plain words.
            }
            return parseAny(JsonParser.parseString(json), icons);
        } catch (IOException | RuntimeException e) {
            throw new ImportException(Problem.UNREADABLE);
        }
    }

    /** Discord copies the marks around a code block too. */
    private static String withoutCodeBlock(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && text.charAt(start) == '`') {
            start++;
        }
        while (end > start && text.charAt(end - 1) == '`') {
            end--;
        }
        return text.substring(start, end).strip();
    }

    private static boolean isJson(String text) {
        return text.startsWith("{") || text.startsWith("[") || text.startsWith(NEU_PREFIX);
    }

    private static byte[] decodeBase64(String text) {
        return Base64.getDecoder().decode(text.replaceAll("\\s", ""));
    }

    private static String decodeNative(String code) throws ImportException, IOException {
        if (!code.startsWith(CODE_VERSION)) {
            throw new ImportException(code.matches("(?s)v\\d+:.*") ? Problem.NEWER_VERSION : Problem.UNREADABLE);
        }
        byte[] packed = decodeBase64(code.substring(CODE_VERSION.length()));
        try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
            byte[] json = gzip.readNBytes(MAX_LENGTH + 1);
            if (json.length > MAX_LENGTH) {
                throw new ImportException(Problem.TOO_LARGE);
            }
            return new String(json, StandardCharsets.UTF_8);
        }
    }

    private static List<Result> parseAny(JsonElement root, ImportedIcons icons) throws ImportException {
        if (root instanceof JsonObject object) {
            if (object.get("presets") instanceof JsonArray) { // The whole file of this mod.
                return savedPresets(ButtonJson.GSON.fromJson(object, StoreData.class));
            }
            if (object.get("buttons") instanceof JsonArray buttons && isNative(buttons)) {
                return List.of(parseNative(object));
            }
        }
        JsonArray buttons = findButtons(root);
        if (buttons == null) {
            throw new ImportException(Problem.UNREADABLE);
        }
        return List.of(parseOther(buttons, icons));
    }

    /** Those with buttons, and the active one first. */
    private static List<Result> savedPresets(StoreData data) throws ImportException {
        Preset active = data.activePreset();
        List<Result> results = new ArrayList<>();
        for (Preset preset : data.presets()) {
            if (!preset.buttons().isEmpty()) {
                results.add(preset == active ? 0 : results.size(), nativeResult(preset));
            }
        }
        if (results.isEmpty()) {
            throw new ImportException(Problem.NO_BUTTONS);
        }
        return results;
    }

    private static boolean isNative(JsonArray buttons) {
        return !buttons.isEmpty() && buttons.get(0) instanceof JsonObject first && first.has("placement");
    }

    private static Result parseNative(JsonElement json) throws ImportException {
        return nativeResult(ButtonJson.GSON.fromJson(json, Preset.class));
    }

    private static Result nativeResult(Preset preset) throws ImportException {
        if (preset == null) {
            throw new ImportException(Problem.UNREADABLE);
        }
        checkCount(preset.buttons().size());
        checkMenus(preset);
        return new Result(Source.SBE, preset.name(), preset, Set.of(), Set.of());
    }

    private static void checkCount(int buttons) throws ImportException {
        if (buttons == 0) {
            throw new ImportException(Problem.NO_BUTTONS);
        }
        if (buttons > MAX_BUTTONS) {
            throw new ImportException(Problem.TOO_LARGE);
        }
    }

    /** They all run whenever a menu opens. */
    private static void checkMenus(Preset preset) throws ImportException {
        Set<MenuTitle> menus = Stream.concat(
                        Stream.of(preset.showIn(), preset.defaultShowIn()),
                        preset.buttons().stream().map(ShortcutButton::showIn))
                .flatMap(showIn -> showIn.menus().stream())
                .collect(Collectors.toSet());
        if (menus.size() > MAX_MENUS
                || menus.stream().filter(MenuTitle::isRegex).count() > MAX_EXPRESSIONS
                || menus.stream().anyMatch(menu -> menu.text().length() > MAX_EXPRESSION_LENGTH)) {
            throw new ImportException(Problem.TOO_LARGE);
        }
    }

    // ── Other mods ─────────────────────────────────────────────────────────────

    /** In a share code, or in the config files of Inventory Buttons, Firmament and NEU. */
    private static JsonArray findButtons(JsonElement root) {
        if (root instanceof JsonArray array) {
            return array;
        }
        if (!(root instanceof JsonObject object)) {
            return null;
        }
        if (object.get("buttons") instanceof JsonArray buttons) {
            return buttons;
        }
        return object.get("hidden") instanceof JsonObject hidden
                        && hidden.get("inventoryButtons") instanceof JsonArray buttons
                ? buttons
                : null;
    }

    private static Result parseOther(JsonArray array, ImportedIcons icons) throws ImportException {
        List<JsonObject> entries = new ArrayList<>();
        for (JsonElement element : array) {
            JsonObject entry = readEntry(element);
            if (entry != null && !command(entry).isEmpty()) { // NEU saves its empty places too.
                entries.add(entry);
            }
        }
        checkCount(entries.size());
        Source source = detectSource(entries);
        List<ShortcutButton> buttons = new ArrayList<>();
        Set<String> replacedIcons = new HashSet<>();
        Set<String> unknownItems = new HashSet<>();
        for (int i = 0; i < entries.size(); i++) {
            String id = ButtonModel.BUTTON_ID_PREFIX + (i + 1);
            JsonObject entry = entries.get(i);
            ImportedIcons.Icon icon = icons.find(iconName(entry));
            if (icon.replaced()) {
                replacedIcons.add(id);
            }
            if (icon.unknownItem() != null) {
                unknownItems.add(icon.unknownItem());
            }
            buttons.add(convert(id, entry, source, icon));
        }
        String presetId = ButtonModel.newId(ButtonModel.PRESET_ID_PREFIX);
        Preset preset = new Preset(presetId, presetId, List.of(), buttons);
        return new Result(source, null, preset, Set.copyOf(replacedIcons), Set.copyOf(unknownItems));
    }

    /** NEU and Firmament put each button in a text of its own. Null if it is not one. */
    private static JsonObject readEntry(JsonElement element) {
        try {
            JsonElement entry = element instanceof JsonPrimitive text && text.isString()
                    ? JsonParser.parseString(text.getAsString())
                    : element;
            return entry instanceof JsonObject object ? object : null;
        } catch (JsonParseException e) {
            return null;
        }
    }

    private static Source detectSource(List<JsonObject> entries) {
        if (entries.stream().anyMatch(entry -> entry.has("itemId"))) {
            return Source.INVENTORY_BUTTONS;
        }
        return entries.stream().anyMatch(entry -> entry.has("playerInvOnly")) ? Source.NEU : Source.FIRMAMENT;
    }

    private static String iconName(JsonObject entry) {
        return ButtonJson.getString(entry, entry.has("itemId") ? "itemId" : "icon", "");
    }

    /** With a slash, since all of them only run commands. Empty if there is none. */
    private static String command(JsonObject entry) {
        String command = ButtonJson.getString(entry, "command", "").strip();
        if (command.startsWith("/")) {
            command = command.substring(1).strip();
        }
        return command.isEmpty() ? "" : "/" + command;
    }

    private static ShortcutButton convert(String id, JsonObject entry, Source source, ImportedIcons.Icon icon) {
        int x = offset(entry, "x");
        int y = offset(entry, "y");
        boolean right = ButtonJson.getBoolean(entry, "anchorRight", false);
        boolean bottom = ButtonJson.getBoolean(entry, "anchorBottom", false);
        boolean inventoryOnly = ButtonJson.getBoolean(entry, "playerInvOnly", false);
        if (source == Source.INVENTORY_BUTTONS && !bottom) {
            if (y >= LOWER_HALF_Y) {
                bottom = true;
                y -= INVENTORY_H;
            } else {
                inventoryOnly = !right && x >= 0 && x <= INVENTORY_W && y >= 0;
            }
        }
        Anchor anchor = bottom
                ? (right ? Anchor.BOTTOM_RIGHT : Anchor.BOTTOM_LEFT)
                : (right ? Anchor.TOP_RIGHT : Anchor.TOP_LEFT);
        return new ShortcutButton(
                id,
                "",
                new Anchored(anchor, x, y),
                ButtonJson.getBoolean(entry, "isGigantic", false) ? OTHER_GIANT_SIZE : OTHER_SIZE,
                icon.spec(),
                style(ButtonJson.getInt(entry, "backgroundIndex", 0)),
                inventoryOnly ? new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of()) : ShowIn.EVERYWHERE,
                Map.of(ClickTrigger.LEFT, new RunCommand(command(entry))));
    }

    private static int offset(JsonObject entry, String key) {
        return Math.clamp(ButtonJson.getInt(entry, key, 0), -MAX_OFFSET, MAX_OFFSET);
    }

    /** NEU's five backgrounds: light, dark, none, only an outline, and like a menu. */
    private static ButtonStyle style(int background) {
        return switch (background) {
            case 1 -> ButtonStyle.FLAT_DARK;
            case 2, 3 -> ButtonStyle.TRANSPARENT;
            default -> ButtonStyle.VANILLA;
        };
    }
}
