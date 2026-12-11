package com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Hides the item frame block model (leaving the displayed item visible) when an item frame
 * contains an item, using a 10-tick per-level block-position cache.
 */
public final class ItemFrameHider {

    private static final long CACHE_TTL_TICKS = 10L;

    private static final Map<Long, Boolean> hideCache = new HashMap<>();
    private static WeakReference<Level> lastLevel = new WeakReference<>(null);
    private static long lastGameTime = -1L;

    private ItemFrameHider() {}

    public static void maybeHideFrame(ItemFrame entity, ItemFrameRenderState state) {
        if (!SkyblockEnhancementsConfig.hideItemFrames) {
            return;
        }
        Level level = entity.level();
        long gameTime = level.getGameTime();
        if (lastLevel.get() != level || Math.abs(gameTime - lastGameTime) > CACHE_TTL_TICKS) {
            hideCache.clear();
            lastLevel = new WeakReference<>(level);
            lastGameTime = gameTime;
        }

        long key = blockKey(entity.blockPosition());
        Boolean cached = hideCache.get(key);
        if (cached == null) {
            if (!entity.getItem().isEmpty()) {
                cached = Boolean.TRUE;
            } else {
                AABB box = entity.getBoundingBox().inflate(0.1);
                List<ItemFrame> filledFrames =
                        level.getEntitiesOfClass(ItemFrame.class, box, f -> !f.getItem().isEmpty());
                cached = !filledFrames.isEmpty();
            }
            hideCache.put(key, cached);
        }

        if (cached) {
            state.frameModel.clear();
        }
    }

    private static long blockKey(BlockPos pos) {
        return BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ());
    }
}
