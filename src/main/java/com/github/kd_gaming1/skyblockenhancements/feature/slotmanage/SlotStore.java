package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.ProfileScopedStore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Per-profile store for locked inventory slots and 1-to-1 inventory→hotbar slot bindings.
 *
 * <p>Indices use {@link net.minecraft.world.inventory.Slot#getContainerSlot()} (0–40), which is
 * stable across every container screen. Hotbar slots are 0–8; main inventory, armor, and offhand
 * slots are 9–40.
 */
public final class SlotStore extends ProfileScopedStore {

    private static final String FILE_NAME = "slot_locks.json";
    private static final int VERSION = 1;

    private final Set<Integer> locked = new HashSet<>();
    private final Map<Integer, Integer> binds = new HashMap<>();

    public SlotStore() {
        super(FILE_NAME, VERSION);
    }

    public boolean isLocked(int containerSlot) {
        return locked.contains(containerSlot);
    }

    /** Toggles the lock on {@code containerSlot} and returns the new locked state. */
    public boolean toggleLock(int containerSlot) {
        boolean nowLocked = locked.add(containerSlot);
        if (!nowLocked) {
            locked.remove(containerSlot);
        }
        markDirty();
        return nowLocked;
    }

    /** Returns the hotbar slot (0–8) bound to {@code sourceSlot}, or {@code null} if unbound. */
    public Integer getBinding(int sourceSlot) {
        return binds.get(sourceSlot);
    }

    /**
     * Returns the lowest-index inventory slot bound to {@code hotbarSlot}, or {@code null} if none.
     */
    public Integer getSourceBoundToHotbar(int hotbarSlot) {
        Integer best = null;
        for (Map.Entry<Integer, Integer> entry : binds.entrySet()) {
            if (entry.getValue() == hotbarSlot && (best == null || entry.getKey() < best)) {
                best = entry.getKey();
            }
        }
        return best;
    }

    public Map<Integer, Integer> bindings() {
        return Collections.unmodifiableMap(binds);
    }

    /**
     * Binds an inventory slot (9–40) to a hotbar slot (0–8). Multiple inventory slots may bind to
     * the same hotbar slot (e.g. several utility items sharing one hotbar slot).
     */
    public void setBind(int sourceSlot, int hotbarSlot) {
        if (hotbarSlot < 0 || hotbarSlot > 8 || sourceSlot < 9 || sourceSlot > 40) {
            return;
        }
        binds.put(sourceSlot, hotbarSlot);
        markDirty();
    }

    /**
     * Removes any binding involving {@code containerSlot}, whether it is the inventory source
     * (9–40) or the hotbar target (0–8). Returns {@code true} if a binding was removed.
     */
    public boolean unbindAny(int containerSlot) {
        if (binds.remove(containerSlot) != null) {
            markDirty();
            return true;
        }
        if (containerSlot >= 0 && containerSlot <= 8
                && binds.values().removeIf(target -> target == containerSlot)) {
            markDirty();
            return true;
        }
        return false;
    }

    @Override
    protected void writeTo(JsonObject root) {
        JsonArray lockedArr = new JsonArray();
        locked.stream().sorted().forEach(lockedArr::add);
        root.add("locked", lockedArr);

        JsonObject bindsObj = new JsonObject();
        binds.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> bindsObj.addProperty(String.valueOf(entry.getKey()), entry.getValue()));
        root.add("binds", bindsObj);
    }

    @Override
    protected void readFrom(JsonObject root, int fileVersion) {
        if (root.has("locked") && root.get("locked").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("locked")) {
                if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                    locked.add(el.getAsInt());
                }
            }
        }
        if (root.has("binds") && root.get("binds").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("binds").entrySet()) {
                try {
                    int source = Integer.parseInt(entry.getKey());
                    int target = entry.getValue().getAsInt();
                    if (target >= 0 && target <= 8 && source >= 9 && source <= 40) {
                        binds.put(source, target);
                    }
                } catch (NumberFormatException | UnsupportedOperationException ignored) {
                    // Ignore malformed individual entries rather than discarding the whole store.
                }
            }
        }
    }

    @Override
    protected void clearMemory() {
        locked.clear();
        binds.clear();
    }
}
