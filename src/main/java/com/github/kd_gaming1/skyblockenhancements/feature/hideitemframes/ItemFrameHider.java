package com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Hides the item frame block model (leaving the displayed item visible) when an item frame
 * contains an item, using a 10-tick per-level primitive block-position cache for empty frames
 * sharing a block space with a filled frame.
 */
public final class ItemFrameHider {

    private static final long CACHE_TTL_TICKS = 10L;

    private static final Long2BooleanOpenHashMap emptyFrameHideCache = new Long2BooleanOpenHashMap();
    private static WeakReference<Level> lastLevel = new WeakReference<>(null);
    private static long lastGameTime = -1L;

    private ItemFrameHider() {}

    public static void maybeHideFrame(ItemFrame entity, ItemFrameRenderState state) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.hideItemFrames) {
            return;
        }
        // Fast path: a frame holding an item is always hidden with zero cache/map overhead.
        if (!entity.getItem().isEmpty()) {
            state.frameModel.clear();
            return;
        }

        Level level = entity.level();
        long gameTime = level.getGameTime();
        boolean levelChanged = lastLevel.get() != level;
        if (levelChanged || Math.abs(gameTime - lastGameTime) > CACHE_TTL_TICKS) {
            if (!emptyFrameHideCache.isEmpty()) {
                emptyFrameHideCache.clear();
            }
            if (levelChanged) {
                lastLevel = new WeakReference<>(level);
            }
            lastGameTime = gameTime;
        }

        long key = blockKey(entity.blockPosition());
        boolean hide;
        if (emptyFrameHideCache.containsKey(key)) {
            hide = emptyFrameHideCache.get(key);
        } else {
            AABB box = entity.getBoundingBox().inflate(0.1);
            List<ItemFrame> filledFrames =
                    level.getEntitiesOfClass(ItemFrame.class, box, f -> !f.getItem().isEmpty());
            hide = !filledFrames.isEmpty();
            emptyFrameHideCache.put(key, hide);
        }

        if (hide) {
            state.frameModel.clear();
        }
    }

    private static long blockKey(BlockPos pos) {
        return BlockPos.asLong(pos.getX(), pos.getY(), pos.getZ());
    }
}
