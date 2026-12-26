package com.github.kd_gaming1.skyblockenhancements.feature.nodoublesneak;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Pose;

/**
 * Filters out stale server {@link EntityDataSerializers#POSE} updates for the local player when
 * they contradict the player's current shift-key state, preventing camera bounce on high ping.
 */
public final class NoDoubleSneakFilter {

    private NoDoubleSneakFilter() {}

    /**
     * Returns {@code values} unchanged unless the feature is enabled, {@code entityId} is the local
     * player, and at least one pose entry contradicts the local shift-key state.
     */
    public static List<SynchedEntityData.DataValue<?>> filterForEntity(
            int entityId, List<SynchedEntityData.DataValue<?>> values) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.noDoubleSneak
                || values == null
                || values.isEmpty()) {
            return values;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getId() != entityId) {
            return values;
        }
        return filterPoseValues(values, mc.player.isShiftKeyDown(), EntityDataSerializers.POSE);
    }

    /**
     * Pure filtering helper: returns {@code values} directly (zero allocation) if no entry is
     * dropped, or a new list with contradicting pose entries removed.
     */
    static List<SynchedEntityData.DataValue<?>> filterPoseValues(
            List<SynchedEntityData.DataValue<?>> values,
            boolean sneaking,
            EntityDataSerializer<?> poseSerializer) {
        int size = values.size();
        boolean anyDropped = false;
        for (int i = 0; i < size; i++) {
            if (isContradictingPose(values.get(i), sneaking, poseSerializer)) {
                anyDropped = true;
                break;
            }
        }
        if (!anyDropped) {
            return values;
        }

        List<SynchedEntityData.DataValue<?>> filtered = new ArrayList<>(size - 1);
        for (int i = 0; i < size; i++) {
            SynchedEntityData.DataValue<?> entry = values.get(i);
            if (!isContradictingPose(entry, sneaking, poseSerializer)) {
                filtered.add(entry);
            }
        }
        return filtered;
    }

    static boolean shouldKeepPose(Pose pose, boolean sneaking) {
        return sneaking ? pose != Pose.STANDING : pose != Pose.CROUCHING;
    }

    private static boolean isContradictingPose(
            SynchedEntityData.DataValue<?> entry,
            boolean sneaking,
            EntityDataSerializer<?> poseSerializer) {
        if (entry.serializer() != poseSerializer) {
            return false;
        }
        return entry.value() instanceof Pose pose && !shouldKeepPose(pose, sneaking);
    }
}
