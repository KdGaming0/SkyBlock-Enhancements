package com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

/**
 * Hides the item frame block model (leaving the displayed item visible) when an item frame
 * contains an item, using a staggered per-entity TTL cache for empty frames sharing a block space
 * with a filled frame.
 */
public final class ItemFrameHider {

    private static final long CACHE_TTL_TICKS = 10L;
    private static final long CACHE_MISS = Long.MIN_VALUE;
    private static final int MAX_CACHE_ENTRIES = 2048;
    private static final int TRIM_CAPACITY = 64;
    private static final WeakReference<Level> EMPTY_LEVEL_REF = new WeakReference<>(null);
    private static final EntityTypeTest<Entity, ItemFrame> ITEM_FRAME_TYPE =
            EntityTypeTest.forClass(ItemFrame.class);
    private static final Predicate<ItemFrame> HAS_ITEM = frame -> !frame.getItem().isEmpty();

    // Stores ((expireTick << 1) | hideBit) per entity ID so expirations stagger instead of spiking.
    private static final Int2LongOpenHashMap emptyFrameHideCache = new Int2LongOpenHashMap();
    private static final List<ItemFrame> scratchFrames = new ArrayList<>(1);
    private static WeakReference<Level> lastLevel = EMPTY_LEVEL_REF;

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
        lastLevel = EMPTY_LEVEL_REF;
    }

    /** Returns {@code true} if the item frame's wooden/glow frame model should be hidden. */
    public static boolean shouldHideFrame(ItemFrame entity) {
        if (!SkyblockEnhancementsConfig.modEnabled || !SkyblockEnhancementsConfig.hideItemFrames) {
            return false;
        }
        // Fast path: a frame holding an item is always hidden with zero cache/map overhead.
        if (!entity.getItem().isEmpty()) {
            return true;
        }

        Level level = entity.level();
        if (lastLevel.get() != level) {
            if (!emptyFrameHideCache.isEmpty()) {
                emptyFrameHideCache.clear();
                emptyFrameHideCache.trim(TRIM_CAPACITY);
            }
            lastLevel = new WeakReference<>(level);
        }

        long gameTime = level.getGameTime();
        int key = entity.getId();
        long entry = emptyFrameHideCache.get(key);
        if (entry != CACHE_MISS) {
            long expireTick = entry >> 1;
            if (gameTime <= expireTick && expireTick - gameTime <= CACHE_TTL_TICKS + 7L) {
                return (entry & 1L) != 0L;
            }
        }

        if (emptyFrameHideCache.size() >= MAX_CACHE_ENTRIES) {
            emptyFrameHideCache.clear();
            emptyFrameHideCache.trim(TRIM_CAPACITY);
        }

        AABB box = entity.getBoundingBox().inflate(0.1);
        boolean hide;
        try {
            level.getEntities(ITEM_FRAME_TYPE, box, HAS_ITEM, scratchFrames, 1);
            hide = !scratchFrames.isEmpty();
        } finally {
            scratchFrames.clear();
        }
        long expireTick = gameTime + CACHE_TTL_TICKS + (key & 7);
        emptyFrameHideCache.put(key, (expireTick << 1) | (hide ? 1L : 0L));
        return hide;
    }
}
