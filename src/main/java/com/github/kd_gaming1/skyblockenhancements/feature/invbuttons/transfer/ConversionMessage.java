package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.transfer.InventoryButtonsMod.Converted;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/** Says in the chat, once, that the buttons of the mod Inventory Buttons were copied on the first start. */
public final class ConversionMessage {

    /** Three seconds, so that what the server says on joining does not push it away. */
    private static final int DELAY_TICKS = 60;

    private static Component pending;
    private static int ticksInWorld;

    private ConversionMessage() {}

    public static void showAfterJoining(Converted converted, boolean modInstalled) {
        pending = build(converted.enabled(), modInstalled);
        ClientTickEvents.END_CLIENT_TICK.register(ConversionMessage::tick);
    }

    private static void tick(Minecraft client) {
        if (pending == null) {
            return;
        }
        if (client.player == null) {
            ticksInWorld = 0;
        } else if (++ticksInWorld >= DELAY_TICKS) {
            client.player.sendSystemMessage(pending);
            pending = null;
        }
    }

    static Component build(boolean enabled, boolean modInstalled) {
        String state = enabled ? "on" : "off";
        MutableComponent message = Component.empty()
                .append(text(modInstalled ? "title" : "title.mod_removed").withStyle(ChatFormatting.GOLD));
        if (modInstalled) {
            message.append(CommonComponents.NEW_LINE)
                    .append(text("remove_mod." + state)
                            .withStyle(enabled ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        }
        return message.append(CommonComponents.NEW_LINE)
                .append(text("open." + state).withStyle(style -> style.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent.RunCommand("/sbe buttons"))
                        .withHoverEvent(new HoverEvent.ShowText(text("open.tip")))));
    }

    private static MutableComponent text(String key) {
        return Component.translatable("skyblock_enhancements.invbuttons.converted." + key);
    }
}
