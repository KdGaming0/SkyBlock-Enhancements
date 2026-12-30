package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IslandScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Placement;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowOn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchSlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.TitleMatch;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * JSON format for {@link ButtonModel}. Unknown icon and action types are preserved as raw JSON so
 * layouts saved by a newer version survive a round trip.
 */
public final class ButtonJson {

    public static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(Placement.class, new PlacementAdapter())
            .registerTypeAdapter(IconSpec.class, new IconSpecAdapter())
            .registerTypeAdapter(ButtonAction.class, new ButtonActionAdapter())
            .registerTypeAdapter(ShortcutButton.class, new ShortcutButtonAdapter())
            .registerTypeAdapter(Preset.class, new PresetAdapter())
            .registerTypeAdapter(StoreData.class, new StoreDataAdapter())
            .setPrettyPrinting()
            .create();

    private ButtonJson() {}

    private static final class PlacementAdapter implements JsonSerializer<Placement>, JsonDeserializer<Placement> {
        @Override
        public JsonElement serialize(Placement src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            switch (src) {
                case Anchored a -> {
                    obj.addProperty("type", "anchored");
                    obj.addProperty("anchor", a.anchor().name());
                    obj.addProperty("offsetX", a.offsetX());
                    obj.addProperty("offsetY", a.offsetY());
                    if (a.cornerPicked()) {
                        obj.addProperty("cornerPicked", true);
                    }
                }
                case Docked d -> {
                    obj.addProperty("type", "docked");
                    obj.addProperty("edge", d.edge().name());
                    obj.addProperty("group", d.group());
                    obj.addProperty("order", d.order());
                    obj.addProperty("offsetX", d.offsetX());
                    obj.addProperty("offsetY", d.offsetY());
                }
            }
            return obj;
        }

        @Override
        public Placement deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx) {
            if (json == null || !json.isJsonObject()) {
                return Anchored.DEFAULT;
            }
            JsonObject obj = json.getAsJsonObject();
            String type = getString(obj, "type", "anchored").toLowerCase(Locale.ROOT);
            if ("docked".equals(type)) {
                DockEdge edge = parseEnum(DockEdge.class, getString(obj, "edge", null), DockEdge.TOP);
                return new Docked(
                        edge,
                        getInt(obj, "group", 0),
                        getInt(obj, "order", 0),
                        getInt(obj, "offsetX", 0),
                        getInt(obj, "offsetY", 0));
            }
            Anchor anchor = parseEnum(Anchor.class, getString(obj, "anchor", null), Anchor.TOP_LEFT);
            return new Anchored(
                    anchor,
                    getInt(obj, "offsetX", 0),
                    getInt(obj, "offsetY", Anchored.DEFAULT.offsetY()),
                    getBoolean(obj, "cornerPicked", false));
        }
    }

    private static final class IconSpecAdapter implements JsonSerializer<IconSpec>, JsonDeserializer<IconSpec> {
        @Override
        public JsonElement serialize(IconSpec src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            switch (src) {
                case VanillaIcon v -> {
                    obj.addProperty("type", "vanilla");
                    obj.addProperty("itemId", v.itemId());
                    if (v.glint()) {
                        obj.addProperty("glint", true);
                    }
                    if (v.dyeColor() != null) {
                        obj.addProperty("dyeColor", v.dyeColor());
                    }
                }
                case SkyblockIcon s -> {
                    obj.addProperty("type", "skyblock");
                    obj.addProperty("skyblockId", s.skyblockId());
                    obj.addProperty("itemId", s.itemId());
                    if (s.itemModel() != null) {
                        obj.addProperty("itemModel", s.itemModel());
                    }
                    if (s.customModelData() != null) {
                        obj.addProperty("customModelData", s.customModelData());
                    }
                    if (s.skullTexture() != null) {
                        obj.addProperty("skullTexture", s.skullTexture());
                    }
                    if (s.dyeColor() != null) {
                        obj.addProperty("dyeColor", s.dyeColor());
                    }
                    if (s.glint()) {
                        obj.addProperty("glint", true);
                    }
                }
                case SkullIcon k -> {
                    obj.addProperty("type", "skull");
                    obj.addProperty("textureBase64", k.textureBase64());
                }
                case CustomImageIcon c -> {
                    obj.addProperty("type", "custom_image");
                    obj.addProperty("fileName", c.fileName());
                }
                case MissingIcon m -> {
                    obj.addProperty("type", "missing");
                    obj.addProperty("name", m.name());
                }
                case UnknownIcon unknown -> {
                    return unknown.raw();
                }
            }
            return obj;
        }

        @Override
        public IconSpec deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx) {
            if (json == null || !json.isJsonObject()) {
                return VanillaIcon.DEFAULT;
            }
            JsonObject obj = json.getAsJsonObject();
            String type = getString(obj, "type", "vanilla");
            return switch (type.toLowerCase(Locale.ROOT)) {
                case "vanilla" -> new VanillaIcon(
                        getString(obj, "itemId", null),
                        getBoolean(obj, "glint", false),
                        getNullableInt(obj, "dyeColor"));
                case "skyblock" -> new SkyblockIcon(
                        getString(obj, "skyblockId", ""),
                        getString(obj, "itemId", null),
                        getString(obj, "itemModel", null),
                        getNullableFloat(obj, "customModelData"),
                        getString(obj, "skullTexture", null),
                        getNullableInt(obj, "dyeColor"),
                        getBoolean(obj, "glint", false));
                case "skull" -> new SkullIcon(getString(obj, "textureBase64", ""));
                case "custom_image" -> new CustomImageIcon(getString(obj, "fileName", ""));
                case "missing" -> ImportedIcons.savedMissing(getString(obj, "name", ""));
                default -> new UnknownIcon(type, obj);
            };
        }
    }

    private static final class ButtonActionAdapter
            implements JsonSerializer<ButtonAction>, JsonDeserializer<ButtonAction> {
        @Override
        public JsonElement serialize(ButtonAction src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            switch (src) {
                case RunCommand a -> {
                    obj.addProperty("type", "run_command");
                    obj.addProperty("command", a.command());
                }
                case CopyText a -> {
                    obj.addProperty("type", "copy_text");
                    obj.addProperty("text", a.text());
                }
                case OpenUrl a -> {
                    obj.addProperty("type", "open_url");
                    obj.addProperty("url", a.url());
                }
                case SwitchPreset a -> {
                    obj.addProperty("type", "switch_preset");
                    obj.addProperty("presetId", a.presetId());
                }
                case SwitchSlotLayout a -> {
                    obj.addProperty("type", "switch_slot_layout");
                    obj.addProperty("layoutId", a.layoutId());
                }
                case OpenScreen a -> {
                    obj.addProperty("type", "open_screen");
                    obj.addProperty("target", a.target());
                }
                case ToggleSetting a -> {
                    obj.addProperty("type", "toggle_setting");
                    obj.addProperty("setting", a.setting());
                }
                case UnknownAction unknown -> {
                    return unknown.raw();
                }
            }
            return obj;
        }

        @Override
        public ButtonAction deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx) {
            if (json == null || !json.isJsonObject()) {
                return new UnknownAction("invalid", new JsonObject());
            }
            JsonObject obj = json.getAsJsonObject();
            String type = getString(obj, "type", "");
            return switch (type.toLowerCase(Locale.ROOT)) {
                case "run_command" -> new RunCommand(getString(obj, "command", ""));
                case "copy_text" -> new CopyText(getString(obj, "text", ""));
                case "open_url" -> new OpenUrl(getString(obj, "url", ""));
                case "switch_preset" -> new SwitchPreset(getString(obj, "presetId", ""));
                case "switch_slot_layout" -> new SwitchSlotLayout(getString(obj, "layoutId", ""));
                case "open_screen" -> new OpenScreen(getString(obj, "target", ""));
                case "toggle_setting" -> new ToggleSetting(getString(obj, "setting", ""));
                default -> new UnknownAction(type.isEmpty() ? "unknown" : type, obj);
            };
        }
    }

    private static final class ShortcutButtonAdapter
            implements JsonSerializer<ShortcutButton>, JsonDeserializer<ShortcutButton> {
        @Override
        public JsonElement serialize(ShortcutButton src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", src.id());
            obj.addProperty("label", src.label());
            obj.add("placement", ctx.serialize(src.placement(), Placement.class));
            obj.addProperty("size", src.size());
            obj.add("icon", ctx.serialize(src.icon(), IconSpec.class));
            obj.addProperty("style", src.style().name());
            obj.addProperty("color", src.color());
            writeShowIn(obj, src.showIn());
            if (src.islands().scope() != IslandScope.ALL) {
                obj.addProperty("islandScope", src.islands().scope().name());
                obj.add("islands", writeStrings(src.islands().islands()));
            }
            JsonObject actionsObj = new JsonObject();
            for (ClickTrigger trigger : ClickTrigger.values()) {
                ButtonAction action = src.actions().get(trigger);
                if (action != null) {
                    actionsObj.add(trigger.name(), ctx.serialize(action, ButtonAction.class));
                }
            }
            obj.add("actions", actionsObj);
            return obj;
        }

        @Override
        public ShortcutButton deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx)
                throws JsonParseException {
            if (json == null || !json.isJsonObject()) {
                throw new JsonParseException("Expected ShortcutButton object");
            }
            JsonObject obj = json.getAsJsonObject();
            String id = getString(obj, "id", "button");
            String label = getString(obj, "label", "");
            Placement placement = ctx.deserialize(obj.get("placement"), Placement.class);
            int size = getInt(obj, "size", ButtonModel.DEFAULT_BUTTON_SIZE);
            IconSpec icon = ctx.deserialize(obj.get("icon"), IconSpec.class);
            ButtonStyle style = parseEnum(ButtonStyle.class, getString(obj, "style", null), ButtonStyle.VANILLA);
            ShowIn showIn = readShowIn(obj);

            EnumMap<ClickTrigger, ButtonAction> actions = new EnumMap<>(ClickTrigger.class);
            if (obj.has("actions") && obj.get("actions").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("actions").entrySet()) {
                    ClickTrigger trigger = parseEnum(ClickTrigger.class, entry.getKey(), null);
                    if (trigger != null && entry.getValue() != null && entry.getValue().isJsonObject()) {
                        actions.put(trigger, ctx.deserialize(entry.getValue(), ButtonAction.class));
                    }
                }
            }

            int color = getInt(obj, "color", ButtonModel.DEFAULT_BUTTON_COLOR);
            return new ShortcutButton(id, label, placement, size, icon, style, showIn, actions, color,
                    new ShowOn(
                            parseEnum(IslandScope.class, getString(obj, "islandScope", null), IslandScope.ALL),
                            readStrings(obj, "islands")));
        }
    }

    private static final class PresetAdapter implements JsonSerializer<Preset>, JsonDeserializer<Preset> {
        @Override
        public JsonElement serialize(Preset src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", src.id());
            obj.addProperty("name", src.name());
            if (!src.areas().isEmpty()) {
                obj.add("areas", writeStrings(src.areas()));
            }
            obj.addProperty("defaultStyle", src.defaultStyle().name());
            obj.addProperty("defaultSize", src.defaultSize());
            obj.addProperty("defaultColor", src.defaultColor());
            JsonObject showIn = new JsonObject();
            writeShowIn(showIn, src.defaultShowIn());
            obj.add("defaultShowIn", showIn);
            JsonObject presetShowIn = new JsonObject();
            writeShowIn(presetShowIn, src.showIn());
            obj.add("showIn", presetShowIn);
            JsonArray buttonsArr = new JsonArray();
            for (ShortcutButton button : src.buttons()) {
                buttonsArr.add(ctx.serialize(button, ShortcutButton.class));
            }
            obj.add("buttons", buttonsArr);
            return obj;
        }

        @Override
        public Preset deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx)
                throws JsonParseException {
            if (json == null || !json.isJsonObject()) {
                throw new JsonParseException("Expected Preset object");
            }
            JsonObject obj = json.getAsJsonObject();
            String id = getString(obj, "id", "default");
            String name = getString(obj, "name", id);

            List<String> areas = readStrings(obj, "areas");

            // Copying a button by hand easily leaves two with the same id, and edits go by id.
            Set<String> buttonIds = new HashSet<>();
            List<ShortcutButton> buttons = new ArrayList<>();
            if (obj.has("buttons") && obj.get("buttons").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("buttons")) {
                    if (el.isJsonObject()) {
                        ShortcutButton button = ctx.deserialize(el, ShortcutButton.class);
                        buttons.add(buttonIds.add(button.id())
                                ? button
                                : button.withId(ButtonModel.newId(ButtonModel.BUTTON_ID_PREFIX)));
                    }
                }
            }

            Preset preset = new Preset(id, name, areas, buttons);
            return new Preset(
                    id,
                    name,
                    areas,
                    buttons,
                    parseEnum(ButtonStyle.class, getString(obj, "defaultStyle", null), preset.defaultStyle()),
                    getInt(obj, "defaultSize", preset.defaultSize()),
                    getInt(obj, "defaultColor", preset.defaultColor()),
                    obj.get("defaultShowIn") instanceof JsonObject showIn
                            ? readShowIn(showIn)
                            : preset.defaultShowIn(),
                    obj.get("showIn") instanceof JsonObject presetShowIn
                            ? readShowIn(presetShowIn)
                            : preset.showIn());
        }
    }

    private static final class StoreDataAdapter implements JsonSerializer<StoreData>, JsonDeserializer<StoreData> {
        @Override
        public JsonElement serialize(StoreData src, Type typeOfSrc, JsonSerializationContext ctx) {
            JsonObject obj = new JsonObject();
            obj.addProperty("schemaVersion", src.schemaVersion());
            obj.addProperty("activePresetId", src.activePresetId());
            JsonArray presetsArr = new JsonArray();
            for (Preset preset : src.presets()) {
                presetsArr.add(ctx.serialize(preset, Preset.class));
            }
            obj.add("presets", presetsArr);
            return obj;
        }

        @Override
        public StoreData deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext ctx)
                throws JsonParseException {
            if (json == null || !json.isJsonObject()) {
                throw new JsonParseException("Expected StoreData root object");
            }
            JsonObject obj = json.getAsJsonObject();
            int schemaVersion = getInt(obj, "schemaVersion", ButtonModel.CURRENT_SCHEMA_VERSION);
            String activePresetId = getString(obj, "activePresetId", "");

            Set<String> presetIds = new HashSet<>();
            Set<String> takenIslands = new HashSet<>(); // Each belongs to the first preset that has it.
            List<Preset> presets = new ArrayList<>();
            if (obj.has("presets") && obj.get("presets").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("presets")) {
                    if (el.isJsonObject()) {
                        Preset read = ctx.deserialize(el, Preset.class);
                        Preset preset = read.withAreas(read.areas().stream().filter(takenIslands::add).toList());
                        presets.add(presetIds.add(preset.id())
                                ? preset
                                : preset.withId(ButtonModel.newId(ButtonModel.PRESET_ID_PREFIX)));
                    }
                }
            }

            return new StoreData(schemaVersion, activePresetId, presets);
        }
    }

    private static void writeShowIn(JsonObject obj, ShowIn showIn) {
        obj.addProperty("scope", showIn.scope().name());
        if (showIn.scope().usesMenus()) {
            JsonArray menus = new JsonArray();
            for (MenuTitle menu : showIn.menus()) {
                JsonObject entry = new JsonObject();
                entry.addProperty(menu.isRegex() ? "regex" : "title", menu.text());
                if (menu.match() == TitleMatch.EXACT) {
                    entry.addProperty("exact", true);
                }
                menus.add(entry);
            }
            obj.add("menus", menus);
        }
    }

    private static ShowIn readShowIn(JsonObject obj) {
        List<MenuTitle> menus = new ArrayList<>();
        if (obj.get("menus") instanceof JsonArray array) {
            for (JsonElement el : array) {
                if (el instanceof JsonObject entry) {
                    String regex = getString(entry, "regex", null);
                    if (regex != null) {
                        menus.add(MenuTitle.matching(regex));
                    } else {
                        // Without "exact", as before there was such a thing, the text can be anywhere.
                        menus.add(new MenuTitle(
                                getString(entry, "title", ""),
                                getBoolean(entry, "exact", false) ? TitleMatch.EXACT : TitleMatch.CONTAINS));
                    }
                }
            }
        }
        ScreenScope scope = parseEnum(ScreenScope.class, getString(obj, "scope", null), ScreenScope.ALL_CONTAINERS);
        return new ShowIn(scope, menus);
    }

    // ── Safe JSON helpers ──────────────────────────────────────────────────────

    private static JsonArray writeStrings(List<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    /** Leaves out everything that is blank or not text. */
    private static List<String> readStrings(JsonObject obj, String key) {
        List<String> values = new ArrayList<>();
        if (obj.get(key) instanceof JsonArray array) {
            for (JsonElement el : array) {
                if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString() && !el.getAsString().isBlank()) {
                    values.add(el.getAsString());
                }
            }
        }
        return values;
    }

    public static String getString(JsonObject obj, String key, String fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            return el.getAsString();
        }
        return fallback;
    }

    public static int getInt(JsonObject obj, String key, int fallback) {
        Integer value = getNullableInt(obj, key);
        return value != null ? value : fallback;
    }

    private static Integer getNullableInt(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            try {
                return el.getAsInt();
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Float getNullableFloat(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            try {
                float value = el.getAsFloat();
                return Float.isFinite(value) ? value : null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        JsonElement el = obj.get(key);
        if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) {
            return el.getAsBoolean();
        }
        return fallback;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}
