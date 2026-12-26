package com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Hides the item frame block model (leaving the displayed item visible) when an item frame
 * contains an item, using a 10-tick per-level entity-ID cache for empty frames sharing a block
 * space with a filled frame.
 */
public final class ItemFrameHider {

    private static final long CACHE_TTL_TICKS = 10L;
    private static final byte CACHE_MISS = -1;
    private static final Predicate<ItemFrame> HAS_ITEM = frame -> !frame.getItem().isEmpty();

    private static final Int2ByteOpenHashMap emptyFrameHideCache = new Int2ByteOpenHashMap();
    private static WeakReference<Level> lastLevel = new WeakReference<>(null);
    private static long lastGameTime = -1L;

    static {
        emptyFrameHideCache.defaultReturnValue(CACHE_MISS);
    }

    private ItemFrameHider() {}

    /** Releases cached empty-frame entries and trims the map's backing arrays. */
    public static void clearCache() {
        if (!emptyFrameHideCache.isEmpty()) {
            emptyFrameHideCache.clear();
        }
        emptyFrameHideCache.trim();
        lastLevel = new WeakReference<>(null);
        lastGameTime = -1L;
    }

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

        int key = entity.getId();
        byte cached = emptyFrameHideCache.get(key);
        boolean hide;
        if (cached != CACHE_MISS) {
            hide = cached != 0;
        } else {
            AABB box = entity.getBoundingBox().inflate(0.1);
            List<ItemFrame> filledFrames = level.getEntitiesOfClass(ItemFrame.class, box, HAS_ITEM);
            hide = !filledFrames.isEmpty();
            emptyFrameHideCache.put(key, (byte) (hide ? 1 : 0));
        }

        if (hide) {
            state.frameModel.clear();
        }
    }
}
