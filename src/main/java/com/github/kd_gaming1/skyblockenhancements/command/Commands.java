package com.github.kd_gaming1.skyblockenhancements.command;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.Preset;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import eu.midnightdust.lib.config.MidnightConfig;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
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
                    .then(literal("config").executes(Commands::openConfig))
                    .then(literal("prices").executes(ctx -> openInGame(ctx, () -> PriceTooltip.openEditor(null))))
                    .then(literal("slots")
                            .executes(ctx -> openInGame(ctx, () -> SlotManager.openEditor(null)))
                            .then(literal("layout")
                                    .then(argument("name", StringArgumentType.greedyString())
                                            .suggests(Commands::suggestSlotLayouts)
                                            .executes(Commands::switchSlotLayout))))
                    .then(literal("buttons")
                            .executes(Commands::openButtonEditor)
                            .then(literal("edit").executes(Commands::openButtonEditor))
                            .then(literal("preset")
                                    .then(argument("name", StringArgumentType.greedyString())
                                            .suggests(Commands::suggestPresets)
                                            .executes(Commands::switchPreset))));

            var rootNode = dispatcher.register(root);
            dispatcher.register(literal("sbe").executes(Commands::openConfig).redirect(rootNode));
        });
    }

    private static int openConfig(CommandContext<FabricClientCommandSource> ctx) {
        return openInGame(ctx, () -> {
            try {
                Minecraft client = Minecraft.getInstance();
                GuiContext.closeOpenContainer(); // The command may come from a button in one.
                client.gui.setScreen(MidnightConfig.getScreen(client.gui.screen(), SkyblockEnhancements.MOD_ID));
            } catch (Exception e) {
                SkyblockEnhancements.LOGGER.error("Failed to open config menu", e);
            }
        });
    }

    private static int openButtonEditor(CommandContext<FabricClientCommandSource> ctx) {
        return openInGame(ctx, () -> InventoryButtons.openEditor(null));
    }

    private static int openInGame(CommandContext<FabricClientCommandSource> ctx, Runnable open) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            ctx.getSource().sendError(Component.translatable("skyblock_enhancements.command.not_in_game"));
            return 0;
        }
        // Schedule to next tick so the chat screen closes before the other one opens.
        client.schedule(open);
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestPresets(
            CommandContext<FabricClientCommandSource> ctx, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        for (Preset preset : InventoryButtons.getPresets()) {
            if (preset.name().toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(preset.name());
            }
            if (!preset.id().equalsIgnoreCase(preset.name())
                    && preset.id().toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(preset.id());
            }
        }
        return builder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestSlotLayouts(
            CommandContext<FabricClientCommandSource> ctx, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        for (SlotLayout layout : SlotManager.layouts()) {
            if (layout.name().toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(layout.name());
            }
        }
        return builder.buildFuture();
    }

    private static int switchSlotLayout(CommandContext<FabricClientCommandSource> ctx) {
        String requested = StringArgumentType.getString(ctx, "name");
        SlotLayout layout = SlotManager.findLayout(requested);
        if (layout == null) {
            ctx.getSource().sendError(Component.translatable("skyblock_enhancements.slot_layout.not_found", requested));
            return 0;
        }
        return SlotManager.switchLayout(layout.id()) ? 1 : 0; // It says on the screen what happened.
    }

    private static int switchPreset(CommandContext<FabricClientCommandSource> ctx) {
        String requested = StringArgumentType.getString(ctx, "name");
        Preset switched = InventoryButtons.switchPreset(requested);
        if (switched == null) {
            ctx.getSource().sendError(Component.translatable(
                    "skyblock_enhancements.invbuttons.command.preset_not_found", requested));
            return 0;
        }
        InventoryButtons.turnOn();
        ctx.getSource().sendFeedback(Component.translatable(
                "skyblock_enhancements.invbuttons.command.preset_switched", switched.name()));
        return 1;
    }
}
