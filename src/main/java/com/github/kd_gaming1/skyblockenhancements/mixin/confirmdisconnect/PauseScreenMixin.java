package com.github.kd_gaming1.skyblockenhancements.mixin.confirmdisconnect;

import com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect.ConfirmDisconnect;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
//? if <26.4 {
/*import org.spongepowered.asm.mixin.injection.Slice;
*///?}
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Intercepts the multiplayer disconnect button on {@link PauseScreen} to require confirmation when
 * enabled in config.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin extends Screen {

    @Unique
    private final ConfirmDisconnect sbe$confirmDisconnect = new ConfirmDisconnect();

    protected PauseScreenMixin(Component title) {
        super(title);
    }

    //? if >=26.4 {
    @ModifyArg(
            method = "createPauseMenu",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/screens/reporting/DraftIconButton;<init>(IILnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;Lnet/minecraft/client/gui/components/Tooltip;Ljava/util/function/Predicate;)V"),
            index = 3)
    //?} else {
    /*@ModifyArg(
            method = "createPauseMenu",
            slice =
                    @Slice(
                            from =
                                    @At(
                                            value = "INVOKE",
                                            target =
                                                    "Lnet/minecraft/network/chat/CommonComponents;disconnectButtonLabel(Z)Lnet/minecraft/network/chat/Component;")),
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/components/Button;builder(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/components/Button$OnPress;)Lnet/minecraft/client/gui/components/Button$Builder;",
                            ordinal = 0),
            index = 1)
    *///?}
    private Button.OnPress sbe$wrapDisconnectButton(Button.OnPress original) {
        return sbe$confirmDisconnect.wrapDisconnectAction(
                (PauseScreen) (Object) this, this.minecraft, original);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void sbe$tickConfirmDisconnect(CallbackInfo ci) {
        sbe$confirmDisconnect.onTick();
    }
}
