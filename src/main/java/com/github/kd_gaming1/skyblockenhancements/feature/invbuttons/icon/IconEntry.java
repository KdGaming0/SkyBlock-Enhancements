package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.picker.IconPickerScreen;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** One icon to choose in the icon picker. Its picture is only made once it is scrolled into view. */
public final class IconEntry {

    /** A heading in the list. Entries belong to the same group if they have the same object. */
    public record Group(String id, Component name) {}

    public final String id;
    /** Null to use the name of the item. */
    public final String name;
    /** The name in lowercase, to sort by it. */
    final String sortName;
    public final IconSpec icon;
    /** Null if the list has no groups. */
    final Group group;
    /** For sorting by something else than the name, from low to high. */
    final int rank;
    /** Why this cannot be chosen, or null. */
    private final Component problem;
    /** Only made for searching. */
    private IconSearch.Text searchText;
    private UiGraphic preview;
    private Component itemName;
    private long previewGeneration;

    public IconEntry(String id, String name, String sortName, IconSpec icon, Group group, int rank) {
        this(id, name, sortName, icon, group, rank, null);
    }

    private IconEntry(
            String id, String name, String sortName, IconSpec icon, Group group, int rank, Component problem) {
        this.id = id;
        this.name = name;
        this.sortName = sortName;
        this.icon = icon;
        this.group = group;
        this.rank = rank;
        this.problem = problem;
    }

    public static IconEntry file(String fileName) {
        return new IconEntry(
                fileName, fileName, fileName.toLowerCase(Locale.ROOT), new CustomImageIcon(fileName), null, 0);
    }

    /** A file that is only listed to say what is wrong with it. Shown as a barrier. */
    public static IconEntry unusableFile(String fileName, Component problem) {
        return new IconEntry(
                "unusable:" + fileName, fileName, fileName.toLowerCase(Locale.ROOT),
                new VanillaIcon("minecraft:barrier"), null, 0, problem);
    }

    IconSearch.Text searchText() {
        if (searchText == null) {
            // The files have no id, and the ids of the game's own items all start the same.
            String searchId = icon instanceof CustomImageIcon || problem != null
                    ? ""
                    : id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
            searchText = new IconSearch.Text(sortName, searchId);
        }
        return searchText;
    }

    public boolean isListedAsUnusable() {
        return problem != null;
    }

    /** Why this cannot be chosen, or null if it can. */
    public Component problem() {
        // Whether the picture itself is intact only shows once it is loaded.
        boolean broken = icon instanceof CustomImageIcon(var fileName) && CustomIcons.get(fileName) == null;
        return broken ? IconPickerScreen.text("refused.unreadable") : problem;
    }

    public UiGraphic preview() {
        long generation = ButtonIcons.getCacheGeneration();
        if (preview == null || previewGeneration != generation) {
            preview = ButtonIcons.createGraphic(icon);
            previewGeneration = generation;
        }
        return preview;
    }

    public Component displayName() {
        if (itemName == null) {
            if (name != null) {
                itemName = Component.literal(name);
            } else if (icon instanceof VanillaIcon(var itemId, _, _)) {
                Identifier parsed = Identifier.tryParse(itemId);
                Component fromItem = parsed != null && BuiltInRegistries.ITEM.containsKey(parsed)
                        ? BuiltInRegistries.ITEM.getValue(parsed).components().get(DataComponents.ITEM_NAME)
                        : null;
                itemName = fromItem != null ? fromItem : ButtonIcons.bakeStack(icon).getHoverName();
            } else {
                itemName = ButtonIcons.bakeStack(icon).getHoverName();
            }
        }
        return itemName;
    }
}
