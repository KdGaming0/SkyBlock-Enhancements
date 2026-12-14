package com.github.kd_gaming1.skyblockenhancements.mixin.tooltipscroll;

//? if >=26.4 {
import net.minecraft.client.gui.components.inventory.SlotWidget;
//?}
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
//? if <26.4 {
/*import net.minecraft.world.inventory.Slot;*/
//?}
import org.spongepowered.asm.mixin.Mixin;
//? if >=26.4 {
import org.spongepowered.asm.mixin.gen.Invoker;
//?} else {
/*import org.spongepowered.asm.mixin.gen.Accessor;*/
//?}

/** Exposes the currently hovered slot on {@link AbstractContainerScreen} for tooltip identity. */
@Mixin(AbstractContainerScreen.class)
public interface HoveredSlotAccessor {

    //? if >=26.4 {
    @Invoker("getHoveredSlot")
    SlotWidget skyblockenhancements$getHoveredSlotWidget();
    //?} else {
    /*@Accessor("hoveredSlot")
    Slot skyblockenhancements$getHoveredSlot();*/
    //?}
}
