package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.compat.ModMenuCompat;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor.ButtonEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.ModIcons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.ChoicePickerScreen.Choice;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.ChoicePickerScreen.Group;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import eu.midnightdust.lib.config.MidnightConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The screens an Open Screen button can open, by the target saved with it. */
public final class ButtonScreens {

    public static final String CONFIG = "config";
    static final String EDITOR = "editor";
    private static final String OPTIONS = "options";
    private static final String MOD_LIST = "mod_list";
    private static final String MOD_PREFIX = "mod:";

    private ButtonScreens() {}

    /** Everything that can be opened right now. */
    public static List<Group> choices(ModIcons icons) {
        List<Group> groups = new ArrayList<>();
        groups.add(new Group(Component.literal("SkyBlock Enhancements"), List.of(
                choice(CONFIG, Items.COMPARATOR), choice(EDITOR, Items.WRITABLE_BOOK))));
        boolean modMenu = ModMenuCompat.isLoaded();
        groups.add(new Group(Component.literal("Minecraft"), modMenu
                ? List.of(choice(OPTIONS, Items.REPEATER), choice(MOD_LIST, Items.CHEST))
                : List.of(choice(OPTIONS, Items.REPEATER))));
        if (modMenu) {
            groups.add(new Group(text("mods"), modChoices(icons)));
        }
        return groups;
    }

    private static Choice choice(String target, Item item) {
        return Choice.withItem(target, label(target), new ItemStack(item));
    }

    private static List<Choice> modChoices(ModIcons icons) {
        return FabricLoader.getInstance().getAllMods().stream()
                .map(mod -> mod.getMetadata().getId())
                .filter(id -> !id.equals(SkyblockEnhancements.MOD_ID) && !id.equals("minecraft"))
                .filter(ModMenuCompat::hasConfigScreen)
                .map(id -> Choice.withPicture(MOD_PREFIX + id, label(MOD_PREFIX + id), () -> icons.get(id)))
                .sorted(Comparator.comparing(choice -> choice.name().getString(), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Null if the target cannot be opened, such as after removing its mod. */
    public static Component label(String target) {
        String name = target.trim();
        if (name.startsWith(MOD_PREFIX)) {
            return FabricLoader.getInstance().getModContainer(name.substring(MOD_PREFIX.length()))
                    .filter(_ -> ModMenuCompat.isLoaded())
                    .map(ButtonScreens::modName)
                    .orElse(null);
        }
        return switch (name) {
            case CONFIG, EDITOR, OPTIONS -> text(name);
            case MOD_LIST -> ModMenuCompat.isLoaded() ? text(name) : null;
            default -> null;
        };
    }

    private static Component modName(ModContainer mod) {
        return Component.literal(mod.getMetadata().getName());
    }

    /** Returns false if the target cannot be opened. An open container is only closed if it can. */
    static boolean open(String target) {
        Screen screen = create(target.trim());
        if (screen == null) {
            return false;
        }
        GuiContext.closeOpenContainer();
        Minecraft.getInstance().gui.setScreen(screen);
        return true;
    }

    private static Screen create(String target) {
        if (label(target) == null) {
            return null;
        }
        try {
            return switch (target) {
                case CONFIG -> MidnightConfig.getScreen(null, SkyblockEnhancements.MOD_ID);
                case EDITOR -> new ButtonEditorScreen(null);
                case OPTIONS -> new OptionsScreen(null, Minecraft.getInstance().options);
                case MOD_LIST -> ModMenuCompat.createModList();
                default -> ModMenuCompat.createConfigScreen(target.substring(MOD_PREFIX.length()));
            };
        } catch (RuntimeException | LinkageError e) {
            // Made by another mod, which may not be up to date.
            SkyblockEnhancements.LOGGER.error("Failed to create the screen {}", target, e);
            return null;
        }
    }

    private static Component text(String key) {
        return Component.translatable("skyblock_enhancements.invbuttons.screen." + key);
    }
}
