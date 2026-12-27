package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.ChoicePickerScreen.Choice;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.ChoicePickerScreen.Group;
import eu.midnightdust.lib.config.EntryInfo;
import eu.midnightdust.lib.config.MidnightConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

/**
 * The on/off settings a Toggle Setting button can change. Saved as the field name for this mod's own,
 * {@code minecraft:<option>}, or {@code <mod id>:<field name>} for other mods that use MidnightLib.
 */
public final class ButtonSettings {

    public static final String DEFAULT = "enableFullbright";

    private static final String MINECRAFT = "minecraft";

    /** Turning these off would hide the button that turns them back on. */
    private static final Set<String> HIDES_BUTTONS = Set.of("modEnabled", "enableInventoryButtons");

    private static final Map<String, Function<Options, OptionInstance<Boolean>>> MINECRAFT_OPTIONS =
            createMinecraftOptions();

    public record Setting(Component name, BooleanSupplier getter, Consumer<Boolean> setter) {

        boolean isOn() {
            return getter.getAsBoolean();
        }

        void set(boolean on) {
            setter.accept(on);
        }
    }

    private ButtonSettings() {}

    /** Only options that apply right away and are worth switching while playing. */
    private static Map<String, Function<Options, OptionInstance<Boolean>>> createMinecraftOptions() {
        Map<String, Function<Options, OptionInstance<Boolean>>> options = new LinkedHashMap<>();
        options.put("autoJump", Options::autoJump);
        options.put("toggleSprint", Options::toggleSprint);
        options.put("toggleCrouch", Options::toggleCrouch);
        options.put("toggleAttack", Options::toggleAttack);
        options.put("toggleUse", Options::toggleUse);
        options.put("fullscreen", Options::fullscreen);
        options.put("bobView", Options::bobView);
        options.put("showSubtitles", Options::showSubtitles);
        options.put("directionalAudio", Options::directionalAudio);
        options.put("chatColors", Options::chatColors);
        options.put("chatLinks", Options::chatLinks);
        options.put("hideMatchedNames", Options::hideMatchedNames);
        options.put("entityShadows", Options::entityShadows);
        options.put("vignette", Options::vignette);
        options.put("enableVsync", Options::enableVsync);
        options.put("highContrastBlockOutline", Options::highContrastBlockOutline);
        options.put("hideLightningFlash", Options::hideLightningFlash);
        return options;
    }

    public static List<Group> choices() {
        Map<String, List<Choice>> byMod = new LinkedHashMap<>();
        byMod.put(SkyblockEnhancements.MOD_ID, new ArrayList<>());
        byMod.put(MINECRAFT, MINECRAFT_OPTIONS.keySet().stream()
                .map(option -> choice(MINECRAFT + ":" + option))
                .toList());
        for (EntryInfo entry : SkyblockEnhancementsConfig.booleanEntries()) {
            if (!isExcluded(entry)) {
                byMod.computeIfAbsent(entry.modid, _ -> new ArrayList<>()).add(choice(idOf(entry)));
            }
        }
        return byMod.entrySet().stream()
                .map(mod -> new Group(Component.literal(modName(mod.getKey())), mod.getValue()))
                .toList();
    }

    private static Choice choice(String id) {
        Setting setting = find(id);
        return Choice.withState(id, setting.name(), setting.isOn());
    }

    private static String modName(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(mod -> mod.getMetadata().getName())
                .orElse(modId);
    }

    private static String idOf(EntryInfo entry) {
        return isOwn(entry) ? entry.fieldName : entry.modid + ":" + entry.fieldName;
    }

    private static boolean isOwn(EntryInfo entry) {
        return SkyblockEnhancements.MOD_ID.equals(entry.modid);
    }

    private static boolean isExcluded(EntryInfo entry) {
        return isOwn(entry) && HIDES_BUTTONS.contains(entry.fieldName);
    }

    /** Null if there is no such setting, such as after removing its mod. */
    public static Setting find(String id) {
        String key = id.trim();
        if (key.startsWith(MINECRAFT + ":")) {
            String option = key.substring(MINECRAFT.length() + 1);
            Function<Options, OptionInstance<Boolean>> getter = MINECRAFT_OPTIONS.get(option);
            return getter != null ? ofOption(option, getter.apply(Minecraft.getInstance().options)) : null;
        }
        EntryInfo entry = SkyblockEnhancementsConfig.findBooleanEntry(
                key.contains(":") ? key : SkyblockEnhancements.MOD_ID + ":" + key);
        return entry != null && !isExcluded(entry) ? ofEntry(entry) : null;
    }

    private static Setting ofOption(String key, OptionInstance<Boolean> option) {
        // Vanilla's names, such as Sprint or Colors, are only clear next to the rest of its options.
        Component name = switch (key) {
            case "toggleSprint", "toggleCrouch", "toggleAttack", "toggleUse", "chatColors", "chatLinks" ->
                    Component.translatable("skyblock_enhancements.invbuttons.setting." + key);
            default -> Component.literal(option.toString());
        };
        return new Setting(name, option::get, on -> {
            option.set(on);
            Minecraft.getInstance().options.save();
        });
    }

    private static Setting ofEntry(EntryInfo entry) {
        return new Setting(
                Component.translatable(entry.translationKey),
                () -> {
                    try {
                        return Boolean.TRUE.equals(entry.field.get(null));
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                },
                on -> {
                    try {
                        entry.field.set(null, on);
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                    MidnightConfig.write(entry.modid);
                });
    }
}
