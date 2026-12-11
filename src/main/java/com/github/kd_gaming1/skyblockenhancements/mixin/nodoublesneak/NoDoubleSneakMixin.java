package com.github.kd_gaming1.skyblockenhancements.mixin.nodoublesneak;

import com.github.kd_gaming1.skyblockenhancements.feature.nodoublesneak.NoDoubleSneakFilter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Suppresses conflicting server {@code POSE} updates for the local player when sneaking/unsneaking
 * rapidly on high ping. Other players are unaffected.
 */
@Mixin(ClientPacketListener.class)
public abstract class NoDoubleSneakMixin {

    @WrapOperation(
            method = "handleSetEntityData",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/network/syncher/SynchedEntityData;assignValues(Ljava/util/List;)V"))
    private void sbe$filterStaleLocalPose(
            SynchedEntityData instance,
            List<SynchedEntityData.DataValue<?>> values,
            Operation<Void> original,
            @Local(argsOnly = true) ClientboundSetEntityDataPacket packet) {
        original.call(instance, NoDoubleSneakFilter.filterForEntity(packet.id(), values));
    }
}
