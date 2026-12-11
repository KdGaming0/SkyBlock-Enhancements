package com.github.kd_gaming1.skyblockenhancements.feature.nodoublesneak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Pose;
import org.junit.jupiter.api.Test;

class NoDoubleSneakFilterTest {

    private static final EntityDataSerializer<Byte> BYTE_SERIALIZER =
            EntityDataSerializer.forValueType(null);
    private static final EntityDataSerializer<Pose> POSE_SERIALIZER =
            EntityDataSerializer.forValueType(null);

    @Test
    void dropsStaleStandingWhileSneaking() {
        assertFalse(NoDoubleSneakFilter.shouldKeepPose(Pose.STANDING, true));
        assertTrue(NoDoubleSneakFilter.shouldKeepPose(Pose.CROUCHING, true));
        assertTrue(NoDoubleSneakFilter.shouldKeepPose(Pose.SWIMMING, true));
    }

    @Test
    void dropsStaleCrouchingWhileNotSneaking() {
        assertFalse(NoDoubleSneakFilter.shouldKeepPose(Pose.CROUCHING, false));
        assertTrue(NoDoubleSneakFilter.shouldKeepPose(Pose.STANDING, false));
        assertTrue(NoDoubleSneakFilter.shouldKeepPose(Pose.FALL_FLYING, false));
    }

    @Test
    void returnsOriginalListWhenNothingContradicts() {
        var keep = List.<SynchedEntityData.DataValue<?>>of(
                new SynchedEntityData.DataValue<>(0, BYTE_SERIALIZER, (byte) 1),
                new SynchedEntityData.DataValue<>(6, POSE_SERIALIZER, Pose.CROUCHING));

        List<SynchedEntityData.DataValue<?>> result =
                NoDoubleSneakFilter.filterPoseValues(keep, true, POSE_SERIALIZER);
        assertSame(keep, result);
    }

    @Test
    void filtersOutOnlyContradictingPoseEntries() {
        var flags = new SynchedEntityData.DataValue<>(0, BYTE_SERIALIZER, (byte) 2);
        var staleStanding = new SynchedEntityData.DataValue<>(6, POSE_SERIALIZER, Pose.STANDING);
        var values = List.<SynchedEntityData.DataValue<?>>of(flags, staleStanding);

        List<SynchedEntityData.DataValue<?>> result =
                NoDoubleSneakFilter.filterPoseValues(values, true, POSE_SERIALIZER);
        assertEquals(1, result.size());
        assertSame(flags, result.getFirst());
    }
}
