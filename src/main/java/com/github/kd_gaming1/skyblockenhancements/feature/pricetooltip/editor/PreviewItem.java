package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** An item that {@link PricePreview} can show: one of the examples, or the one the player holds. */
interface PreviewItem {

    ItemStack icon();

    /** Everything above the prices, starting with the name. */
    List<Component> text();

    /** Null if it has no prices, or they are not there yet. */
    PriceInfo info(PriceData data, long now);

    /** Cuts out the end of the lore if there are more lines than this, but keeps the last one with the rarity. */
    static List<Component> shorten(List<Component> text, int max) {
        if (text.size() <= max) {
            return text;
        }
        if (max < 3) {
            return text.subList(0, Math.min(text.size(), Math.max(1, max)));
        }
        List<Component> shortened = new ArrayList<>(text.subList(0, max - 2));
        shortened.add(Component.literal("§8…"));
        shortened.add(text.getLast());
        return shortened;
    }
}
