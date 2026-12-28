package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor;

import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Age;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo.Stars;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bazaar;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceLists.Bin;
import com.github.kd_gaming1.skyblockenhancements.util.PlayerHeads;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The items in the preview of the editor. Their prices are round numbers that never change. Their names and lore are
 * in the language file. All but {@link #ALL_LINES} are real items, with lore from the NEU repository.
 */
enum PriceExample implements PreviewItem {
    /** Made up, to have everything there is: every line, the best sale and the warning for a high price. */
    ALL_LINES(
            Items.PAPER,
            new PriceInfo(
                    16, 64, false, new Bazaar(1_250, 1_000, 5_000_000, 10_000_000), 1_100, 10,
                    new Bin(50_000_000, 10_000_000, 8_000_000), new Bin(150_000_000, 0, 0), 5_000_000,
                    new Stars(500_000, 5_000_000, 4), new Age(5, false), new Age(5, false))),
    STACK(
            Items.DIAMOND,
            new PriceInfo(
                    16, 64, false, new Bazaar(1_250, 1_000, 5_000_000, 10_000_000), 1_100, 0, null, null, 0, null,
                    new Age(5, false), new Age(5, false))),
    WEAPON(
            Items.IRON_SWORD,
            new PriceInfo(
                    1, 1, false, null, 0, 0, new Bin(500_000_000, 500_000_000, 400_000_000), null, 0,
                    new Stars(500_000, 5_000_000, 4), new Age(5, false), new Age(5, false))),
    PET(
            Items.PLAYER_HEAD,
            new PriceInfo(
                    1, 1, true, null, 0, 0, new Bin(100_000_000, 100_000_000, 80_000_000),
                    new Bin(150_000_000, 0, 0), 5_000_000, null, new Age(5, false), new Age(5, false))),
    RIFT(
            Items.STICK,
            new PriceInfo(
                    16, 64, false, null, 1, 10, null, null, 0, null, new Age(5, false), new Age(5, false)));

    private static final String DRAGON_TEXTURE =
            "eyJ0aW1lc3RhbXAiOjE1MTg5ODE1ODYzNTksInByb2ZpbGVJZCI6ImQxY2VjOWFkMWRhODQxNzliMWU1NjA0ZjcyYmZiMjI2IiwicHJv"
                    + "ZmlsZU5hbWUiOiJydXRnZXI0NjUiLCJzaWduYXR1cmVSZXF1aXJlZCI6dHJ1ZSwidGV4dHVyZXMiOnsiU0tJTiI6eyJ1cmwi"
                    + "OiJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2FlYzNmZjU2MzI5MGIxM2ZmM2JjYzM2ODk4YWY3ZWFh"
                    + "OTg4YjZjYzE4ZGMyNTQxNDdmNTgzNzRhZmU5YjIxYjkifX19";

    final PriceInfo info;
    private final Item item;

    PriceExample(Item item, PriceInfo info) {
        this.item = item;
        this.info = info;
    }

    @Override
    public ItemStack icon() {
        ItemStack stack = this == PET ? PlayerHeads.of(DRAGON_TEXTURE) : new ItemStack(item);
        if (this == STACK) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    /** The name and lore. {@link #ALL_LINES} only has a name. */
    @Override
    public List<Component> text() {
        String name = PriceEditorScreen.text(key()).getString();
        if (this == ALL_LINES) {
            return List.of(Component.literal(name));
        }
        String text = name + "\n" + PriceEditorScreen.text(key() + ".lore").getString();
        return text.lines().<Component>map(Component::literal).toList();
    }

    @Override
    public PriceInfo info(PriceData data, long now) {
        return info;
    }

    /** For the language file. */
    String key() {
        return "example." + name().toLowerCase(Locale.ROOT);
    }
}
