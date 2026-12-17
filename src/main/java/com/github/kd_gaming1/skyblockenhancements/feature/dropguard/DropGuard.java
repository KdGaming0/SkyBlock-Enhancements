package com.github.kd_gaming1.skyblockenhancements.feature.dropguard;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.ItemRarity;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Blocks accidentally dropping SkyBlock items at or above the configured minimum
 * {@link ItemRarity}, with an optional triple-press escape hatch.
 */
public final class DropGuard {

    private static final int OVERLAY_DURATION_TICKS = 80; // 4 seconds
    private static final TripleDropTracker TRACKER = new TripleDropTracker();

    private DropGuard() {}

    /**
     * Evaluates whether a drop attempt should be cancelled.
     *
     * @param stack       the item being dropped
     * @param slotContext a stable per-origin tag (e.g. {@code "q"}, {@code "cursor"}, {@code "slot12"})
     *                    used as part of the triple-press key when the item has no Hypixel UUID
     * @return {@code true} if the drop should be blocked, {@code false} to allow it
     */
    public static boolean shouldBlockDrop(ItemStack stack, String slotContext) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.enableRarityDropGuard) {
            return false;
        }
        if (!HypixelLocationState.isOnSkyblock()) {
            return false;
        }
        if (stack == null || stack.isEmpty()) {
            return false;
        }

        Optional<ItemRarity> rarityOpt = SkyblockItemUtil.getRarity(stack);
        if (rarityOpt.isEmpty()) {
            return false;
        }

        ItemRarity rarity = rarityOpt.get();
        if (!rarity.isAtLeast(SkyblockEnhancementsConfig.rarityDropGuardMinRarity)) {
            return false;
        }

        if (!SkyblockEnhancementsConfig.rarityDropGuardTripleDrop) {
            notifyBlocked(rarity, 0);
            return true;
        }

        int remaining = TRACKER.recordAttempt(itemKey(stack, slotContext));
        if (remaining <= 0) {
            HudFeedback.clearOverlay();
            return false;
        }
        notifyBlocked(rarity, remaining);
        return true;
    }

    /**
     * Builds a stable identity key for triple-press tracking: Hypixel's unique item UUID when
     * present, otherwise the origin context paired with the SkyBlock item ID or vanilla registry ID.
     */
    private static String itemKey(ItemStack stack, String slotContext) {
        Optional<CompoundTag> extraOpt = SkyblockItemUtil.getExtraAttributes(stack);
        if (extraOpt.isPresent()) {
            CompoundTag extra = extraOpt.get();
            Optional<String> uuid = extra.getString("uuid").filter(s -> !s.isBlank());
            if (uuid.isPresent()) {
                return "uuid:" + uuid.get();
            }
            Optional<String> skyblockId = extra.getString("id").filter(s -> !s.isBlank());
            if (skyblockId.isPresent()) {
                return slotContext + ":sb:" + skyblockId.get();
            }
        }
        return slotContext + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static void notifyBlocked(ItemRarity rarity, int remaining) {
        Component rarityLabel = Component.literal(rarity.displayName()).withColor(rarity.rgb());
        Component message = remaining > 0
                ? Component.translatable("skyblock_enhancements.dropguard.blocked_countdown", rarityLabel, remaining)
                : Component.translatable("skyblock_enhancements.dropguard.blocked", rarityLabel);
        HudFeedback.showPinnedOverlay(message, OVERLAY_DURATION_TICKS);
        HudFeedback.playUiSound(SoundEvents.DISPENSER_FAIL, 1.0f);
    }
}
