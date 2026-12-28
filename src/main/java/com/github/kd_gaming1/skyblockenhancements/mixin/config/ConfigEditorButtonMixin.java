package com.github.kd_gaming1.skyblockenhancements.mixin.config;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import eu.midnightdust.lib.config.EntryInfo;
import eu.midnightdust.lib.config.MidnightConfigListWidget;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Puts the buttons that open an editor right below the setting they belong to. */
@Mixin(value = MidnightConfigListWidget.class, remap = false)
public abstract class ConfigEditorButtonMixin {

    /** Not required, since another mod can bring a newer MidnightLib. The rows are only text then. */
    @ModifyVariable(method = "addButton", at = @At("HEAD"), argsOnly = true, require = 0)
    private List<AbstractWidget> sbe$addEditorButton(
            List<AbstractWidget> buttons, List<AbstractWidget> original, Component text, EntryInfo info) {
        return SkyblockEnhancementsConfig.withEditorButton(
                info, buttons, ((MidnightConfigListWidget) (Object) this).getWidth());
    }
}
