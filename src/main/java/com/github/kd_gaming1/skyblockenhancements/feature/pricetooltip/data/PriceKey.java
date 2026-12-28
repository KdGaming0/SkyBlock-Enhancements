package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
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

    private PriceKey(String bazaar, String auction) {
        this(bazaar, auction, false, null, 0, false);
    }

    /** Null if it is not a SkyBlock item, or one whose price depends on more than the lists tell apart. */
    public static PriceKey of(ItemStack stack) {
        return of(stack, null);
    }

    /**
     * Like {@link #of(ItemStack)}, but skips the dungeon-item lore scan when {@code data} already knows the item
     * does not need dungeon conversion for stars.
     */
    public static PriceKey of(ItemStack stack, PriceData data) {
        CompoundTag extra = SkyblockItemUtil.readExtraAttributesReadOnly(stack);
        if (extra == null) {
            return null;
        }
        String id = readNonBlankString(extra, "id");
        if (id == null) {
            return null;
        }
        return switch (id) {
            case "PET" -> pet(readNonBlankString(extra, "petInfo"));
            case "RUNE", "UNIQUE_RUNE" -> rune(extra);
            case "ENCHANTED_BOOK" -> book(extra);
            case "ATTRIBUTE_SHARD" -> shard(stack, extra);
            // The lists have one price for all effects, years, models and emojis.
            case "POTION", "NEW_YEAR_CAKE", "ABICASE", "PARTY_HAT_SLOTH" -> null;
            // One price for all colors. There is a new hat every year.
            case String hat when hat.startsWith("BALLOON_HAT_") || hat.startsWith("CAKE_HAT_") -> null;
            default -> {
                int stars = Math.max(0, extra.getIntOr("upgrade_level", extra.getIntOr("dungeon_item_level", 0)));
                boolean dungeon = stars > 0
                        || (data == null || data.mayNeedConversion(id)) && SkyblockItemUtil.isDungeonItem(stack);
                yield new PriceKey(id, id.replace(':', '-'), false, null, stars, dungeon);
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

    private static PriceKey shard(ItemStack stack, CompoundTag extra) {
        if (extra.get("attributes") instanceof CompoundTag attributes && attributes.size() == 1) {
            String key = attributes.keySet().iterator().next();
            if (attributes.get(key) instanceof NumericTag) {
                return forShard(key.toUpperCase(Locale.ROOT));
            }
        }
        return ofShardNamed(TextUtil.stripColorCodes(stack.getHoverName().getString()));
    }

    String auctionLevel100() {
        return auction + LEVEL_100;
    }

    /**
     * Parses {@code "type"} and {@code "tier"} from a flat Hypixel {@code petInfo} JSON object without
     * allocating a Gson DOM tree or {@code JsonReader} buffer.
     */
    private static PriceKey pet(String petInfo) {
        if (petInfo == null) {
            return null;
        }
        int len = petInfo.length();
        int i = skipJsonWs(petInfo, 0, len);
        if (i >= len || petInfo.charAt(i) != '{') {
            return null;
        }
        i = skipJsonWs(petInfo, i + 1, len);
        String type = null;
        int tier = -1;
        while (i < len && petInfo.charAt(i) != '}') {
            if (petInfo.charAt(i) != '"') {
                return null;
            }
            int keyStart = i + 1;
            int keyEnd = findJsonStringEnd(petInfo, keyStart, len);
            if (keyEnd < 0) {
                return null;
            }
            boolean isType = equalsRange(petInfo, keyStart, keyEnd, "type");
            boolean isTier = !isType && equalsRange(petInfo, keyStart, keyEnd, "tier");
            i = skipJsonWs(petInfo, keyEnd + 1, len);
            if (i >= len || petInfo.charAt(i) != ':') {
                return null;
            }
            i = skipJsonWs(petInfo, i + 1, len);
            if (i >= len) {
                return null;
            }
            if (isType || isTier) {
                if (petInfo.charAt(i) != '"') {
                    return null;
                }
                int valStart = i + 1;
                int valEnd = findJsonStringEnd(petInfo, valStart, len);
                if (valEnd < 0) {
                    return null;
                }
                if (isType) {
                    type = petInfo.substring(valStart, valEnd);
                } else {
                    tier = petTierIndex(petInfo, valStart, valEnd);
                }
                i = valEnd + 1;
            } else {
                i = skipJsonValue(petInfo, i, len);
                if (i < 0) {
                    return null;
                }
            }
            if (type != null && tier >= 0) {
                return new PriceKey(null, type + ";" + tier, true, null, 0, false);
            }
            i = skipJsonWs(petInfo, i, len);
            if (i < len && petInfo.charAt(i) == ',') {
                i = skipJsonWs(petInfo, i + 1, len);
            } else if (i >= len || petInfo.charAt(i) != '}') {
                return null;
            }
        }
        return type != null && tier >= 0 ? new PriceKey(null, type + ";" + tier, true, null, 0, false) : null;
    }

    private static int petTierIndex(String s, int start, int end) {
        return switch (end - start) {
            case 4 -> equalsRange(s, start, end, "RARE") ? 2 : equalsRange(s, start, end, "EPIC") ? 3 : -1;
            case 6 -> equalsRange(s, start, end, "COMMON") ? 0 : equalsRange(s, start, end, "MYTHIC") ? 5 : -1;
            case 8 -> equalsRange(s, start, end, "UNCOMMON") ? 1 : -1;
            case 9 -> equalsRange(s, start, end, "LEGENDARY") ? 4 : -1;
            default -> -1;
        };
    }

    private static int skipJsonWs(String s, int i, int len) {
        while (i < len) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                i++;
            } else {
                break;
            }
        }
        return i;
    }

    private static int findJsonStringEnd(String s, int i, int len) {
        while (i < len) {
            char c = s.charAt(i);
            if (c == '"') {
                return i;
            }
            if (c == '\\') {
                i += 2;
            } else {
                i++;
            }
        }
        return -1;
    }

    private static int skipJsonValue(String s, int i, int len) {
        char c = s.charAt(i);
        if (c == '"') {
            int end = findJsonStringEnd(s, i + 1, len);
            return end < 0 ? -1 : end + 1;
        }
        if (c == '{' || c == '[') {
            int depth = 1;
            i++;
            while (i < len && depth > 0) {
                char ch = s.charAt(i);
                if (ch == '"') {
                    int end = findJsonStringEnd(s, i + 1, len);
                    if (end < 0) {
                        return -1;
                    }
                    i = end + 1;
                } else {
                    if (ch == '{' || ch == '[') {
                        depth++;
                    } else if (ch == '}' || ch == ']') {
                        depth--;
                    }
                    i++;
                }
            }
            return depth == 0 ? i : -1;
        }
        while (i < len) {
            char ch = s.charAt(i);
            if (ch == ',' || ch == '}' || ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                break;
            }
            i++;
        }
        return i;
    }

    private static boolean equalsRange(String s, int start, int end, String literal) {
        int len = literal.length();
        return end - start == len && s.regionMatches(start, literal, 0, len);
    }

    private static PriceKey rune(CompoundTag extra) {
        if (!(extra.get("runes") instanceof CompoundTag runes) || runes.size() != 1) {
            return null;
        }
        String key = runes.keySet().iterator().next();
        if (!(runes.get(key) instanceof NumericTag level)) {
            return null;
        }
        return new PriceKey(null, key.toUpperCase(Locale.ROOT) + "_RUNE;" + level.intValue());
    }

    /** Books with several enchantments are not sold on the Bazaar, and are worth more than any one of them. */
    private static PriceKey book(CompoundTag extra) {
        if (!(extra.get("enchantments") instanceof CompoundTag enchants) || enchants.size() != 1) {
            return null;
        }
        String key = enchants.keySet().iterator().next();
        if (!(enchants.get(key) instanceof NumericTag level)) {
            return null;
        }
        return new PriceKey("ENCHANTMENT_" + key.toUpperCase(Locale.ROOT) + "_" + level.intValue(), null);
    }

    private static String readNonBlankString(CompoundTag tag, String key) {
        Tag value = tag.get(key);
        if (value instanceof StringTag stringTag) {
            String s = stringTag.value();
            return s.isBlank() ? null : s;
        }
        return null;
    }
}
