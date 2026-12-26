package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringUtil;

/** Runs the action bound to a clicked button. Each click performs exactly one action. */
public final class ButtonActions {

    private static final Pattern HOST_WITH_PORT = Pattern.compile("[^/?#:@]+:\\d{1,5}([/?#].*)?");

    private ButtonActions() {}

    static void execute(Screen screen, ShortcutButton button, ButtonAction action) {
        String playerName = Minecraft.getInstance().getUser().getName();
        switch (action) {
            case RunCommand(var command) -> {
                if (sendCommandOrChat(resolvePlaceholders(command, playerName))) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
                }
            }
            case CopyText(var text) -> {
                String resolved = resolvePlaceholders(text, playerName);
                if (!resolved.isEmpty()) {
                    Minecraft.getInstance().keyboardHandler.setClipboard(resolved);
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
                    InventoryButtons.showButtonFeedback(
                            button.id(),
                            Component.translatable("skyblock_enhancements.invbuttons.tooltip.copied")
                                    .withStyle(ChatFormatting.GREEN));
                }
            }
            case OpenUrl(var url) -> {
                URI uri = parseSafeHttpUri(resolvePlaceholders(url, playerName));
                if (uri != null) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
                    ConfirmLinkScreen.confirmLinkNow(screen, uri, false);
                } else {
                    showProblem(button.id(), "invalid_link");
                }
            }
            case SwitchPreset(var presetId) -> {
                if (InventoryButtons.switchPreset(presetId) != null) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.15f);
                } else {
                    showProblem(button.id(), "choose_preset");
                }
            }
            case OpenScreen(var target) -> {
                if (ButtonScreens.open(target)) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
                } else {
                    showProblem(button.id(), "screen_unavailable");
                }
            }
            case ToggleSetting(var setting) -> toggleSetting(button.id(), setting);
            case UnknownAction _ -> {}
        }
    }

    private static void showProblem(String buttonId, String key) {
        HudFeedback.playClick(false);
        InventoryButtons.showButtonFeedback(buttonId, ButtonRenderer.problem(key));
    }

    /**
     * Replaces supported template placeholders (currently {@code {player}}) with runtime values.
     */
    public static String resolvePlaceholders(String template, String playerName) {
        if (template == null || template.isEmpty() || !template.contains("{")) {
            return template != null ? template : "";
        }
        String safeName = playerName != null ? playerName : "";
        return template.replace("{player}", safeName);
    }

    /** Whether a link typed in the editor opens something. */
    static boolean isUsableLink(String template) {
        return parseSafeHttpUri(resolvePlaceholders(template, "Player")) != null;
    }

    /**
     * Parses {@code raw} as an {@code http} or {@code https} URI, returning {@code null} otherwise. A link
     * without a scheme, such as {@code wiki.hypixel.net} or {@code localhost:8100}, gets {@code https}.
     */
    public static URI parseSafeHttpUri(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = firstLine(raw).trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            // Java would read the host in front of a port as the scheme.
            boolean hasPort = HOST_WITH_PORT.matcher(trimmed).matches();
            URI uri = new URI(hasPort ? "https://" + trimmed : trimmed);
            if (uri.getScheme() == null) {
                uri = new URI("https://" + trimmed);
            }
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                return null;
            }
            return uri;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static void toggleSetting(String buttonId, String id) {
        ButtonSettings.Setting setting = ButtonSettings.find(id);
        if (setting == null) {
            showProblem(buttonId, "setting_unavailable");
            return;
        }
        setting.set(!setting.isOn());
        boolean enabled = setting.isOn();
        HudFeedback.playClick(enabled);
        String key = enabled
                ? "skyblock_enhancements.invbuttons.tooltip.toggled_on"
                : "skyblock_enhancements.invbuttons.tooltip.toggled_off";
        InventoryButtons.showButtonFeedback(
                buttonId,
                Component.translatable(key, setting.name())
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static boolean sendCommandOrChat(String raw) {
        String singleLine = toChatMessage(raw);
        if (singleLine.isEmpty()) {
            return false;
        }
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return false;
        }
        if (singleLine.startsWith("/")) {
            String cmd = singleLine.substring(1).trim();
            if (cmd.isEmpty()) {
                return false;
            }
            connection.sendCommand(cmd);
        } else {
            connection.sendChat(singleLine);
        }
        return true;
    }

    /** Like the vanilla chat screen: the server disconnects players who send anything longer or with other characters. */
    static String toChatMessage(String raw) {
        return StringUtil.trimChatMessage(StringUtil.filterText(firstLine(raw)).trim());
    }

    /**
     * {@code raw} for showing it to the player, without what would hide or reorder a part of it: the font
     * leaves out color codes with the letter after them, but only the {@code §} is removed when sending.
     */
    static String toReadable(String raw) {
        return StringUtil.filterText(raw, true)
                .codePoints()
                .filter(c -> Character.getType(c) != Character.FORMAT)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    /** Like {@link #toReadable}, for a command or chat message, which ends at the first line break. */
    static String toReadableCommand(String raw) {
        return toReadable(firstLine(raw)).trim();
    }

    private static String firstLine(String input) {
        if (input.isEmpty()) {
            return "";
        }
        int len = input.length();
        for (int i = 0; i < len; i++) {
            char c = input.charAt(i);
            if (c == '\n' || c == '\r') {
                return input.substring(0, i);
            }
        }
        return input;
    }
}
