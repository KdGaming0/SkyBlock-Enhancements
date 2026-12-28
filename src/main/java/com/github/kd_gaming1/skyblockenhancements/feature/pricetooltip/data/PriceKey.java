package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/**
 * The names an item has in the price lists. {@code bazaar} is also its name in Hypixel's item list, and is null
 * for items that only the auction house has. {@code auction} is null for items that only the Bazaar has.
 *
 * @param shard the attribute or name of an attribute shard, whose name on the Bazaar is in a list of its own, or null
 * @param stars how many stars it has
 * @param dungeonItem whether it is certain that it is one. Some items have to be made one before they get stars.
 */
public record PriceKey(
        String bazaar, String auction, boolean pet, String shard, int stars, boolean dungeonItem) {

    private static final String SHARD_SUFFIX = " Shard";

    /** What the auction list adds to a pet's name for the ones at level 100. */
    private static final String LEVEL_100 = "+100";
    /** The auction list has the place in this order instead of the name. */
    private static final List<String> PET_TIERS =
            List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC");

    private PriceKey(String bazaar, String auction) {
        this(bazaar, auction, false, null, 0, false);
    }

    /** Null if it is not a SkyBlock item, or one whose price depends on more than the lists tell apart. */
    public static PriceKey of(ItemStack stack) {
        String id = SkyblockItemUtil.getSkyblockIdOrNull(stack);
        if (id == null) {
            return null;
        }
        return switch (id) {
            case "PET" -> pet(SkyblockItemUtil.getPetInfoOrNull(stack));
            case "RUNE", "UNIQUE_RUNE" -> rune(SkyblockItemUtil.getRunes(stack));
            case "ENCHANTED_BOOK" -> book(SkyblockItemUtil.getEnchantments(stack));
            case "ATTRIBUTE_SHARD" -> shard(stack);
            // The lists have one price for all effects, years, models and emojis.
            case "POTION", "NEW_YEAR_CAKE", "ABICASE", "PARTY_HAT_SLOTH" -> null;
            // One price for all colors. There is a new hat every year.
            case String hat when hat.startsWith("BALLOON_HAT_") || hat.startsWith("CAKE_HAT_") -> null;
            default -> {
                int stars = SkyblockItemUtil.getStars(stack);
                yield new PriceKey(
                        id, id.replace(':', '-'), false, null, stars,
                        stars > 0 || SkyblockItemUtil.isDungeonItem(stack));
            }
        };
    }

    /** For menus, where shards have no item data. The name can belong to something else, which has no price then. */
    public static PriceKey ofShardNamed(String name) {
        String shard = name.strip();
        if (shard.endsWith(SHARD_SUFFIX)) {
            shard = shard.substring(0, shard.length() - SHARD_SUFFIX.length());
        }
        return forShard(shard);
    }

    private static PriceKey forShard(String shard) {
        return new PriceKey(null, null, false, shard, 0, false);
    }

    private static PriceKey shard(ItemStack stack) {
        Map<String, Integer> attributes = SkyblockItemUtil.getAttributes(stack);
        return attributes.size() == 1
                ? forShard(attributes.keySet().iterator().next().toUpperCase(Locale.ROOT))
                : ofShardNamed(TextUtil.stripColorCodes(stack.getHoverName().getString()));
    }

    String auctionLevel100() {
        return auction + LEVEL_100;
    }

    private static PriceKey pet(String petInfo) {
        if (petInfo == null) {
            return null;
        }
        try {
            JsonObject pet = JsonParser.parseString(petInfo).getAsJsonObject();
            int tier = PET_TIERS.indexOf(pet.get("tier").getAsString());
            return tier < 0 ? null : new PriceKey(
                    null, pet.get("type").getAsString() + ";" + tier, true, null, 0, false);
        } catch (JsonParseException | IllegalStateException | NullPointerException
                | UnsupportedOperationException e) {
            return null;
        }
    }

    private static PriceKey rune(Map<String, Integer> runes) {
        if (runes.size() != 1) {
            return null;
        }
        Map.Entry<String, Integer> rune = runes.entrySet().iterator().next();
        return new PriceKey(null, rune.getKey().toUpperCase(Locale.ROOT) + "_RUNE;" + rune.getValue());
    }

    /** Books with several enchantments are not sold on the Bazaar, and are worth more than any one of them. */
    private static PriceKey book(Map<String, Integer> enchantments) {
        if (enchantments.size() != 1) {
            return null;
        }
        Map.Entry<String, Integer> enchantment = enchantments.entrySet().iterator().next();
        return new PriceKey(
                "ENCHANTMENT_" + enchantment.getKey().toUpperCase(Locale.ROOT) + "_" + enchantment.getValue(), null);
    }
}
