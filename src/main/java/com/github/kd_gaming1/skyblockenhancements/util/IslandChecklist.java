package com.github.kd_gaming1.skyblockenhancements.util;

import com.github.kdgaming0.enhancedui.UiDraw;
import com.github.kdgaming0.enhancedui.UiScreen;
import com.github.kdgaming0.enhancedui.layout.UiSidebar;
import com.github.kdgaming0.enhancedui.popup.UiPopupMenu.Item;
import com.github.kdgaming0.enhancedui.widget.UiButton;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/** A row in a sidebar for choosing SkyBlock islands, for everything that depends on them. */
public final class IslandChecklist {

    /** How much of the name of what else an island is for fits beside the name of the island. */
    private static final int MAX_OWNER_W = 90;

    /** {@code item} toggles the island. */
    public record Choice(String island, boolean chosen, Item item) {}

    private IslandChecklist() {}

    /** {@code offered} cannot change while the list is open. {@code style} can change how each island is listed. */
    public static void add(
            UiSidebar sidebar,
            UiScreen screen,
            String tip,
            Supplier<Component> whenEmpty,
            Supplier<List<String>> chosen,
            Consumer<String> toggle,
            List<String> offered,
            Function<Choice, Item> style) {
        Function<String, Item> itemFor = island -> {
            boolean isChosen = chosen.get().contains(island);
            Item item = Item.check(SkyblockIslands.name(island), isChosen, () -> {
                toggle.accept(island);
                // Not the one from below, which can be from before a rebuild.
                if (screen.controls().find(tip) instanceof UiButton shown) {
                    shown.setMessage(summary(chosen.get(), whenEmpty));
                }
            });
            return style.apply(new Choice(island, isChosen, item));
        };
        sidebar.checklist(summary(chosen.get(), whenEmpty), sidebar.controlX(), sidebar.controlW(), tip,
                () -> offered.stream().map(itemFor).toList());
        sidebar.nextRow();
    }

    /** All known islands, and any others that are in use or that the player is on. */
    public static List<String> all(Collection<String> used) {
        Set<String> islands = new LinkedHashSet<>(SkyblockIslands.KNOWN);
        if (HypixelLocationState.getIsland() != null) {
            islands.add(HypixelLocationState.getIsland());
        }
        islands.addAll(used);
        return List.copyOf(islands);
    }

    /** For an island that cannot be chosen because it belongs to something else. */
    public static Component usedBy(UiScreen screen, String owner) {
        return UiDraw.fitText(screen.getFont(), text("used_by", owner), MAX_OWNER_W);
    }

    private static Component summary(List<String> islands, Supplier<Component> whenEmpty) {
        return switch (islands.size()) {
            case 0 -> whenEmpty.get();
            case 1 -> SkyblockIslands.name(islands.getFirst());
            default -> text("some", islands.size());
        };
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("skyblock_enhancements.islands." + key, args);
    }
}
