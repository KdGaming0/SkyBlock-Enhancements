package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.ProfileScopedStore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Per-profile store for locked inventory slots and many-to-one inventory→hotbar slot bindings.
 *
 * <p>Indices use {@link net.minecraft.world.inventory.Slot#getContainerSlot()} (0–40), which is
 * stable across every container screen. Hotbar slots are 0–8; main inventory, armor, and offhand
 * slots are 9–40.
 */
public final class SlotStore extends ProfileScopedStore {

    private static final String FILE_NAME = "slot_locks.json";
    private static final int VERSION = 1;
    private static final int MAX_SLOT_COUNT = 41;
    private static final int HOTBAR_SLOT_COUNT = 9;

    /** Bitmask of locked container slots (0–63), avoiding HashSet/Integer boxing on render paths. */
    private long lockedMask;

    private final Map<Integer, Integer> binds = new HashMap<>();
    private final Map<Integer, Integer> unmodifiableBinds = Collections.unmodifiableMap(binds);
    private final byte[] bindTargetBySource = new byte[MAX_SLOT_COUNT];
    private final byte[] hotbarBindCounts = new byte[HOTBAR_SLOT_COUNT];

    public SlotStore() {
        super(FILE_NAME, VERSION, "skyblock_enhancements.file.slot_locks");
        Arrays.fill(bindTargetBySource, (byte) -1);
    }

    public boolean isLocked(int containerSlot) {
        return containerSlot >= 0 && containerSlot < 64 && (lockedMask & (1L << containerSlot)) != 0L;
    }

    /** Returns {@code true} if at least one slot is currently locked. */
    public boolean hasAnyLocks() {
        return lockedMask != 0L;
    }

    /** Toggles the lock on {@code containerSlot} and returns the new locked state. */
    public boolean toggleLock(int containerSlot) {
        if (containerSlot < 0 || containerSlot >= 64) {
            return false;
        }
        long bit = 1L << containerSlot;
        lockedMask ^= bit;
        markDirty();
        return (lockedMask & bit) != 0L;
    }

    /** Returns the hotbar slot (0–8) bound to {@code sourceSlot}, or {@code null} if unbound. */
    public Integer getBinding(int sourceSlot) {
        int target = getBindingPrimitive(sourceSlot);
        return target >= 0 ? target : null;
    }

    /** Returns the hotbar slot (0–8) bound to {@code sourceSlot}, or {@code -1} if unbound. */
    public int getBindingPrimitive(int sourceSlot) {
        if (sourceSlot < 0 || sourceSlot >= MAX_SLOT_COUNT) {
            return -1;
        }
        return bindTargetBySource[sourceSlot];
    }

    /** Returns {@code true} if {@code sourceSlot} is bound to a hotbar slot (zero allocation). */
    public boolean hasBindingForSource(int sourceSlot) {
        return sourceSlot >= 0 && sourceSlot < MAX_SLOT_COUNT && bindTargetBySource[sourceSlot] >= 0;
    }

    /** Returns {@code true} if at least one inventory slot is bound to {@code hotbarSlot}. */
    public boolean isHotbarBound(int hotbarSlot) {
        return hotbarSlot >= 0 && hotbarSlot < HOTBAR_SLOT_COUNT && hotbarBindCounts[hotbarSlot] > 0;
    }

    /** Returns {@code true} if any slot bindings exist. */
    public boolean hasAnyBindings() {
        return !binds.isEmpty();
    }

    /**
     * Returns the lowest-index inventory slot bound to {@code hotbarSlot}, or {@code null} if none.
     */
    public Integer getSourceBoundToHotbar(int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot >= HOTBAR_SLOT_COUNT || hotbarBindCounts[hotbarSlot] == 0) {
            return null;
        }
        for (int source = HOTBAR_SLOT_COUNT; source < MAX_SLOT_COUNT; source++) {
            if (bindTargetBySource[source] == hotbarSlot) {
                return source;
            }
        }
        return null;
    }

    public Map<Integer, Integer> bindings() {
        return unmodifiableBinds;
    }

    /**
     * Binds an inventory slot (9–40) to a hotbar slot (0–8). Multiple inventory slots may bind to
     * the same hotbar slot (e.g. several utility items sharing one hotbar slot).
     */
    public void setBind(int sourceSlot, int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8 || sourceSlot < 9 || sourceSlot > 40) {
            return;
        }
        int prevTarget = bindTargetBySource[sourceSlot];
        if (prevTarget >= 0) {
            hotbarBindCounts[prevTarget]--;
        }
        bindTargetBySource[sourceSlot] = (byte) hotbarSlot;
        hotbarBindCounts[hotbarSlot]++;
        binds.put(sourceSlot, hotbarSlot);
        markDirty();
    }

    /**
     * Removes any binding involving {@code containerSlot}, whether it is the inventory source
     * (9–40) or the hotbar target (0–8). Returns {@code true} if a binding was removed.
     */
    public boolean unbindAny(int containerSlot) {
        if (containerSlot >= 9 && containerSlot < MAX_SLOT_COUNT) {
            int prevTarget = bindTargetBySource[containerSlot];
            if (prevTarget >= 0) {
                bindTargetBySource[containerSlot] = -1;
                hotbarBindCounts[prevTarget]--;
                binds.remove(containerSlot);
                markDirty();
                return true;
            }
            return false;
        }
        if (containerSlot >= 0 && containerSlot < HOTBAR_SLOT_COUNT && hotbarBindCounts[containerSlot] > 0) {
            for (int source = HOTBAR_SLOT_COUNT; source < MAX_SLOT_COUNT; source++) {
                if (bindTargetBySource[source] == containerSlot) {
                    bindTargetBySource[source] = -1;
                    binds.remove(source);
                }
            }
            hotbarBindCounts[containerSlot] = 0;
            markDirty();
            return true;
        }
        return false;
    }

    @Override
    protected void writeTo(JsonObject root) {
        JsonArray lockedArr = new JsonArray();
        for (int slot = 0; slot < 64; slot++) {
            if ((lockedMask & (1L << slot)) != 0L) {
                lockedArr.add(slot);
            }
        }
        root.add("locked", lockedArr);

        JsonObject bindsObj = new JsonObject();
        for (int source = HOTBAR_SLOT_COUNT; source < MAX_SLOT_COUNT; source++) {
            int target = bindTargetBySource[source];
            if (target >= 0) {
                bindsObj.addProperty(String.valueOf(source), target);
            }
        }
        root.add("binds", bindsObj);
    }

    @Override
    protected void readFrom(JsonObject root, int fileVersion) {
        if (root.has("locked") && root.get("locked").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("locked")) {
                if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                    int slot = el.getAsInt();
                    if (slot >= 0 && slot < 64) {
                        lockedMask |= (1L << slot);
                    }
                }
            }
        }
        if (root.has("binds") && root.get("binds").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("binds").entrySet()) {
                JsonElement val = entry.getValue();
                if (val == null || !val.isJsonPrimitive() || !val.getAsJsonPrimitive().isNumber()) {
                    continue;
                }
                try {
                    int source = Integer.parseInt(entry.getKey());
                    int target = val.getAsInt();
                    if (target >= 0 && target <= 8 && source >= 9 && source <= 40) {
                        int prevTarget = bindTargetBySource[source];
                        if (prevTarget >= 0) {
                            hotbarBindCounts[prevTarget]--;
                        }
                        bindTargetBySource[source] = (byte) target;
                        hotbarBindCounts[target]++;
                        binds.put(source, target);
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore malformed individual entries rather than discarding the whole store.
                }
            }
        }
    }

    @Override
    protected void clearMemory() {
        lockedMask = 0L;
        binds.clear();
        Arrays.fill(bindTargetBySource, (byte) -1);
        Arrays.fill(hotbarBindCounts, (byte) 0);
    }
}
