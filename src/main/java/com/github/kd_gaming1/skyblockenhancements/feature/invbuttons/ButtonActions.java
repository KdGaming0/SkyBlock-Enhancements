package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ButtonAction;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CopyText;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.OpenUrl;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.RunCommand;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ShortcutButton;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchPreset;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SwitchSlotLayout;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.ToggleSetting;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownAction;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockIslands;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringUtil;

/** Runs the action bound to a clicked button. Each click performs exactly one action. */
public final class ButtonActions {

    private static final Pattern HOST_WITH_PORT = Pattern.compile("[^/?#:@]+:\\d{1,5}([/?#].*)?");

    private ButtonActions() {}

    /** Runtime values available to Inventory Button command, text, and URL templates. */
    public record PlaceholderContext(String player, Integer x, Integer y, Integer z, String island) {

        private static final PlaceholderContext SAMPLE =
                new PlaceholderContext("Player", 100, 64, -20, "Crystal Hollows");

        public static PlaceholderContext current(Minecraft client) {
            String playerName = client.getUser().getName();
            BlockPos pos = client.player != null ? client.player.blockPosition() : null;
            String islandKey = HypixelLocationState.getIsland();
            String islandName = islandKey != null ? SkyblockIslands.name(islandKey).getString() : "";
            return new PlaceholderContext(
                    playerName,
                    pos != null ? pos.getX() : null,
                    pos != null ? pos.getY() : null,
                    pos != null ? pos.getZ() : null,
                    islandName);
        }

        String coords() {
            if (x == null || y == null || z == null) {
                return "";
            }
            return "x: " + x + ", y: " + y + ", z: " + z;
        }
    }

    /** What can be used in commands, texts and links, in the order it is offered. */
    public static final List<String> PLACEHOLDERS = List.of("player", "island", "coords", "x", "y", "z");

    static void execute(Screen screen, ShortcutButton button, ButtonAction action) {
        Minecraft client = Minecraft.getInstance();
        switch (action) {
            case RunCommand(var command) -> {
                if (sendCommandOrChat(resolvePlaceholders(command, PlaceholderContext.current(client)))) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
                }
            }
            case CopyText(var text) -> {
                String resolved = resolvePlaceholders(text, PlaceholderContext.current(client));
                if (!resolved.isEmpty()) {
                    client.keyboardHandler.setClipboard(resolved);
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.2f);
                    InventoryButtons.showButtonFeedback(
                            button.id(),
                            Component.translatable("skyblock_enhancements.invbuttons.tooltip.copied")
                                    .withStyle(ChatFormatting.GREEN));
                }
            }
            case OpenUrl(var url) -> {
                URI uri = parseSafeHttpUri(resolveUrlPlaceholders(url, PlaceholderContext.current(client)));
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
            case SwitchSlotLayout(var layoutId) -> {
                if (SlotManager.switchLayout(layoutId)) {
                    HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.15f);
                } else {
                    showProblem(button.id(), SlotManager.isReady() ? "choose_slot_layout" : "slot_layouts_not_loaded");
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
     * Replaces {@code {player}}, {@code {x}}, {@code {y}}, {@code {z}}, {@code {coords}}, and
     * {@code {island}} with runtime values in a single pass.
     */
    public static String resolvePlaceholders(String template, PlaceholderContext context) {
        return resolvePlaceholders(template, context, false);
    }

    /** Same as {@link #resolvePlaceholders(String, PlaceholderContext)}, percent-encoding values for URLs. */
    public static String resolveUrlPlaceholders(String template, PlaceholderContext context) {
        return resolvePlaceholders(template, context, true);
    }

    private static String resolvePlaceholders(String template, PlaceholderContext context, boolean urlEncode) {
        if (template == null || template.isEmpty() || template.indexOf('{') < 0) {
            return template != null ? template : "";
        }
        PlaceholderContext ctx = context != null ? context : new PlaceholderContext("", null, null, null, "");
        StringBuilder out = null;
        int len = template.length();
        int copied = 0;
        int i = 0;
        while (i < len) {
            int open = template.indexOf('{', i);
            if (open < 0) {
                break;
            }
            int close = template.indexOf('}', open + 1);
            if (close < 0) {
                break;
            }
            int nextOpen = template.indexOf('{', open + 1);
            if (nextOpen >= 0 && nextOpen < close) {
                i = nextOpen;
                continue;
            }
            String value = placeholderValue(template.substring(open + 1, close), ctx);
            if (value != null) {
                if (out == null) {
                    out = new StringBuilder(len + 16);
                }
                out.append(template, copied, open);
                out.append(urlEncode ? encodeUrlValue(value) : value);
                copied = close + 1;
            }
            i = close + 1;
        }
        if (out == null) {
            return template;
        }
        out.append(template, copied, len);
        return out.toString();
    }

    /** Null if there is no such placeholder. */
    public static String placeholderValue(String token, PlaceholderContext ctx) {
        return switch (token) {
            case "player" -> ctx.player() != null ? ctx.player() : "";
            case "x" -> ctx.x() != null ? ctx.x().toString() : "";
            case "y" -> ctx.y() != null ? ctx.y().toString() : "";
            case "z" -> ctx.z() != null ? ctx.z().toString() : "";
            case "coords" -> ctx.coords();
            case "island" -> ctx.island() != null ? ctx.island() : "";
            default -> null;
        };
    }

    private static String encodeUrlValue(String value) {
        if (value.isEmpty()) {
            return "";
        }
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Whether a link typed in the editor opens something. */
    public static boolean isUsableLink(String template) {
        return parseSafeHttpUri(resolveUrlPlaceholders(template, PlaceholderContext.SAMPLE)) != null;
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

    /** Like {@link TextUtil#toReadable}, for a command or chat message, which ends at the first line break. */
    public static String toReadableCommand(String raw) {
        return TextUtil.toReadable(firstLine(raw)).trim();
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
