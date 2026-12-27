package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry.Group;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class IconFilterTest {

    private static final Group TOOLS = new Group("tools", Component.literal("Tools"));
    private static final Group PETS = new Group("pets", Component.literal("Pets"));
    private static final Group EMPTY = new Group("empty", Component.literal("Empty"));
    private static final List<Group> GROUPS = List.of(TOOLS, EMPTY, PETS);

    private static final List<IconEntry> ENTRIES = List.of(
            entry("wolf", PETS, 2), entry("axe", TOOLS, 2), entry("bee", PETS, 1), entry("drill", TOOLS, 1),
            entry("ape", PETS, 2));

    private final IconFilter filter = new IconFilter(false);

    private static IconEntry entry(String name, Group group, int rank) {
        return new IconEntry(name, name, name, VanillaIcon.DEFAULT, group, rank);
    }

    private String show(String query) {
        return filter.apply(ENTRIES, GROUPS, query).stream()
                .map(section -> section.group().id() + section.entries().stream().map(entry -> entry.id).toList())
                .collect(Collectors.joining(" "));
    }

    @Test
    void sortsWithinEachGroup() {
        assertEquals("tools[axe, drill] pets[ape, bee, wolf]", show(""));
        filter.setByRank(true);
        assertEquals("tools[drill, axe] pets[bee, ape, wolf]", show(""));
        filter.setByRank(false);
        assertEquals("tools[axe, drill] pets[ape, bee, wolf]", show(""));
    }

    @Test
    void searchLeavesOutEmptyGroups() {
        assertEquals("tools[axe] pets[ape, bee]", show("e").replace(", wolf", ""));
        assertEquals("pets[wolf]", show("wolf"));
        assertEquals("", show("nothing"));
    }

    @Test
    void showsOnlyTheChosenGroups() {
        filter.toggle(PETS, GROUPS);
        assertEquals("pets[ape, bee, wolf]", show(""));
        assertEquals("", show("axe"));
        assertEquals(List.of(PETS), filter.chosen(GROUPS));

        filter.toggle(TOOLS, GROUPS);
        assertEquals(List.of(TOOLS, PETS), filter.chosen(GROUPS));
        filter.toggle(TOOLS, GROUPS);
        filter.toggle(PETS, GROUPS);
        assertTrue(filter.showsAll());
        assertEquals("tools[axe, drill] pets[ape, bee, wolf]", show(""));
    }

    @Test
    void choosingEveryGroupShowsAll() {
        GROUPS.forEach(group -> filter.toggle(group, GROUPS));
        assertTrue(filter.showsAll());
    }

    @Test
    void forgetsGroupsThatNoLongerExist() {
        filter.toggle(PETS, GROUPS);
        List<Group> fewer = List.of(TOOLS, EMPTY);
        filter.toggle(TOOLS, fewer);
        assertEquals(List.of(TOOLS), filter.chosen(GROUPS));
    }

    @Test
    void showsAllWhenNoChosenGroupExistsAnymore() {
        filter.toggle(PETS, GROUPS);
        List<IconEntry> tools = List.of(entry("axe", TOOLS, 1));
        assertEquals(1, filter.apply(tools, List.of(TOOLS, EMPTY), "").size());
        assertTrue(filter.showsAll());
    }

    @Test
    void sortsAgainWhenTheListChanges() {
        show("");
        List<IconEntry> changed = List.of(entry("cat", PETS, 1));
        assertEquals("cat", filter.apply(changed, GROUPS, "").getFirst().entries().getFirst().id);
    }
}
