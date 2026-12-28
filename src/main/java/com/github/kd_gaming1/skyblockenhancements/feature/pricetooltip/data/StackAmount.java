package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data;

import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.world.item.ItemStack;

/** How many items a stack stands for. In sacks, Bazaar orders, the Hunting Box and the composter only the lore says so. */
public final class StackAmount {

    private static final Pattern AMOUNT = Pattern.compile(
            "\\s*(?:(?:Offer amount|Order amount|Amount|Compost Available): (?<amount>[\\d,.]+)(?<unit>[kKmMbB]?)x?"
                    + "|.*Owned: (?<owned>[\\d,]+) Shards?.*"
                    + "|Stored: (?<stored>[\\d,.]+)(?<storedUnit>[kKmMbB]?)/.+)\\s*");

    private StackAmount() {}

    /** At least 1. */
    public static long of(ItemStack stack) {
        return of(SkyblockItemUtil.getStrippedLoreLines(stack), stack.getCount());
    }

    static long of(List<String> lore, int count) {
        for (String line : lore) {
            Matcher matcher = AMOUNT.matcher(line);
            if (matcher.matches()) {
                long amount;
                if (matcher.group("amount") != null) {
                    amount = parse(matcher.group("amount"), matcher.group("unit"));
                } else if (matcher.group("owned") != null) {
                    amount = parse(matcher.group("owned"), "");
                } else {
                    amount = parse(matcher.group("stored"), matcher.group("storedUnit"));
                }
                if (amount > 0) {
                    return amount;
                }
            }
        }
        return Math.max(1, count);
    }

    private static long parse(String number, String unit) {
        long scale = switch (unit) {
            case "k", "K" -> 1_000;
            case "m", "M" -> 1_000_000;
            case "b", "B" -> 1_000_000_000;
            default -> 1;
        };
        try {
            return Math.round(Double.parseDouble(number.replace(",", "")) * scale);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
