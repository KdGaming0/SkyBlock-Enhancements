package com.github.kd_gaming1.skyblockenhancements.mixin.slotmanage;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For drawing shapes that vanilla has no method for. */
@Mixin(GuiGraphicsExtractor.class)
public interface GuiGraphicsAccessor {

    @Accessor("guiRenderState")
    GuiRenderState sbe$getGuiRenderState();
}
