package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ButtonIconsTest {

    private static HolderLookup.Provider registries;

    /** Items cannot be made before their components are set, which the game does when joining a world. */
    @BeforeAll
    static void setUpItems() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(pending -> pending.apply());
    }

    private static void assertIcon(IconSpec expected, boolean replaced, String text) {
        assertEquals(new ImportedIcons.Icon(expected, replaced), ButtonIcons.fromItemText(text, registries), text);
    }

    @Test
    void itemTextKeepsWhatAnIconCanShow() {
        assertIcon(new SkullIcon("abc"), false,
                "minecraft:player_head[profile={properties:[{name:\"textures\",value:\"abc\"}]}]");
        assertIcon(new VanillaIcon("minecraft:leather_boots", false, 255), false,
                "leather_boots[dyed_color=255,custom_name=\"a\"] 1");
        assertIcon(new VanillaIcon("minecraft:bow", true, null), false, "bow[enchantments={sharpness:1}]");
        assertIcon(new SkyblockIcon("", "minecraft:paper", null, 1.5f, null, null, false), false,
                "paper[custom_model_data={floats:[1.5]}]");
    }

    /** From before 1.20.5. With and without a square bracket further in. */
    @Test
    void oldItemDataIsNotMistakenForAName() {
        ImportedIcons icons = new ImportedIcons(
                SkyblockItemCatalog::isMinecraftItem, _ -> null, _ -> null,
                text -> ButtonIcons.fromItemText(text, registries));
        ImportedIcons.Icon boots = new ImportedIcons.Icon(new VanillaIcon("minecraft:leather_boots"), true);
        assertEquals(boots, icons.find("leather_boots{display:{color:255}}"));
        assertEquals(boots, icons.find("/give @p minecraft:leather_boots{display:{color:255,Lore:['x']}} 1"));
    }

    @Test
    void itemTextSaysWhenTheLookIsLost() {
        assertIcon(new VanillaIcon("minecraft:player_head"), true, "player_head[profile=\"Notch\"]");
        assertIcon(new VanillaIcon("minecraft:potion"), true, "potion[potion_contents={potion:\"healing\"}]");
        assertIcon(new VanillaIcon("minecraft:player_head"), true,
                "player_head{SkullOwner:{Properties:{textures:[{Value:\"abc\"}]}}}");
        assertIcon(new VanillaIcon("minecraft:leather_boots", false, 255), true, "leather_boots[dyed_color=255]{a:1}");
        assertNull(ButtonIcons.fromItemText("stone[nope=1]", registries));
        assertNull(ButtonIcons.fromItemText("stone[", registries));
    }

    @Test
    void largerButtonsGetLargerIconsWithEvenPixels() {
        for (int guiScale = 1; guiScale <= 6; guiScale++) {
            for (int size = ButtonModel.MIN_BUTTON_SIZE; size <= ButtonModel.MAX_BUTTON_SIZE; size++) {
                float scale = ButtonRenderer.iconScale(size, guiScale);
                assertEquals(Math.round(scale * guiScale), scale * guiScale, 0.001f);
                assertTrue(size <= ButtonModel.DEFAULT_BUTTON_SIZE ? scale == 1 : scale * 16 <= size, size + " " + guiScale);
            }
        }
        assertEquals(1.5f, ButtonRenderer.iconScale(32, 2));
        assertEquals(1.75f, ButtonRenderer.iconScale(32, 4));
    }
}
