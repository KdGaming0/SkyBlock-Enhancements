package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry.Group;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconFilter.Section;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class IconSearchTest {

    private static final Group OTHER = new Group("other", Component.literal("Other"));
    private static final Group WEAPONS = new Group("weapons", Component.literal("Weapons"));

    private static final List<Section> SECTIONS = List.of(
            section(OTHER, "Atomic Potato", "Enchanted Diamond Block", "Enchanted Diamond", "Diamond",
                    "Personal Deletor 7000", "Jalapeño Book", "God Potion"),
            section(WEAPONS, "Aspect of the Dragons", "Aspect of the End", "Aspect of the Void", "Dark Claymore",
                    "Giant's Sword", "Frogs", "Hyperion", "Wither Cloak Sword"));

    private static Section section(Group group, String... names) {
        return new Section(group, Arrays.stream(names)
                .map(name -> new IconEntry(
                        name.toUpperCase(Locale.ROOT).replace(' ', '_'), name, name.toLowerCase(Locale.ROOT),
                        VanillaIcon.DEFAULT, group, 0))
                .toList());
    }

    private static List<String> find(String query) {
        return IconSearch.find(SECTIONS, query).stream()
                .flatMap(section -> section.entries().stream())
                .map(entry -> entry.name)
                .toList();
    }

    @Test
    void findsNamesByTheirFirstLetters() {
        assertEquals(List.of("Aspect of the Void"), find("aotv"));
        assertEquals(List.of("Aspect of the End"), find("AOTE"));
        assertEquals(List.of("Aspect of the Dragons", "Aspect of the End", "Aspect of the Void"), find("aot"));
        assertEquals("Enchanted Diamond Block", find("edb").getFirst());
        assertEquals(List.of("Personal Deletor 7000"), find("pd7"));
        assertEquals(List.of("Dark Claymore"), find("dc"));
        assertEquals("Giant's Sword", find("gs").getFirst()); // Before the end of Frogs.
    }

    @Test
    void firstLettersCanBeSwapped() {
        assertEquals(List.of("Aspect of the Void"), find("atov"));
        assertEquals(List.of("Aspect of the End"), find("atoe"));
        assertEquals(List.of("Aspect of the End"), find("aoet"));
        assertEquals(List.of(), find("eota"));
    }

    @Test
    void wordsCanBeInAnyOrderAndCutOff() {
        assertEquals(List.of("Wither Cloak Sword"), find("sword wither"));
        assertEquals(List.of("Dark Claymore"), find("clay dark"));
        assertEquals(List.of("Dark Claymore"), find("darkclay"));
        assertEquals(List.of("God Potion"), find("  godpot "));
        assertEquals(List.of(), find("dark sword"));
    }

    @Test
    void theClosestNameComesFirst() {
        assertEquals(List.of("Diamond", "Enchanted Diamond Block", "Enchanted Diamond"), find("diamond"));
        assertEquals("Aspect of the End", find("end").getFirst()); // From the second group.
    }

    @Test
    void accentsAndSignsDoNotMatter() {
        assertEquals(List.of("Jalapeño Book"), find("jalapeno"));
        assertEquals(List.of("Giant's Sword"), find("giants sword"));
        assertEquals(List.of("Giant's Sword"), find("giant's"));
        assertEquals(List.of("Aspect of the End"), find("aspect_of_the_end"));
        assertArrayEquals(new String[] {"titanium", "drill", "dr", "x655"}, IconSearch.words("Titanium Drill DR-X655"));
        assertEquals(15, find(" -").size());
    }

    @Test
    void typosOnlyCountIfNothingElseMatches() {
        assertEquals(List.of("Hyperion"), find("hyperoin"));
        assertEquals(List.of("Hyperion"), find("hypr"));
        assertEquals(List.of("Dark Claymore"), find("dark claymroe"));
        assertEquals(List.of("Atomic Potato"), find("potato"));
        assertEquals(List.of(), find("xyz"));
        assertEquals(List.of(), find("completely different"));
    }

    @Test
    void countsTyposUpToWhereTheWordIsTyped() {
        assertEquals(0, IconSearch.typos("hyper", "hyperion"));
        assertEquals(1, IconSearch.typos("hpyer", "hyperion"));
        assertEquals(1, IconSearch.typos("hyprion", "hyperion"));
        assertEquals(2, IconSearch.typos("hypperoin", "hyperion"));
    }
}
