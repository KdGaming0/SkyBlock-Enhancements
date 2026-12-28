package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceKey;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.StackAmount;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceLine;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The item the player had in the hand when the editor opened, with real prices. */
final class HeldItem implements PreviewItem {

    private final ItemStack stack;
    private final ItemStack icon;
    /** Null if it cannot have a price. */
    private final PriceKey key;
    private final long amount;
    private final boolean inRift;

    /** {@code held} can be empty. */
    HeldItem(ItemStack held, boolean inRift) {
        stack = held.copy(); // The one in the hand can change while the editor is open.
        icon = stack.copyWithCount(1);
        key = PriceKey.of(stack);
        amount = StackAmount.of(stack);
        this.inRift = inRift;
    }

    /** Empty if the player holds nothing. */
    @Override
    public ItemStack icon() {
        return icon;
    }

    @Override
    public List<Component> text() {
        return Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
    }

    /** Whether it needs the price lists. */
    boolean canHavePrices() {
        return key != null;
    }

    @Override
    public PriceInfo info(PriceData data, long now) {
        if (key == null) {
            return null;
        }
        PriceInfo info = PriceInfo.of(key, amount, stack.getMaxStackSize(), inRift, data, now);
        return hasPrices(info) ? info : null;
    }

    private static boolean hasPrices(PriceInfo info) {
        for (PriceLine line : PriceLine.values()) {
            if (line != PriceLine.AGE && info.has(line)) {
                return true;
            }
        }
        return false;
    }
}
