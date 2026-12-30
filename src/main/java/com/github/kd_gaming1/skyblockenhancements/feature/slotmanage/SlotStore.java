package com.github.kd_gaming1.skyblockenhancements.feature.slotmanage;

import com.github.kd_gaming1.skyblockenhancements.io.ProfileScopedStore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What each SkyBlock profile has of its own: its locks, the binds of the default layout, and which layout is active.
 * Everything except the methods about the profile is about the active layout, which can also be one from the
 * {@link SlotLayoutList}. Changing that one changes it for all profiles.
 *
 * <p>Indices use {@link net.minecraft.world.inventory.Slot#getContainerSlot()} (0–40), which is
 * stable across every container screen. Hotbar slots are 0–8; main inventory, armor, and offhand
 * slots are 9–40.
 */
public final class SlotStore extends ProfileScopedStore {

    private static final String FILE_NAME = "slot_locks.json";
    /** Still 1, as {@code layout} is all that was added. Older versions of the mod ignore it. */
    private static final int VERSION = 1;
    private static final int NO_SLOT = -1;

    /** Null if there is only the default layout. */
    private final SlotLayoutList layoutList;

    /** Used by the default layout, and by all others without locks of their own. */
    private long profileLocks;
    /** The default layout on this profile. */
    private LayoutSlots defaultSlots = LayoutSlots.EMPTY;
    /** The layout for everywhere that has none of its own, see {@link #normalId}. */
    private String chosenId = SlotLayout.DEFAULT_ID;
    private String activeId = SlotLayout.DEFAULT_ID;
    private LayoutSlots active = LayoutSlots.EMPTY;

    // The active layout again, without HashSet/Integer boxing on render paths. See refreshActive().
    /** Bitmask of locked container slots (0–63). */
    private long lockedMask;
    private final byte[] bindTargetBySource = new byte[LayoutSlots.SLOTS];
    private final byte[] hotbarBindCounts = new byte[LayoutSlots.HOTBAR_SLOTS];

    /** The inventory slot each hotbar slot was last swapped with. Not saved. */
    private final byte[] lastSwapSources = new byte[LayoutSlots.HOTBAR_SLOTS];
    private int revision;
    /** Null when not on SkyBlock. Stays while profiles load. */
    private String island;
    /** Picked by hand until the next island, see {@link #switchTo}. Null if none. Stays while profiles load. */
    private String temporaryId;
    /** The active layout the player was last told about. Null before the first one. Stays while profiles load. */
    private String knownId;

    public SlotStore() {
        this(null);
    }

    public SlotStore(SlotLayoutList layoutList) {
        super(FILE_NAME, VERSION, "skyblock_enhancements.file.slot_locks");
        this.layoutList = layoutList;
        clearMemory();
    }

    // ── Profile ─────────────────────────────────────────────────────────────────

    public String activeId() {
        return activeId;
    }

    /** The layout for {@link LayoutUse#EVERYWHERE}. */
    public String everywhereId() {
        return normalId(chosenId);
    }

    /** Changes whenever another layout gets active, or something changes in it. */
    public int revision() {
        return revision;
    }

    /**
     * Uses another layout. This is saved, unless that layout or the current island has to do with switching by
     * island. It then lasts until the next island.
     */
    public void switchTo(String layoutId) {
        activate(layoutId);
        if (activeId.equals(normalId(activeId)) && layoutForIsland() == null) {
            chosenId = activeId;
            temporaryId = null;
            markDirty();
        } else {
            temporaryId = activeId;
        }
    }

    /** Switches to the layout of the island, or back to the one from before. */
    public void setIsland(String newIsland) {
        if (!Objects.equals(newIsland, island)) {
            island = newIsland;
            temporaryId = null;
            activateForIsland();
        }
    }

    private void activateForIsland() {
        if (temporaryId != null && layoutList.findById(temporaryId) != null) {
            activate(temporaryId);
            return;
        }
        SlotLayout layout = layoutForIsland();
        activate(layout != null ? layout.id() : normalId(chosenId));
    }

    /** Whether another layout is active than the player knows about, which they do after this. */
    public boolean pollSwitched() {
        if (!isLoaded()) {
            return false;
        }
        boolean switched = knownId != null && !knownId.equals(activeId);
        markKnown();
        return switched;
    }

    /** For when the player has chosen the active layout, or was told about it. */
    public void markKnown() {
        knownId = activeId;
    }

    private SlotLayout layoutForIsland() {
        return layoutList != null ? layoutList.forIsland(island) : null;
    }

    /** {@code layoutId}, or the default layout if that one is gone or only for some islands now. */
    private String normalId(String layoutId) {
        SlotLayout layout = layoutList != null ? layoutList.findById(layoutId) : null;
        return layout != null && layout.islands().isEmpty() ? layoutId : SlotLayout.DEFAULT_ID;
    }

    /** Everything the slot editor can change, for {@link #apply}. */
    public SlotSetup toSetup(SlotLook look) {
        List<SlotLayout> layouts = layoutList.all().stream()
                .map(layout -> layout.isDefault() ? layout.withSlots(defaultSlots) : layout)
                .toList();
        return new SlotSetup(layouts, activeId, everywhereId(), profileLocks, look);
    }

    /**
     * Uses what was changed in the slot editor, and returns that. If it is no longer the {@code sameProfile} as in
     * {@code opened}, this leaves out what is only for that one. What was picked by hand for this island ends if any
     * layout is used in other places now.
     */
    public SlotSetup apply(SlotSetup opened, SlotSetup edited, boolean sameProfile) {
        SlotSetup used = sameProfile ? edited : edited.withProfilePartOf(opened);
        layoutList.save(used.layouts());
        if (sameProfile) {
            defaultSlots = used.defaultLayout().slots().withOwnLocks(null);
            profileLocks = used.profileLocks();
            if (!used.everywhereId().equals(opened.everywhereId())) {
                chosenId = used.everywhereId(); // Otherwise it may just be missing until its file can be read again.
            }
            markDirty();
        }
        if (!used.hasSameUses(opened)) {
            temporaryId = null;
        }
        activateForIsland();
        return used;
    }

    /** Uses the default layout if there is no such layout, such as after deleting it on another profile. */
    private void activate(String layoutId) {
        SlotLayout layout = layoutList != null ? layoutList.findById(layoutId) : null;
        boolean isDefault = layout == null || layout.isDefault();
        activeId = isDefault ? SlotLayout.DEFAULT_ID : layoutId;
        active = isDefault ? defaultSlots : layout.slots();
        Arrays.fill(lastSwapSources, (byte) NO_SLOT);
        refreshActive();
    }

    private void editActive(LayoutSlots changed) {
        active = changed;
        if (activeId.equals(SlotLayout.DEFAULT_ID)) {
            defaultSlots = changed;
            markDirty();
        } else {
            layoutList.saveSlots(activeId, changed);
        }
        refreshActive();
    }

    private void refreshActive() {
        lockedMask = active.ownLocks() != null ? active.ownLocks() : profileLocks;
        Arrays.fill(bindTargetBySource, (byte) NO_SLOT);
        Arrays.fill(hotbarBindCounts, (byte) 0);
        active.binds().forEach((source, hotbar) -> {
            bindTargetBySource[source] = hotbar.byteValue();
            hotbarBindCounts[hotbar]++;
        });
        revision++;
    }

    // ── Locks ───────────────────────────────────────────────────────────────────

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
        long changed = lockedMask ^ (1L << containerSlot);
        if (active.ownLocks() != null) {
            editActive(active.withOwnLocks(changed));
        } else {
            profileLocks = changed;
            refreshActive();
            markDirty();
        }
        return isLocked(containerSlot);
    }

    // ── Binds ───────────────────────────────────────────────────────────────────

    /** Returns the hotbar slot (0–8) bound to {@code sourceSlot}, or {@code null} if unbound. */
    public Integer getBinding(int sourceSlot) {
        int target = getBindingPrimitive(sourceSlot);
        return target >= 0 ? target : null;
    }

    /** Returns the hotbar slot (0–8) bound to {@code sourceSlot}, or {@code -1} if unbound. */
    public int getBindingPrimitive(int sourceSlot) {
        if (sourceSlot < 0 || sourceSlot >= LayoutSlots.SLOTS) {
            return NO_SLOT;
        }
        return bindTargetBySource[sourceSlot];
    }

    /** Returns {@code true} if {@code sourceSlot} is bound to a hotbar slot (zero allocation). */
    public boolean hasBindingForSource(int sourceSlot) {
        return getBindingPrimitive(sourceSlot) >= 0;
    }

    /** Returns {@code true} if at least one inventory slot is bound to {@code hotbarSlot}. */
    public boolean isHotbarBound(int hotbarSlot) {
        return LayoutSlots.isHotbar(hotbarSlot) && hotbarBindCounts[hotbarSlot] > 0;
    }

    /** Returns {@code true} if any slot bindings exist. */
    public boolean hasAnyBindings() {
        return !active.binds().isEmpty();
    }

    /**
     * Returns the inventory slot bound to {@code hotbarSlot} that it was last swapped with, so that swapping again
     * undoes that. Otherwise the lowest-index one, or {@code null} if none.
     */
    public Integer getSourceBoundToHotbar(int hotbarSlot) {
        if (!isHotbarBound(hotbarSlot)) {
            return null;
        }
        int last = lastSwapSources[hotbarSlot];
        if (getBindingPrimitive(last) == hotbarSlot) {
            return last;
        }
        for (int source = LayoutSlots.HOTBAR_SLOTS; source < LayoutSlots.SLOTS; source++) {
            if (bindTargetBySource[source] == hotbarSlot) {
                return source;
            }
        }
        return null;
    }

    /** Remembers a swap for {@link #getSourceBoundToHotbar}. */
    public void onSwapped(int sourceSlot) {
        int hotbarSlot = getBindingPrimitive(sourceSlot);
        if (hotbarSlot >= 0) {
            lastSwapSources[hotbarSlot] = (byte) sourceSlot;
        }
    }

    public Map<Integer, Integer> bindings() {
        return active.binds();
    }

    /**
     * Binds an inventory slot (9–40) to a hotbar slot (0–8). Multiple inventory slots may bind to
     * the same hotbar slot (e.g. several utility items sharing one hotbar slot).
     */
    public void setBind(int sourceSlot, int hotbarSlot) {
        LayoutSlots changed = active.withBind(sourceSlot, hotbarSlot);
        if (!changed.equals(active)) {
            editActive(changed);
        }
    }

    /**
     * Removes any binding involving {@code containerSlot}, whether it is the inventory source
     * (9–40) or the hotbar target (0–8). Returns {@code true} if a binding was removed.
     */
    public boolean unbindAny(int containerSlot) {
        LayoutSlots changed = active.withoutBindsOf(containerSlot);
        if (changed.equals(active)) {
            return false;
        }
        editActive(changed);
        return true;
    }

    // ── File ────────────────────────────────────────────────────────────────────

    @Override
    protected void writeTo(JsonObject root) {
        root.addProperty("layout", chosenId);
        root.add("locked", SlotJson.writeLocks(profileLocks));
        root.add("binds", SlotJson.writeBinds(defaultSlots.binds()));
    }

    @Override
    protected void readFrom(JsonObject root, int fileVersion) {
        profileLocks = SlotJson.readLocks(root.get("locked"));
        JsonElement binds = root.get("binds");
        // Test versions before 2.1.1 was released had the default layout in here.
        if (binds == null
                && root.get("layouts") instanceof JsonObject layouts
                && layouts.get(SlotLayout.DEFAULT_ID) instanceof JsonObject layout) {
            binds = layout.get("binds");
        }
        defaultSlots = new LayoutSlots(SlotJson.readBinds(binds), null);
        chosenId = SlotJson.readString(root.get("layout"));
    }

    @Override
    protected void onLoaded() {
        activateForIsland();
    }

    @Override
    protected void clearMemory() {
        profileLocks = 0L;
        defaultSlots = LayoutSlots.EMPTY;
        chosenId = SlotLayout.DEFAULT_ID;
        activeId = SlotLayout.DEFAULT_ID;
        active = LayoutSlots.EMPTY;
        Arrays.fill(lastSwapSources, (byte) NO_SLOT);
        refreshActive();
    }
}
