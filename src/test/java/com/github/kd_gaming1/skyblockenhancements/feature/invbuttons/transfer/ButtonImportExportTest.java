package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonActions;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorSession;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.HeadTexture;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ImportedIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonJson;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ClickTrigger;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.StoreData;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonStore;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.ImportException;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Problem;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Result;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.ButtonImportExport.Source;
import com.google.gson.JsonArray;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class ButtonImportExportTest {

    private static final String HASH = "d7cc6687423d0570d556ac53e0676cb563bbdd9717cd8269bdebed6f6d4e7bf8";
    private static final Set<String> ITEMS = Set.of(
            "minecraft:air",
            "minecraft:amethyst_shard",
            "minecraft:cat_spawn_egg",
            "minecraft:chest",
            "minecraft:crafting_table",
            "minecraft:filled_map",
            "minecraft:golden_horse_armor",
            "minecraft:lapis_lazuli",
            "minecraft:map",
            "minecraft:writable_book",
            "othermod:gear");
    private static final SkyblockIcon MENU =
            new SkyblockIcon("SKYBLOCK_MENU", "minecraft:nether_star", null, null, null, null, false);
    private static final ImportedIcons ICONS =
            new ImportedIcons(ITEMS::contains, Map.of("SKYBLOCK_MENU", MENU)::get);

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    /** As in NEU and Firmament, which put each button in a text of its own. */
    private static String neuCode(String... buttons) {
        JsonArray array = new JsonArray();
        for (String button : buttons) {
            array.add(button);
        }
        return base64("NEUBUTTONS/" + array);
    }

    private static ShortcutButton onlyButton(String code) throws ImportException {
        Result result = ButtonImportExport.parse(code, ICONS);
        assertEquals(1, result.preset().buttons().size());
        return result.preset().buttons().getFirst();
    }

    private static void assertProblem(Problem problem, String code) {
        assertEquals(
                problem,
                assertThrows(ImportException.class, () -> ButtonImportExport.parse(code, ICONS)).problem());
    }

    // ── Own codes ──────────────────────────────────────────────────────────────

    private static Preset preset() {
        ShortcutButton hub = new ShortcutButton(
                "a", "Hub ❤", new Anchored(Anchor.BOTTOM_RIGHT, 3, -4, true), 24, new CustomImageIcon("hub.png"),
                ButtonStyle.COLOR, new ShowIn(ScreenScope.NOT_IN, List.of(MenuTitle.matching("^Bank"))),
                Map.of(ClickTrigger.LEFT, new RunCommand("/hub"), ClickTrigger.MIDDLE, new OpenUrl("example.com")),
                0x123456);
        return new Preset("old", "Mine", List.of("garden"), List.of(hub), ButtonStyle.SLOT, 22, 0xABCDEF,
                ShowIn.EVERYWHERE, new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of()));
    }

    @Test
    void exportedPresetComesBackTheSame() throws ImportException {
        String code = ButtonImportExport.export(preset());

        assertTrue(code.startsWith("SBEBTN:v1:"));
        Result result = ButtonImportExport.parse("```\n" + code + "\n```", ICONS);
        assertEquals(Source.SBE, result.source());
        assertEquals("Mine", result.name());
        assertEquals(preset(), result.preset());
    }

    @Test
    void readsTheSavedFileOfThisMod() throws ImportException {
        StoreData data = new StoreData(1, "old", List.of(ButtonStore.createStarterPreset(), preset()));

        Result result = ButtonImportExport.parse(ButtonJson.GSON.toJson(data, StoreData.class), ICONS);

        assertEquals(preset(), result.preset().withId("old"));
    }

    private static List<String> namesIn(String text) throws ImportException {
        return ButtonImportExport.parseAll(text, ICONS).stream().map(Result::name).toList();
    }

    @Test
    void findsEveryCodeInAText() throws ImportException {
        String mine = ButtonImportExport.export(preset());
        String other = ButtonImportExport.export(preset().withName("Other"));
        String neu = neuCode("{\"x\":1,\"y\":2,\"playerInvOnly\":true,\"command\":\"pets\"}");
        String json = inventoryButton(1, 2, ",\"note\":\"a ] in a text\"").replace(",", ",\n\n");

        assertEquals(List.of("Mine"), namesIn(mine));
        assertEquals(List.of("Mine", "Other"), namesIn(mine + "\n" + other));
        assertEquals(
                List.of("Mine", "Other"),
                namesIn("My [best] codes: `" + mine + "`, and\n```\n" + other + "\n```\nagain: " + mine + "."));
        List<Result> mixed = ButtonImportExport.parseAll("a {b " + neu + "\n" + json + "\n" + mine, ICONS);
        assertEquals(
                List.of(Source.NEU, Source.INVENTORY_BUTTONS, Source.SBE),
                mixed.stream().map(Result::source).toList());
    }

    @Test
    void findsCodesInBrackets() throws ImportException {
        String mine = ButtonImportExport.export(preset());
        String neu = neuCode("{\"x\":1,\"y\":2,\"playerInvOnly\":true,\"command\":\"pets\"}");

        for (String text : List.of("[%s]", "{%s}", "my layout [%s]", "(my [best] {layout: [%s]})", "{\"code\": \"%s\"}")) {
            assertEquals(List.of("Mine"), namesIn(text.formatted(mine)), text);
            assertEquals(1, namesIn(text.formatted(neu)).size(), text);
        }
        assertEquals(Problem.NO_BUTTONS, problemIn("[]"));
        assertEquals(Problem.NEWER_VERSION, problemIn("[SBEBTN:v2:abcd]"));
    }

    @Test
    void listsEveryPresetOfTheSavedFile() throws ImportException {
        Preset starter = ButtonStore.createStarterPreset();
        StoreData data = new StoreData(1, "old", List.of(starter, preset(), starter.withButtons(List.of())));

        assertEquals(List.of("Mine", starter.name()), namesIn(ButtonJson.GSON.toJson(data, StoreData.class)));
    }

    @Test
    void saysWhyNoCodeInATextCanBeRead() {
        assertEquals(Problem.UNREADABLE, problemIn("just [some] text without any code in it"));
        assertEquals(Problem.NEWER_VERSION, problemIn("try this: SBEBTN:v2:abcd"));
        assertEquals(Problem.EMPTY, problemIn(null));
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertEquals(Problem.UNREADABLE, problemIn("[ ".repeat(1_000_000)));
            assertEquals(Problem.UNREADABLE, problemIn("[] ".repeat(1_000_000)));
            assertEquals(Problem.UNREADABLE, problemIn("a " + "[".repeat(200) + "1,".repeat(1_000_000) + "]".repeat(200)));
        });
    }

    private static Problem problemIn(String text) {
        return assertThrows(ImportException.class, () -> ButtonImportExport.parseAll(text, ICONS)).problem();
    }

    @Test
    void importedPresetLeavesIslandsToTheirOwner() {
        Preset owner = ButtonStore.createStarterPreset().withAreas(List.of("garden"));
        ButtonEditorSession session = new ButtonEditorSession(new StoreData(1, owner.id(), List.of(owner)));

        session.importPreset(preset().withAreas(List.of("garden", "hub")));

        assertEquals("old", session.activePreset().id());
        assertEquals(List.of("hub"), session.activePreset().areas());
        session.history().undo();
        assertEquals(List.of(owner), session.data().presets());
    }

    private static Preset switching(String id, String... targets) {
        List<ShortcutButton> buttons = IntStream.range(0, targets.length)
                .mapToObj(i -> preset().buttons().getFirst()
                        .withId("b" + i)
                        .withAction(ClickTrigger.LEFT, new SwitchPreset(targets[i])))
                .toList();
        return preset().withId(id).withName(id).withAreas(List.of()).withButtons(buttons);
    }

    private static List<ButtonModel.ButtonAction> leftActions(Preset preset) {
        return preset.buttons().stream().map(button -> button.actionFor(ClickTrigger.LEFT)).toList();
    }

    @Test
    void presetsThatSwitchToEachOtherCanBeImportedOneByOne() throws ImportException {
        Preset starter = ButtonStore.createStarterPreset();
        ButtonEditorSession session = new ButtonEditorSession(new StoreData(1, starter.id(), List.of(starter)));

        for (Preset shared : List.of(switching("a", "b"), switching("b", "a"))) {
            session.importPreset(ButtonImportExport.parse(ButtonImportExport.export(shared), ICONS).preset());
        }

        assertEquals(List.of(new SwitchPreset("b")), leftActions(session.data().findById("a")));
        assertEquals(List.of(new SwitchPreset("a")), leftActions(session.data().findById("b")));
    }

    @Test
    void importedPresetWithATakenIdGetsANewOne() {
        Preset original = switching("a", "a", "b");
        ButtonEditorSession session = new ButtonEditorSession(new StoreData(1, "a", List.of(original)));

        session.importPreset(original);

        Preset copy = session.activePreset();
        assertNotEquals("a", copy.id());
        assertEquals(List.of(new SwitchPreset(copy.id()), new SwitchPreset("b")), leftActions(copy));
        assertEquals(original, session.data().findById("a"));
    }

    @Test
    void importedPresetWithoutAnyFreeIslandIsNotSwitchedTo() {
        Preset normal = ButtonStore.createStarterPreset();
        Preset owner = normal.withId("owner").withAreas(List.of("garden"));
        ButtonEditorSession session =
                new ButtonEditorSession(new StoreData(1, normal.id(), List.of(normal, owner)));

        assertTrue(session.hasOnlyTakenIslands(preset()));
        session.importPreset(preset());

        assertEquals(normal, session.activePreset());
        assertEquals(List.of(), session.data().findById("old").areas());
        assertFalse(session.hasOnlyTakenIslands(preset().withAreas(List.of())));
        assertFalse(session.hasOnlyTakenIslands(preset().withAreas(List.of("garden", "hub"))));
    }

    // ── Broken and hostile codes ───────────────────────────────────────────────

    @Test
    void saysWhyACodeCannotBeRead() {
        assertProblem(Problem.EMPTY, null);
        assertProblem(Problem.EMPTY, " \n");
        assertProblem(Problem.UNREADABLE, "hello there");
        assertProblem(Problem.UNREADABLE, "/warp hub");
        assertProblem(Problem.UNREADABLE, "{\"a\": 1}");
        assertProblem(Problem.UNREADABLE, "[{\"command\":");
        assertProblem(Problem.UNREADABLE, "SBEBTN:v1:abcd");
        assertProblem(Problem.UNREADABLE, "SBEBTN:hello");
        assertProblem(Problem.NEWER_VERSION, "SBEBTN:v2:abcd");
        assertProblem(Problem.NO_BUTTONS, "[]");
        assertProblem(Problem.NO_BUTTONS, neuCode("{\"x\":1,\"y\":1,\"playerInvOnly\":true,\"command\":\"\"}"));
        String code = ButtonImportExport.export(preset());
        assertProblem(Problem.UNREADABLE, code.substring(0, code.length() / 2));
    }

    @Test
    void deeplyNestedJsonIsRefused() {
        assertProblem(Problem.UNREADABLE, "[".repeat(200_000));
    }

    @Test
    void sizeIsLimited() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(new byte[50_000_000]);
        }
        assertProblem(Problem.TOO_LARGE, "SBEBTN:v1:" + Base64.getEncoder().encodeToString(bytes.toByteArray()));
        assertProblem(Problem.TOO_LARGE, "[" + " ".repeat(ButtonImportExport.MAX_LENGTH) + "]");
        String button = "{\"itemId\":\"minecraft:chest\",\"command\":\"/a\"}";
        assertProblem(
                Problem.TOO_LARGE, "[" + (button + ",").repeat(ButtonImportExport.MAX_BUTTONS) + button + "]");
    }

    @Test
    void regularExpressionsCannotFreezeTheGame() {
        MenuTitle slow = MenuTitle.matching("(a+)+(a+)+(a+)+$");

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertFalse(slow.matches("a".repeat(60) + "!")));
        assertTrue(MenuTitle.matching("^bank").matches("Bank Account"));
    }

    @Test
    void sameSlowExpressionOnlyRunsOncePerTitle() {
        List<MenuTitle> menus = Collections.nCopies(100_000, MenuTitle.matching("(.+)+(.+)+!"));
        ShowIn slow = new ShowIn(ScreenScope.ONLY_IN, menus);

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertFalse(slow.includes(true, null)));
        MenuTitle bank = MenuTitle.matching("^bank");
        assertTrue(bank.matches("Bank Account"));
        assertFalse(bank.matches("My Bank"));
        assertTrue(bank.matches("Bank Account"));
    }

    private static Preset withExpressions(List<String> expressions) {
        List<MenuTitle> menus = expressions.stream().map(text -> MenuTitle.matching(text)).toList();
        return preset().withShowIn(new ShowIn(ScreenScope.ONLY_IN, menus));
    }

    @Test
    void regularExpressionsAreLimited() throws ImportException {
        String longest = "a".repeat(ButtonImportExport.MAX_EXPRESSION_LENGTH);
        Preset allowed = withExpressions(Collections.nCopies(1_000, longest));
        assertEquals(
                allowed, ButtonImportExport.parse(ButtonImportExport.export(allowed), ICONS).preset().withId("old"));

        assertProblem(Problem.TOO_LARGE, ButtonImportExport.export(withExpressions(List.of(longest + "a"))));
        List<String> tooMany = IntStream.rangeClosed(0, ButtonImportExport.MAX_EXPRESSIONS)
                .mapToObj(Integer::toString)
                .toList();
        assertProblem(Problem.TOO_LARGE, ButtonImportExport.export(withExpressions(tooMany)));

        List<MenuTitle> titles = IntStream.rangeClosed(0, ButtonImportExport.MAX_MENUS)
                .mapToObj(number -> MenuTitle.containing("Menu " + number))
                .toList();
        assertProblem(Problem.TOO_LARGE, ButtonImportExport.export(
                preset().withShowIn(new ShowIn(ScreenScope.ONLY_IN, titles))));
    }

    @Test
    void previewShowsTheWholeCommand() {
        String hidden = "/\u00A7p\u00A7a\u00A7y\u00A7 \u202E\u00A7E\u00A7v\u00A7i\u00A7l warp hub";
        ShortcutButton button = preset().buttons().getFirst()
                .withAction(ClickTrigger.LEFT, new RunCommand(hidden + "\n/hub"))
                .withAction(ClickTrigger.MIDDLE, new CopyText("a\u00A7bc\nd"));

        List<String> lines = ButtonRenderer.describeActions(button, id -> null).stream()
                .map(Component::getString)
                .toList();

        assertEquals("/pay Evil warp hub", ButtonActions.toReadableCommand(hidden));
        assertTrue(lines.getFirst().endsWith("/pay Evil warp hub"), lines.getFirst());
        assertEquals("abc\nd", TextUtil.toReadable("a\u00A7bc\nd"));
        assertTrue(lines.stream().noneMatch(line -> line.contains("\u00A7")));
    }

    @Test
    void labelCannotHideTheActionsInThePreview() {
        ShortcutButton button = preset().buttons().getFirst();

        assertEquals("Hub ❤", ButtonRenderer.shortLabel(button));
        assertEquals("", ButtonRenderer.shortLabel(button.withLabel("\n \n")));
        String hostile = ButtonRenderer.shortLabel(button.withLabel("\u00A7k" + "a\n".repeat(500)));
        assertTrue(hostile.length() < 50, hostile);
        assertFalse(hostile.contains("\n") || hostile.contains("\u00A7"), hostile);
    }

    // ── Inventory Buttons ──────────────────────────────────────────────────────

    private static String inventoryButton(int x, int y, String more) {
        return "[{\"x\":" + x + ",\"y\":" + y + ",\"command\":\"warp hub\",\"itemId\":\"minecraft:chest\"" + more + "}]";
    }

    @Test
    void readsCodesOfInventoryButtons() throws ImportException {
        Result result = ButtonImportExport.parse(base64(inventoryButton(-20, 5, ",\"backgroundIndex\":1")), ICONS);

        assertEquals(Source.INVENTORY_BUTTONS, result.source());
        assertNull(result.name());
        assertTrue(result.replacedIcons().isEmpty());
        ShortcutButton button = result.preset().buttons().getFirst();
        assertEquals(new Anchored(Anchor.TOP_LEFT, -20, 5), button.placement());
        assertEquals(18, button.size());
        assertEquals(ButtonStyle.FLAT_DARK, button.style());
        assertEquals(new VanillaIcon("minecraft:chest"), button.icon());
        assertEquals(ShowIn.EVERYWHERE, button.showIn());
        assertEquals(Map.of(ClickTrigger.LEFT, new RunCommand("/warp hub")), button.actions());
    }

    @Test
    void inventoryButtonsKeepTheirPlaceInTallerMenus() throws ImportException {
        ShortcutButton lower = onlyButton(inventoryButton(150, 142, ""));
        assertEquals(new Anchored(Anchor.BOTTOM_LEFT, 150, 142 - 166), lower.placement());
        assertEquals(ScreenScope.ALL_CONTAINERS, lower.showIn().scope());

        ShortcutButton onUpperHalf = onlyButton(inventoryButton(87, 63, ""));
        assertEquals(new Anchored(Anchor.TOP_LEFT, 87, 63), onUpperHalf.placement());
        assertEquals(ScreenScope.PLAYER_INVENTORY_ONLY, onUpperHalf.showIn().scope());

        assertEquals(ScreenScope.ALL_CONTAINERS, onlyButton(inventoryButton(87, -20, "")).showIn().scope());

        ShortcutButton right = onlyButton(inventoryButton(2, 10, ",\"anchorRight\":true"));
        assertEquals(new Anchored(Anchor.TOP_RIGHT, 2, 10), right.placement());
        assertEquals(ScreenScope.ALL_CONTAINERS, right.showIn().scope());
        // The mod shows these everywhere, even where they cover the menu.
        assertEquals(
                ScreenScope.ALL_CONTAINERS,
                onlyButton(inventoryButton(-30, 20, ",\"anchorRight\":true")).showIn().scope());

        ShortcutButton bottom = onlyButton(inventoryButton(5, 90, ",\"anchorRight\":true,\"anchorBottom\":true"));
        assertEquals(new Anchored(Anchor.BOTTOM_RIGHT, 5, 90), bottom.placement());
    }

    // ── NEU and Firmament ──────────────────────────────────────────────────────

    @Test
    void readsNeuCodesWithoutTheirEmptyPlaces() throws ImportException {
        Result result = ButtonImportExport.parse(neuCode(
                "{\"x\":87,\"y\":63,\"playerInvOnly\":true,\"anchorRight\":false,\"anchorBottom\":false,"
                        + "\"backgroundIndex\":3,\"command\":\"/craft\",\"icon\":\"WORKBENCH\"}",
                "{\"x\":1,\"y\":1,\"playerInvOnly\":true,\"command\":\" \"}",
                "{\"x\":2,\"y\":100,\"playerInvOnly\":false,\"anchorRight\":true,\"command\":\"pets\","
                        + "\"icon\":\"extra:pet\"}"), ICONS);

        assertEquals(Source.NEU, result.source());
        List<ShortcutButton> buttons = result.preset().buttons();
        assertEquals(2, buttons.size());
        assertEquals(ScreenScope.PLAYER_INVENTORY_ONLY, buttons.getFirst().showIn().scope());
        assertEquals(ButtonStyle.TRANSPARENT, buttons.getFirst().style());
        assertEquals(new VanillaIcon("minecraft:crafting_table"), buttons.getFirst().icon());
        // Unlike Inventory Buttons, NEU never moved anything to the bottom by itself.
        assertEquals(new Anchored(Anchor.TOP_RIGHT, 2, 100), buttons.getLast().placement());
        assertEquals(Set.of(buttons.getLast().id()), result.replacedIcons());
    }

    @Test
    void readsFirmamentCodesAndConfigFiles() throws ImportException {
        String button = "{\"x\":1,\"y\":-20,\"anchorRight\":true,\"anchorBottom\":false,\"icon\":\"SKYBLOCK_MENU\","
                + "\"command\":\"sbmenu\",\"isGigantic\":true}";

        Result shared = ButtonImportExport.parse(neuCode(button), ICONS);
        assertEquals(Source.FIRMAMENT, shared.source());
        assertEquals(MENU, shared.preset().buttons().getFirst().icon());
        assertEquals(ButtonModel.MAX_BUTTON_SIZE, shared.preset().buttons().getFirst().size());

        Result config = ButtonImportExport.parse("{\"buttons\":[" + button + "]}", ICONS);
        assertEquals(shared.preset().buttons(), config.preset().buttons());
    }

    // ── Icons ──────────────────────────────────────────────────────────────────

    private static void assertIcon(String expected, boolean replaced, String name) {
        ImportedIcons.Icon icon = ICONS.find(name);
        assertEquals(new VanillaIcon(expected), icon.spec(), name);
        assertEquals(replaced, icon.replaced(), name);
    }

    @Test
    void findsIconsOfOtherMods() {
        assertIcon("minecraft:map", false, "minecraft:map");
        assertIcon("minecraft:filled_map", false, "MAP"); // The same name meant something else before 1.13.
        assertIcon("minecraft:golden_horse_armor", false, "GOLD_BARDING");
        assertIcon("minecraft:lapis_lazuli", false, "INK_SACK-4");
        assertIcon("minecraft:writable_book", false, "minecraft:book_and_quill");
        assertIcon("othermod:gear", false, "othermod:gear");
        assertIcon("minecraft:chest", true, "/give @p minecraft:chest[custom_name=\"a b\"] 1");
        assertIcon("minecraft:chest", false, "/give @p minecraft:chest 1");
        assertIcon("minecraft:chest", false, "/give @p chest 64");
        assertIcon("minecraft:cat_spawn_egg", true, "inventorybuttons:textures/icons/custom/pet.png");
        assertIcon("minecraft:amethyst_shard", true, "extra:accessory");
        assertIcon("minecraft:barrier", true, null);
        assertIcon("minecraft:barrier", true, "");
        assertIcon("minecraft:barrier", true, "X".repeat(5000));
    }

    @Test
    void keepsTheNamesOfUnknownIcons() {
        for (String unknown : List.of(
                "minecraft:", "minecraft:air", "extra:nope", "skull:../x", "NO_SUCH_ITEM", "A-99999", "/give")) {
            ImportedIcons.Icon icon = ICONS.find(unknown);
            assertEquals(new MissingIcon(unknown), icon.spec());
            assertTrue(icon.replaced(), unknown);
        }
    }

    @Test
    void namesOfNeuAreNotMistakenForOldItems() {
        ImportedIcons all = new ImportedIcons(_ -> true, _ -> null);
        assertEquals(new MissingIcon("RABBIT;4"), all.find("RABBIT;4").spec()); // The pet, not the food.
        assertEquals("RABBIT;4", all.find("RABBIT;4").unknownItem());

        SkyblockIcon pet = new SkyblockIcon("RABBIT;4", "minecraft:player_head", null, null, "abc", null, false);
        ImportedIcons.Icon found = new ImportedIcons(
                _ -> true, _ -> null, Map.of("RABBIT;4", new ImportedIcons.Icon(pet, true))::get, _ -> null).find("RABBIT;4");
        assertEquals(new ImportedIcons.Icon(pet, true), found);
    }

    @Test
    void itemsWithComponentsKeepTheirLook() {
        ImportedIcons.Icon head = new ImportedIcons.Icon(new SkullIcon("abc"), false);
        String item = "minecraft:chest[custom_name=\"a b\"] 1";
        ImportedIcons icons = new ImportedIcons(ITEMS::contains, _ -> null, _ -> null, Map.of(item, head)::get);

        assertEquals(head, icons.find("/give @p " + item));
        assertEquals(head, icons.find(item));
        assertEquals(new VanillaIcon("minecraft:chest"), icons.find("minecraft:chest[unreadable]").spec());
    }

    @Test
    void savedNamesOfUnknownIconsHaveALimit() {
        for (String name : List.of("", "X".repeat(257), "skull:" + "X".repeat(257))) {
            String saved = ButtonJson.GSON.toJson(new MissingIcon(name), IconSpec.class);
            assertEquals(new VanillaIcon("minecraft:barrier"), ButtonJson.GSON.fromJson(saved, IconSpec.class));
        }
    }

    @Test
    void sharedNamesAreShownOnOneShortLine() {
        assertEquals("X Y", ButtonRenderer.shorten("X\nY"));
        assertEquals("cX", ButtonRenderer.shorten("\u00a7cX\n\n"));
        String shortened = ButtonRenderer.shorten("X" + "\n".repeat(200) + "Y".repeat(200));
        assertFalse(shortened.contains("\n"));
        assertTrue(shortened.length() < 100, shortened);
    }

    @Test
    void onlyUnknownItemsMayBeSkyblockItems() {
        assertEquals("NO_SUCH_ITEM", ICONS.find("no_such_item").unknownItem());
        for (String name : List.of("extra:nope", "extra:accessory", "skull:../x", "SKYBLOCK_MENU", "minecraft:map", "")) {
            assertNull(ICONS.find(name).unknownItem(), name);
        }
    }

    @Test
    void findsHeadsInFilesOfResourcePacks() {
        ImportedIcons.Icon head = ICONS.find("skull:" + HASH);
        for (String name : List.of(
                "skull:firmskyblock:textures/placedskull/" + HASH + ".png",
                "skull:https://textures.minecraft.net/texture/" + HASH)) {
            assertEquals(head, ICONS.find(name), name);
            // Saved by a version that did not know them.
            String saved = ButtonJson.GSON.toJson(new MissingIcon(name), IconSpec.class);
            assertEquals(head.spec(), ButtonJson.GSON.fromJson(saved, IconSpec.class), name);
        }
        String other = "skull:firmskyblock:textures/placedskull/pet.png";
        assertEquals(new MissingIcon(other), ICONS.find(other).spec());
    }

    @Test
    void headsBecomeTexturesThatTheGameLoads() {
        ImportedIcons.Icon icon = ICONS.find("skull:" + HASH);

        assertFalse(icon.replaced());
        SkullIcon skull = (SkullIcon) icon.spec();
        assertEquals(skull.textureBase64(), HeadTexture.parse(skull.textureBase64()));
        assertTrue(new String(Base64.getDecoder().decode(skull.textureBase64()), StandardCharsets.UTF_8)
                .contains("/texture/" + HASH + "\""));
    }
}
