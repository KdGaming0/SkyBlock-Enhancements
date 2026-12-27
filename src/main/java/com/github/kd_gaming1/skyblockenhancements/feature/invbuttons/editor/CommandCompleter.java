package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.editor;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** The same suggestions for a command as in the chat: from the server, and from mods with client commands. */
final class CommandCompleter {

    private CommandCompleter() {}

    /** Empty for a chat message, which has no slash. */
    static CompletableFuture<Suggestions> suggest(String text, int cursor) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null || !text.startsWith("/") || cursor < 1) {
            return Suggestions.empty();
        }
        StringReader command = new StringReader(text);
        command.skip(); // The slash. The positions of the suggestions still count it.
        //? if >=26.4 {
        return connection.commandSuggestions()
                .parse(command, connection.getSuggestionsProvider())
                .computeSuggestions(cursor);
        //?} else {
        /*var commands = connection.getCommands();
        return commands.getCompletionSuggestions(
                commands.parse(command, connection.getSuggestionsProvider()), cursor);
        *///?}
    }
}
