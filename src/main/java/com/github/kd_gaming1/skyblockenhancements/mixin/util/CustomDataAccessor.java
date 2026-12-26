package com.github.kd_gaming1.skyblockenhancements.mixin.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Strictly read-only accessor to {@link CustomData}'s underlying {@link CompoundTag}, avoiding
 * deep-copying entire SkyBlock item NBT trees on hover or drop checks.
 *
 * <p>Callers MUST NEVER mutate or leak the returned tag.
 */
@Mixin(CustomData.class)
public interface CustomDataAccessor {

    @Accessor("tag")
    CompoundTag sbe$getTag();
}
