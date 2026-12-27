package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockSlot;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.DockTarget;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ResolvedButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.ScreenGeometry;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.SnapGuide;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonLayout.SnapResult;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchor;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Anchored;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.DockEdge;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Docked;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MenuTitle;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ScreenScope;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShowIn;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ButtonLayoutTest {

    // Standard 1080p at GUI scale 3 (640x360) with player inventory (176x166) centered at (232, 97).
    private static final ScreenGeometry STANDARD_INVENTORY =
            new ScreenGeometry(640, 360, 232, 97, 176, 166, 0, 0, true);

    @Test
    void anchorsToAllFourContainerCorners() {
        List<ShortcutButton> buttons = List.of(
                anchored("tl", Anchor.TOP_LEFT, 0, -24, ScreenScope.ALL_CONTAINERS),
                anchored("tr", Anchor.TOP_RIGHT, 4, 0, ScreenScope.ALL_CONTAINERS),
                anchored("bl", Anchor.BOTTOM_LEFT, -24, -20, ScreenScope.ALL_CONTAINERS),
                anchored("br", Anchor.BOTTOM_RIGHT, 4, 4, ScreenScope.ALL_CONTAINERS));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, STANDARD_INVENTORY);
        assertEquals(4, resolved.size());

        // TOP_LEFT: (232 + 0, 97 - 24)
        assertEquals(232, resolved.get(0).x());
        assertEquals(73, resolved.get(0).y());

        // TOP_RIGHT: (232 + 176 + 4, 97 + 0)
        assertEquals(412, resolved.get(1).x());
        assertEquals(97, resolved.get(1).y());

        // BOTTOM_LEFT: (232 - 24, 97 + 166 - 20)
        assertEquals(208, resolved.get(2).x());
        assertEquals(243, resolved.get(2).y());

        // BOTTOM_RIGHT: (232 + 176 + 4, 97 + 166 + 4)
        assertEquals(412, resolved.get(3).x());
        assertEquals(267, resolved.get(3).y());
    }

    @Test
    void clampsButtonsInsideScreenBounds() {
        List<ShortcutButton> buttons = List.of(
                anchored("far_left", Anchor.TOP_LEFT, -500, 0, ScreenScope.ALL_CONTAINERS),
                anchored("far_right", Anchor.TOP_RIGHT, 500, 0, ScreenScope.ALL_CONTAINERS),
                anchored("far_top", Anchor.TOP_LEFT, 0, -500, ScreenScope.ALL_CONTAINERS),
                anchored("far_bottom", Anchor.BOTTOM_LEFT, 0, 500, ScreenScope.ALL_CONTAINERS));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, STANDARD_INVENTORY);

        assertEquals(ButtonLayout.SCREEN_MARGIN, resolved.get(0).x());
        assertEquals(640 - 20 - ButtonLayout.SCREEN_MARGIN, resolved.get(1).x());
        assertEquals(ButtonLayout.SCREEN_MARGIN, resolved.get(2).y());
        assertEquals(360 - 20 - ButtonLayout.SCREEN_MARGIN, resolved.get(3).y());
    }

    @Test
    void clampsGracefullyOnTinyScreen() {
        ScreenGeometry tiny = new ScreenGeometry(16, 16, 0, 0, 16, 16, 0, 0, true);
        List<ShortcutButton> buttons = List.of(
                anchored("big", Anchor.TOP_LEFT, -50, 50, ScreenScope.ALL_CONTAINERS));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, tiny);
        assertEquals(1, resolved.size());
        assertEquals(0, resolved.getFirst().x());
        assertEquals(0, resolved.getFirst().y());
    }

    @Test
    void screenScopeFiltersPlayerInventoryOnly() {
        List<ShortcutButton> buttons = List.of(
                anchored("all", Anchor.TOP_LEFT, 0, -24, ScreenScope.ALL_CONTAINERS),
                anchored("inv_only", Anchor.TOP_LEFT, 22, -24, ScreenScope.PLAYER_INVENTORY_ONLY));

        List<ResolvedButton> inInventory = ButtonLayout.resolve(buttons, STANDARD_INVENTORY);
        assertEquals(2, inInventory.size());

        ScreenGeometry chest = new ScreenGeometry(640, 360, 232, 69, 176, 222, 0, 0, false);
        List<ResolvedButton> inChest = ButtonLayout.resolve(buttons, chest);
        assertEquals(1, inChest.size());
        assertEquals("all", inChest.getFirst().button().id());
    }

    @Test
    void menuRulesLookForTheTitleInAnyCaseOrAsARegex() {
        ShowIn onlyStorage = new ShowIn(ScreenScope.ONLY_IN, List.of(
                MenuTitle.containing("ender chest"), MenuTitle.matching("^(large|jumbo) backpack")));
        assertTrue(onlyStorage.includes(false, "Ender Chest (3/9)"));
        assertTrue(onlyStorage.includes(false, "Jumbo Backpack (Slot #2)"));
        assertFalse(onlyStorage.includes(false, "Your Jumbo Backpack"));
        assertFalse(onlyStorage.includes(false, ""));
        assertFalse(onlyStorage.includes(true, null));

        ShowIn notStorage = new ShowIn(ScreenScope.NOT_IN, onlyStorage.menus());
        assertFalse(notStorage.includes(false, "Ender Chest (3/9)"));
        assertTrue(notStorage.includes(false, "Bazaar"));

        ShowIn inventory = new ShowIn(ScreenScope.ONLY_IN, List.of(MenuTitle.exactly(ShowIn.INVENTORY_TITLE)));
        assertTrue(inventory.includes(true, "Crafting"));
        assertTrue(inventory.includes(false, null)); // The editor's preview of any other menu.
    }

    @Test
    void aTitlePickedWithoutItsPageMatchesEveryPage() {
        for (String title : List.of("Auctions (1/2) Search", "Ender Chest (2/9)", "(1/3) Wardrobe")) {
            MenuTitle picked = MenuTitle.exactly(MenuTitle.withoutPage(title));
            assertTrue(picked.matches(title), title);
            assertTrue(picked.matches(title.replaceAll("\\d/", "7/")), title);
        }
        assertTrue(MenuTitle.containing("Chest (2/9)").matches("Ender Chest (2/9)"));
        assertFalse(MenuTitle.containing("Chest (2/9)").matches("Ender Chest (3/9)"));
    }

    @Test
    void aPickedMenuIsOnlyThatOne() {
        MenuTitle chest = MenuTitle.exactly("Chest");
        assertTrue(chest.matches("chest"));
        assertFalse(chest.matches("Large Chest"));
        assertFalse(chest.matches("Ender Chest (1/9)"));
        assertTrue(MenuTitle.containing("Chest").matches("Ender Chest (1/9)"));
        assertTrue(MenuTitle.exactly("Ender Chest (1/9)").matches("Ender Chest (1/9)"));
        assertFalse(MenuTitle.exactly("").matches(""));

        ShowIn inventory = new ShowIn(ScreenScope.ONLY_IN, List.of(MenuTitle.exactly(ShowIn.INVENTORY_TITLE)));
        assertFalse(inventory.includes(false, "Inventory Backup"));
    }

    @Test
    void aBrokenRegexMatchesNothing() {
        MenuTitle broken = MenuTitle.matching("(Bazaar");
        assertFalse(broken.isValid());
        assertFalse(broken.matches("(Bazaar"));
        assertTrue(MenuTitle.containing("(Bazaar").matches("Old (Bazaar)"));
        assertEquals("Ender Chest", MenuTitle.withoutPage("Ender Chest (2/9)"));
        assertEquals("Wardrobe", MenuTitle.withoutPage("(1/3) Wardrobe"));
    }

    @Test
    void layoutHidesButtonsByMenuTitle() {
        ShortcutButton button = docked("a", DockEdge.TOP, 0, 0, 20)
                .withShowIn(new ShowIn(ScreenScope.ONLY_IN, List.of(MenuTitle.containing("Bazaar"))));
        ScreenGeometry chest = new ScreenGeometry(640, 360, 232, 69, 176, 222, 0, 0, false);
        assertEquals(1, ButtonLayout.resolve(List.of(button), chest.withMenuTitle("Bazaar")).size());
        assertEquals(0, ButtonLayout.resolve(List.of(button), chest.withMenuTitle("Wardrobe")).size());
    }

    @Test
    void cacheReusesResultUntilGeometryOrRevisionChanges() {
        List<ShortcutButton> buttons = List.of(
                anchored("b1", Anchor.TOP_LEFT, 0, -24, ScreenScope.ALL_CONTAINERS));
        Preset preset = new Preset("p", "P", List.of(), buttons);
        ButtonLayout.Cache cache = new ButtonLayout.Cache();

        List<ResolvedButton> first = cache.getOrResolve(1L, preset, STANDARD_INVENTORY);
        List<ResolvedButton> second = cache.getOrResolve(1L, preset, STANDARD_INVENTORY);
        assertSame(first, second);

        // Shift container leftPos (e.g. Recipe Book opened)
        ScreenGeometry recipeBookOpen = new ScreenGeometry(640, 360, 309, 97, 176, 166, 0, 0, true);
        List<ResolvedButton> shifted = cache.getOrResolve(1L, preset, recipeBookOpen);
        assertNotSame(first, shifted);
        assertEquals(309, shifted.getFirst().x());

        // Bump store revision
        List<ResolvedButton> bumped = cache.getOrResolve(2L, preset, recipeBookOpen);
        assertNotSame(shifted, bumped);
    }

    @Test
    void presetMenusLimitAllOfItsButtons() {
        ShortcutButton everywhere = docked("a", DockEdge.TOP, 0, 0, 20);
        ShortcutButton wardrobe = docked("b", DockEdge.TOP, 0, 1, 20)
                .withShowIn(new ShowIn(ScreenScope.ONLY_IN, List.of(MenuTitle.containing("Wardrobe"))));
        ShowIn storage = new ShowIn(
                ScreenScope.ONLY_IN, List.of(MenuTitle.containing("Bazaar"), MenuTitle.containing("Wardrobe")));
        Preset preset = new Preset("p", "P", List.of(), List.of(everywhere, wardrobe)).withShowIn(storage);
        ScreenGeometry chest = new ScreenGeometry(640, 360, 232, 69, 176, 222, 0, 0, false);
        ButtonLayout.Cache cache = new ButtonLayout.Cache();

        assertEquals(1, cache.getOrResolve(1L, preset, chest.withMenuTitle("Bazaar")).size());
        assertEquals(2, cache.getOrResolve(1L, preset, chest.withMenuTitle("Wardrobe")).size());
        assertEquals(0, cache.getOrResolve(1L, preset, chest.withMenuTitle("Auction House")).size());
        assertEquals(0, cache.getOrResolve(1L, preset, STANDARD_INVENTORY).size());
    }

    @Test
    void hitTestReturnsTopmostMatchingButtonAndRespectsBounds() {
        ShortcutButton bottom = anchored("bottom", Anchor.TOP_LEFT, 0, 0, ScreenScope.ALL_CONTAINERS);
        ShortcutButton top = anchored("top", Anchor.TOP_LEFT, 10, 0, ScreenScope.ALL_CONTAINERS);
        List<ResolvedButton> resolved = ButtonLayout.resolve(List.of(bottom, top), STANDARD_INVENTORY);

        // Overlap zone [242, 252) -> topmost wins
        assertEquals("top", ButtonLayout.hitTest(resolved, 245, 105).button().id());
        // Left-only zone [232, 242) -> bottom wins
        assertEquals("bottom", ButtonLayout.hitTest(resolved, 232, 97).button().id());
        // Exclusive outer edge -> null
        assertNull(ButtonLayout.hitTest(resolved, 262, 105));
        assertNull(ButtonLayout.hitTest(resolved, 235, 117));
    }

    @Test
    void dockedStripsAutoSpaceAlongAllFourEdgesAndRespectOrder() {
        List<ShortcutButton> buttons = List.of(
                docked("top_second", DockEdge.TOP, 0, 2, 20),
                docked("top_first", DockEdge.TOP, 0, 0, 24),
                docked("bottom_0", DockEdge.BOTTOM, 0, 0, 20),
                docked("left_0", DockEdge.LEFT, 0, 0, 20),
                docked("left_1", DockEdge.LEFT, 0, 1, 20),
                docked("right_0", DockEdge.RIGHT, 0, 0, 20));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, STANDARD_INVENTORY);
        assertEquals(6, resolved.size());

        // Input order is preserved in output, while coordinates follow docked order.
        ResolvedButton topSecond = resolved.get(0);
        ResolvedButton topFirst = resolved.get(1);
        assertEquals(232, topFirst.x());
        assertEquals(97 - ButtonLayout.DEFAULT_EDGE_GAP - 24, topFirst.y());
        assertEquals(232 + 24 + ButtonLayout.DEFAULT_STRIP_GAP, topSecond.x());
        // Smaller button in the same TOP strip aligns its bottom edge with the strip.
        assertEquals(97 - ButtonLayout.DEFAULT_EDGE_GAP - 20, topSecond.y());

        ResolvedButton bottom0 = resolved.get(2);
        assertEquals(232, bottom0.x());
        assertEquals(97 + 166 + ButtonLayout.DEFAULT_EDGE_GAP, bottom0.y());

        ResolvedButton left0 = resolved.get(3);
        ResolvedButton left1 = resolved.get(4);
        assertEquals(232 - ButtonLayout.DEFAULT_EDGE_GAP - 20, left0.x());
        assertEquals(97, left0.y());
        assertEquals(left0.x(), left1.x());
        assertEquals(97 + 20 + ButtonLayout.DEFAULT_STRIP_GAP, left1.y());

        ResolvedButton right0 = resolved.get(5);
        assertEquals(232 + 176 + ButtonLayout.DEFAULT_EDGE_GAP, right0.x());
        assertEquals(97, right0.y());
    }

    @Test
    void dockedStripMultipleGroupsStackOutward() {
        List<ShortcutButton> buttons = List.of(
                docked("top_g0", DockEdge.TOP, 0, 0, 20),
                docked("top_g1", DockEdge.TOP, 1, 0, 20),
                docked("left_g0", DockEdge.LEFT, 0, 0, 20),
                docked("left_g1", DockEdge.LEFT, 1, 0, 20));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, STANDARD_INVENTORY);

        int topG0Y = 97 - ButtonLayout.DEFAULT_EDGE_GAP - 20;
        assertEquals(topG0Y, resolved.get(0).y());
        assertEquals(topG0Y - 20 - ButtonLayout.DEFAULT_STRIP_GAP, resolved.get(1).y());

        int leftG0X = 232 - ButtonLayout.DEFAULT_EDGE_GAP - 20;
        assertEquals(leftG0X, resolved.get(2).x());
        assertEquals(leftG0X - 20 - ButtonLayout.DEFAULT_STRIP_GAP, resolved.get(3).x());
    }

    @Test
    void recipeBookAvoidanceShiftsLeftButtonsOnly() {
        // Wide screen so shifted left buttons don't clamp against the left edge.
        ScreenGeometry withBook = new ScreenGeometry(960, 540, 469, 187, 176, 166, 177, 0, true);
        List<ShortcutButton> buttons = List.of(
                docked("dock_left", DockEdge.LEFT, 0, 0, 20),
                anchored("anchor_left", Anchor.TOP_LEFT, -24, 0, ScreenScope.ALL_CONTAINERS),
                docked("dock_top", DockEdge.TOP, 0, 0, 20),
                anchored("anchor_top", Anchor.TOP_LEFT, 0, -24, ScreenScope.ALL_CONTAINERS),
                docked("dock_right", DockEdge.RIGHT, 0, 0, 20));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, withBook);

        assertEquals(469 - 177 - ButtonLayout.DEFAULT_EDGE_GAP - 20, resolved.get(0).x());
        assertEquals(469 - 24 - 177, resolved.get(1).x());
        // Top and right buttons stay aligned with the shifted container, not pushed left.
        assertEquals(469, resolved.get(2).x());
        assertEquals(469, resolved.get(3).x());
        assertEquals(469 + 176 + ButtonLayout.DEFAULT_EDGE_GAP, resolved.get(4).x());
    }

    @Test
    void effectsColumnAvoidanceShiftsRightButtonsOnly() {
        ScreenGeometry withEffects = new ScreenGeometry(960, 540, 392, 187, 176, 166, 0, 122, true);
        List<ShortcutButton> buttons = List.of(
                docked("dock_right", DockEdge.RIGHT, 0, 0, 20),
                anchored("anchor_right", Anchor.TOP_RIGHT, 4, 0, ScreenScope.ALL_CONTAINERS),
                docked("dock_top", DockEdge.TOP, 0, 0, 20),
                docked("dock_left", DockEdge.LEFT, 0, 0, 20));

        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, withEffects);

        assertEquals(392 + 176 + 122 + ButtonLayout.DEFAULT_EDGE_GAP, resolved.get(0).x());
        assertEquals(392 + 176 + 4 + 122, resolved.get(1).x());
        assertEquals(392, resolved.get(2).x());
        assertEquals(392 - ButtonLayout.DEFAULT_EDGE_GAP - 20, resolved.get(3).x());
    }

    @Test
    void creativeTabsPushButtonsAboveAndBelowOutward() {
        ScreenGeometry creative = new ScreenGeometry(640, 360, 222, 112, 195, 136, 0, 0, 28, false);
        List<ResolvedButton> resolved = ButtonLayout.resolve(
                List.of(
                        docked("top", DockEdge.TOP, 0, 0, 20),
                        docked("bottom", DockEdge.BOTTOM, 0, 0, 20),
                        docked("left", DockEdge.LEFT, 0, 0, 20),
                        anchored("above", Anchor.TOP_LEFT, 40, -24, ScreenScope.ALL_CONTAINERS),
                        anchored("below", Anchor.BOTTOM_LEFT, 40, 4, ScreenScope.ALL_CONTAINERS),
                        anchored("inside", Anchor.TOP_LEFT, 40, 10, ScreenScope.ALL_CONTAINERS),
                        anchored("beside_tabs", Anchor.TOP_LEFT, -30, -24, ScreenScope.ALL_CONTAINERS)),
                creative);

        assertEquals(112 - 28 - ButtonLayout.DEFAULT_EDGE_GAP - 20, resolved.get(0).y());
        assertEquals(112 + 136 + 28 + ButtonLayout.DEFAULT_EDGE_GAP, resolved.get(1).y());
        assertEquals(112, resolved.get(2).y());
        assertEquals(112 - 28 - 24, resolved.get(3).y());
        assertEquals(112 + 136 + 28 + 4, resolved.get(4).y());
        assertEquals(122, resolved.get(5).y());
        assertEquals(88, resolved.get(6).y());
    }

    @Test
    void slotSizedGridLinesUpWithTheSlotColumns() {
        // Container at (232, 97), first slot at +7.
        SnapResult slot = ButtonLayout.computeSnap(259, 60, 20, STANDARD_INVENTORY, List.of(), 18, 0);
        assertEquals(232 + 7 + 18, slot.x());
        assertEquals(97 + 7 - 36, slot.y());
        SnapResult pixels = ButtonLayout.computeSnap(259, 60, 20, STANDARD_INVENTORY, List.of(), 8, 0);
        assertEquals(232 + 24, pixels.x());
        assertTrue(pixels.guides().isEmpty());
    }

    @Test
    void computeSnapAlignsToContainerAndSiblingButtonsWithGuides() {
        ShortcutButton siblingBtn = anchored("sib", Anchor.TOP_LEFT, 0, -48, ScreenScope.ALL_CONTAINERS);
        List<ResolvedButton> siblings = ButtonLayout.resolve(List.of(siblingBtn), STANDARD_INVENTORY);
        // Sibling is at (232, 49), size=20. Adjacent right with 2px gap is x=254, y=49.
        SnapResult snapped = ButtonLayout.computeSnap(256, 51, 20, STANDARD_INVENTORY, siblings, 0, 4);

        assertEquals(254, snapped.x());
        assertEquals(49, snapped.y());
        assertEquals(2, snapped.guides().size());
        assertTrue(snapped.guides().contains(new SnapGuide(true, 254)));
        assertTrue(snapped.guides().contains(new SnapGuide(false, 49)));

        // Snapping directly to container top edge gap (topPos=97, gap=4 -> y=73, guide=93)
        SnapResult toContainer = ButtonLayout.computeSnap(234, 75, 20, STANDARD_INVENTORY, List.of(), 0, 4);
        assertEquals(232, toContainer.x());
        assertEquals(73, toContainer.y());
        assertTrue(toContainer.guides().contains(new SnapGuide(true, 232)));
        assertTrue(toContainer.guides().contains(new SnapGuide(false, 93)));
    }

    @Test
    void computeSnapAppliesGridAndLeavesNoGuidesWhenFarFromTargets() {
        // Container left=232, top=97. Pick a spot far from any edge/center/sibling.
        SnapResult snapped = ButtonLayout.computeSnap(101, 43, 20, STANDARD_INVENTORY, List.of(), 4, 4);

        // Relative to (232, 97): dx=-131 -> rounds to -132 => x=100; dy=-54 -> rounds to -52 => y=45.
        assertEquals(100, snapped.x());
        assertEquals(45, snapped.y());
        assertTrue(snapped.guides().isEmpty());
    }

    @Test
    void dockTargetPicksTheClosestEdge() {
        // Container spans (232, 97) to (408, 263); a 20px button's first row is centered 14px outside.
        assertDocks(DockEdge.TOP, 0, 0, ButtonLayout.findDockTarget(260, 83, 20, List.of(), STANDARD_INVENTORY));
        assertDocks(DockEdge.BOTTOM, 0, 0, ButtonLayout.findDockTarget(260, 277, 20, List.of(), STANDARD_INVENTORY));
        assertDocks(DockEdge.LEFT, 0, 0, ButtonLayout.findDockTarget(218, 150, 20, List.of(), STANDARD_INVENTORY));
        assertDocks(DockEdge.RIGHT, 0, 0, ButtonLayout.findDockTarget(422, 150, 20, List.of(), STANDARD_INVENTORY));

        assertNull(ButtonLayout.findDockTarget(320, 180, 20, List.of(), STANDARD_INVENTORY)); // Over the slots
        assertNull(ButtonLayout.findDockTarget(260, 40, 20, List.of(), STANDARD_INVENTORY)); // Far above
        assertNull(ButtonLayout.findDockTarget(218, 83, 20, List.of(), STANDARD_INVENTORY)); // Past the corner
    }

    @Test
    void dockTargetFindsTheIndexInARowAndOffersANewRow() {
        List<ShortcutButton> others = List.of(
                docked("first", DockEdge.TOP, 3, 5, 20),
                docked("second", DockEdge.TOP, 3, 9, 20));

        // The row's buttons are centered at x = 242 and 264.
        assertDocks(DockEdge.TOP, 0, 0, ButtonLayout.findDockTarget(236, 83, 20, others, STANDARD_INVENTORY));
        assertDocks(DockEdge.TOP, 0, 1, ButtonLayout.findDockTarget(253, 83, 20, others, STANDARD_INVENTORY));
        assertDocks(DockEdge.TOP, 0, 2, ButtonLayout.findDockTarget(300, 83, 20, others, STANDARD_INVENTORY));
        assertDocks(DockEdge.TOP, 1, 0, ButtonLayout.findDockTarget(300, 61, 20, others, STANDARD_INVENTORY));
    }

    @Test
    void dockTargetCountsButtonsHiddenOnThisScreen() {
        ScreenGeometry chest = new ScreenGeometry(640, 360, 232, 69, 176, 222, 0, 0, false);
        List<ShortcutButton> others = List.of(
                docked("hidden_row", DockEdge.TOP, 0, 0, 20).withShowIn(new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of())),
                docked("hidden_first", DockEdge.TOP, 1, 0, 20).withShowIn(new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of())),
                docked("shown", DockEdge.TOP, 1, 1, 20),
                docked("hidden_last", DockEdge.TOP, 1, 2, 20).withShowIn(new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of())));

        // Only "shown" is visible, centered at x = 242 in the row closest to the chest.
        assertDocks(DockEdge.TOP, 1, 1, ButtonLayout.findDockTarget(236, 55, 20, others, chest));
        assertDocks(DockEdge.TOP, 1, 2, ButtonLayout.findDockTarget(300, 55, 20, others, chest));
        assertDocks(DockEdge.TOP, 2, 0, ButtonLayout.findDockTarget(300, 33, 20, others, chest));
    }

    @Test
    void dockSlotsFollowTheLastButtonOnEachEdge() {
        List<DockSlot> empty = ButtonLayout.dockSlots(List.of(), 20, STANDARD_INVENTORY);
        assertEquals(
                List.of(
                        new DockSlot(DockEdge.TOP, 0, 232, 73, 20),
                        new DockSlot(DockEdge.BOTTOM, 0, 232, 267, 20),
                        new DockSlot(DockEdge.LEFT, 0, 208, 97, 20),
                        new DockSlot(DockEdge.RIGHT, 0, 412, 97, 20)),
                empty);

        List<ShortcutButton> one = List.of(docked("a", DockEdge.TOP, 3, 5, 20));
        assertEquals(
                new DockSlot(DockEdge.TOP, 0, 254, 73, 20),
                ButtonLayout.dockSlots(one, 20, STANDARD_INVENTORY).getFirst());
    }

    @Test
    void fullRowMovesTheDockSlotToTheNextRow() {
        List<ShortcutButton> buttons = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            buttons.add(docked("b" + i, DockEdge.TOP, 0, i, 20));
        }
        assertEquals(
                new DockSlot(DockEdge.TOP, 1, 232, 51, 20),
                ButtonLayout.dockSlots(buttons, 20, STANDARD_INVENTORY).getFirst());
    }

    @Test
    void dockSlotsSkipHiddenRowsAndCoveredPlaces() {
        ScreenGeometry chest = new ScreenGeometry(640, 360, 232, 69, 176, 222, 0, 0, false);
        List<ShortcutButton> buttons = List.of(
                docked("hidden", DockEdge.TOP, 0, 0, 20).withShowIn(new ShowIn(ScreenScope.PLAYER_INVENTORY_ONLY, List.of())),
                anchored("on_bottom_slot", Anchor.BOTTOM_LEFT, 5, 5, ScreenScope.ALL_CONTAINERS));
        List<DockSlot> slots = ButtonLayout.dockSlots(buttons, 20, chest);
        assertEquals(new DockSlot(DockEdge.TOP, 1, 232, 45, 20), slots.getFirst());
        assertTrue(slots.stream().noneMatch(slot -> slot.edge() == DockEdge.BOTTOM));
    }

    @Test
    void newRowMarkerMatchesWhereTheButtonLands() {
        DockTarget target = ButtonLayout.findDockTarget(422, 150, 20, List.of(), STANDARD_INVENTORY);
        ResolvedButton landed = ButtonLayout.resolve(
                        List.of(docked("b", DockEdge.RIGHT, 0, 0, 20)),
                        STANDARD_INVENTORY)
                .getFirst();
        assertEquals(landed.x(), target.markerX());
        assertEquals(landed.y(), target.markerY());
        assertEquals(landed.width(), target.markerW());
        assertEquals(landed.height(), target.markerH());
    }

    // 1080p at GUI scale 4 with a double chest, which leaves room for one row above it.
    private static final ScreenGeometry SHORT_CHEST = new ScreenGeometry(480, 270, 152, 24, 176, 222, 0, 0, false);

    @Test
    void rowsWithoutRoomOutwardContinueTheLastRow() {
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.TOP, 0, 8);
        buttons.addAll(dockedRow("b", DockEdge.TOP, 1, 3));
        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, SHORT_CHEST);

        assertNoOverlap(resolved);
        assertEquals(152, resolved.getFirst().x());
        assertEquals(resolved.getFirst().y(), resolved.get(8).y());
        assertEquals(152 + 8 * 22, resolved.get(8).x());
    }

    @Test
    void aFullLineMovesBackInsteadOfPilingUpAtTheScreenEdge() {
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.TOP, 0, 8);
        buttons.addAll(dockedRow("b", DockEdge.TOP, 1, 8));
        buttons.addAll(dockedRow("c", DockEdge.TOP, 2, 3));
        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, SHORT_CHEST);

        assertNoOverlap(resolved);
        assertEquals(480 - ButtonLayout.SCREEN_MARGIN - 20, resolved.getLast().x());
    }

    @Test
    void longColumnsContinueInANewOneFurtherOut() {
        for (DockEdge edge : List.of(DockEdge.LEFT, DockEdge.RIGHT)) {
            List<ResolvedButton> resolved = ButtonLayout.resolve(dockedRow("a", edge, 0, 14), SHORT_CHEST);
            assertNoOverlap(resolved);
            // 11 buttons fit between y = 24 and the bottom margin.
            assertEquals(resolved.getFirst().x(), resolved.get(10).x());
            assertEquals(edge == DockEdge.LEFT ? 106 : 354, resolved.get(11).x());
            assertEquals(24, resolved.get(11).y());
        }
    }

    @Test
    void movedRowsCanStillBeDroppedOnAndAddedTo() {
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.TOP, 0, 8);
        buttons.addAll(dockedRow("b", DockEdge.TOP, 1, 2));

        // Row 1 continues at x = 328, so its buttons are centered at 338 and 360.
        assertDocks(DockEdge.TOP, 0, 3, ButtonLayout.findDockTarget(220, 12, 20, buttons, SHORT_CHEST));
        assertDocks(DockEdge.TOP, 1, 0, ButtonLayout.findDockTarget(330, 12, 20, buttons, SHORT_CHEST));
        assertDocks(DockEdge.TOP, 1, 2, ButtonLayout.findDockTarget(370, 12, 20, buttons, SHORT_CHEST));

        // The + adds to the unfinished row instead of starting another one.
        assertEquals(
                new DockSlot(DockEdge.TOP, 1, 372, 2, 20),
                ButtonLayout.nextSlot(DockEdge.TOP, buttons, 20, SHORT_CHEST));
    }

    @Test
    void dropPositionInAContinuedColumnCountsTheWholeRow() {
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.RIGHT, 0, 13);
        assertDocks(DockEdge.RIGHT, 0, 12, ButtonLayout.findDockTarget(364, 50, 20, buttons, SHORT_CHEST));
    }

    @Test
    void screenTopKeepsButtonsBelowTheToolbar() {
        ScreenGeometry editor = STANDARD_INVENTORY.withScreenTop(26);
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.TOP, 0, 8);
        for (int row = 1; row < 5; row++) {
            buttons.addAll(dockedRow("r" + row, DockEdge.TOP, row, 2));
        }
        buttons.add(anchored("free", Anchor.TOP_LEFT, -60, -500, ScreenScope.ALL_CONTAINERS));
        List<ResolvedButton> resolved = ButtonLayout.resolve(buttons, editor);

        assertNoOverlap(resolved);
        assertTrue(resolved.stream().allMatch(button -> button.y() >= 28));
        assertEquals(28, ButtonLayout.computeSnap(300, 5, 20, editor, List.of(), 0, 0).y());
    }

    @Test
    void dockDepthIsTheSpaceTheRowsTakeUp() {
        assertEquals(2, ButtonLayout.dockDepth(List.of(), DockEdge.TOP, STANDARD_INVENTORY));
        List<ShortcutButton> buttons = dockedRow("a", DockEdge.TOP, 0, 3);
        assertEquals(24, ButtonLayout.dockDepth(buttons, DockEdge.TOP, STANDARD_INVENTORY));
        buttons.add(docked("big", DockEdge.TOP, 4, 0, 32));
        assertEquals(58, ButtonLayout.dockDepth(buttons, DockEdge.TOP, STANDARD_INVENTORY));
    }

    private static List<ShortcutButton> dockedRow(String id, DockEdge edge, int group, int count) {
        List<ShortcutButton> row = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            row.add(docked(id + i, edge, group, i, 20));
        }
        return row;
    }

    private static void assertNoOverlap(List<ResolvedButton> buttons) {
        for (int i = 0; i < buttons.size(); i++) {
            for (int j = i + 1; j < buttons.size(); j++) {
                ResolvedButton a = buttons.get(i);
                ResolvedButton b = buttons.get(j);
                assertTrue(
                        a.x() + a.width() <= b.x() || b.x() + b.width() <= a.x()
                                || a.y() + a.height() <= b.y() || b.y() + b.height() <= a.y(),
                        () -> a + " overlaps " + b);
            }
        }
    }

    @Test
    void reanchorKeepsTheOnScreenPosition() {
        Anchored original = new Anchored(Anchor.TOP_LEFT, 12, -24);
        for (Anchor anchor : Anchor.values()) {
            Anchored moved = ButtonLayout.reanchor(original, anchor, STANDARD_INVENTORY);
            assertEquals(anchor, moved.anchor());
            assertEquals(244, ButtonLayout.anchorX(anchor, STANDARD_INVENTORY) + moved.offsetX());
            assertEquals(73, ButtonLayout.anchorY(anchor, STANDARD_INVENTORY) + moved.offsetY());
        }
    }

    private static void assertDocks(DockEdge edge, int row, int index, DockTarget target) {
        assertEquals(edge, target.edge());
        assertEquals(row, target.row());
        assertEquals(index, target.index());
    }

    @Test
    void toNearestAnchorPicksClosestCornerAndRoundTrips() {
        // STANDARD_INVENTORY center is (232 + 88 = 320, 97 + 83 = 180)
        Anchored tl = ButtonLayout.toNearestAnchor(210, 73, 20, STANDARD_INVENTORY);
        assertEquals(Anchor.TOP_LEFT, tl.anchor());
        assertEquals(-22, tl.offsetX());
        assertEquals(-24, tl.offsetY());

        Anchored tr = ButtonLayout.toNearestAnchor(412, 97, 20, STANDARD_INVENTORY);
        assertEquals(Anchor.TOP_RIGHT, tr.anchor());
        assertEquals(4, tr.offsetX());
        assertEquals(0, tr.offsetY());

        Anchored bl = ButtonLayout.toNearestAnchor(208, 250, 20, STANDARD_INVENTORY);
        assertEquals(Anchor.BOTTOM_LEFT, bl.anchor());

        Anchored br = ButtonLayout.toNearestAnchor(412, 267, 20, STANDARD_INVENTORY);
        assertEquals(Anchor.BOTTOM_RIGHT, br.anchor());
    }

    @Test
    void toNearestAnchorRoundTripsWithSidePanelsOpen() {
        ScreenGeometry panels = new ScreenGeometry(960, 540, 469, 187, 176, 166, 177, 122, true);
        assertLandsAt(200, 200, 200, panels); // Left of the Recipe Book
        assertLandsAt(800, 200, 800, panels); // Right of the effects
        assertLandsAt(400, 100, 400, panels); // Above both
        assertLandsAt(500, 200, 500, panels); // Over the container

        // Positions on top of a panel move just past it.
        assertLandsAt(400, 200, 469 - 177 - 20, panels);
        assertLandsAt(660, 200, 469 + 176 + 122, panels);
    }

    @Test
    void draggingKeepsOnlyACornerTheUserPicked() {
        ScreenGeometry geometry = STANDARD_INVENTORY;
        Anchored free = new Anchored(Anchor.TOP_LEFT, 0, -24);
        assertEquals(Anchor.BOTTOM_RIGHT, ButtonLayout.moveTo(free, 420, 270, 20, geometry).anchor());

        Anchored picked = ButtonLayout.reanchor(free, Anchor.TOP_RIGHT, geometry);
        assertTrue(picked.cornerPicked());
        Anchored moved = ButtonLayout.moveTo(picked, 200, 270, 20, geometry);
        assertEquals(Anchor.TOP_RIGHT, moved.anchor());
        assertTrue(moved.cornerPicked());
        assertEquals(200, ButtonLayout.anchorX(moved.anchor(), geometry) + moved.offsetX());
        assertEquals(270, ButtonLayout.anchorY(moved.anchor(), geometry) + moved.offsetY());
    }

    private static void assertLandsAt(int x, int y, int expectedX, ScreenGeometry geometry) {
        Anchored placement = ButtonLayout.toNearestAnchor(x, y, 20, geometry);
        ResolvedButton landed = ButtonLayout.resolve(
                        List.of(anchored("b", placement.anchor(), placement.offsetX(), placement.offsetY(),
                                ScreenScope.ALL_CONTAINERS)),
                        geometry)
                .getFirst();
        assertEquals(expectedX, landed.x());
        assertEquals(y, landed.y());
    }

    private static ShortcutButton docked(String id, DockEdge edge, int group, int order, int size) {
        return new ShortcutButton(
                id,
                id,
                new Docked(edge, group, order, 0, 0),
                size,
                new VanillaIcon("minecraft:stone"),
                ButtonStyle.VANILLA,
                ShowIn.EVERYWHERE,
                Map.of());
    }

    private static ShortcutButton anchored(
            String id, Anchor anchor, int offsetX, int offsetY, ScreenScope scope) {
        return new ShortcutButton(
                id,
                id,
                new Anchored(anchor, offsetX, offsetY),
                ButtonModel.DEFAULT_BUTTON_SIZE,
                new VanillaIcon("minecraft:stone"),
                ButtonStyle.VANILLA,
                new ShowIn(scope, List.of()),
                Map.of());
    }
}
