package com.github.kd_gaming1.skyblockenhancements.command;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.mojang.brigadier.context.CommandContext;
import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Commands {

    private Commands() {}

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var root = literal("skyblockenhancements")
                    .executes(Commands::openConfig)
                    .then(literal("config").executes(Commands::openConfig));

            var rootNode = dispatcher.register(root);
            dispatcher.register(literal("sbe").executes(Commands::openConfig).redirect(rootNode));
        });
    }

    private static int openConfig(CommandContext<FabricClientCommandSource> ctx) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            ctx.getSource().sendError(Component.translatable("skyblock_enhancements.command.not_in_game"));
            return 0;
        }

        // Schedule to next tick so the chat screen closes before the config screen opens.
        client.schedule(() -> {
            try {
                client.gui.setScreen(MidnightConfig.getScreen(client.gui.screen(), SkyblockEnhancements.MOD_ID));
            } catch (Exception e) {
                SkyblockEnhancements.LOGGER.error("Failed to open config menu", e);
            }
        });
        return 1;
    }
}
