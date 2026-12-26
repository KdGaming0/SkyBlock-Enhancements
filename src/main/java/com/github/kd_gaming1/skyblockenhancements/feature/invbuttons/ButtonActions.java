package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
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
import eu.midnightdust.lib.config.MidnightConfig;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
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

    private record Toggle(BooleanSupplier getter, Consumer<Boolean> setter) {}

    /** Client-only settings a button may toggle, keyed by config field name. */
    private static final Map<String, Toggle> SAFE_TOGGLES = createSafeToggles();
    static final List<String> SAFE_TOGGLE_SETTINGS = List.copyOf(SAFE_TOGGLES.keySet());

    private ButtonActions() {}

    private static Map<String, Toggle> createSafeToggles() {
        Map<String, Toggle> toggles = new LinkedHashMap<>();
        toggles.put("enableFullbright", new Toggle(
                () -> SkyblockEnhancementsConfig.enableFullbright,
                value -> SkyblockEnhancementsConfig.enableFullbright = value));
        toggles.put("hideItemFrames", new Toggle(
                () -> SkyblockEnhancementsConfig.hideItemFrames,
                value -> SkyblockEnhancementsConfig.hideItemFrames = value));
        toggles.put("enablePotionOverlay", new Toggle(
                () -> SkyblockEnhancementsConfig.enablePotionOverlay,
                value -> SkyblockEnhancementsConfig.enablePotionOverlay = value));
        toggles.put("showMissingEnchantments", new Toggle(
                () -> SkyblockEnhancementsConfig.showMissingEnchantments,
                value -> SkyblockEnhancementsConfig.showMissingEnchantments = value));
        toggles.put("showNotMaxedEnchantments", new Toggle(
                () -> SkyblockEnhancementsConfig.showNotMaxedEnchantments,
                value -> SkyblockEnhancementsConfig.showNotMaxedEnchantments = value));
        toggles.put("enableTooltipScroll", new Toggle(
                () -> SkyblockEnhancementsConfig.enableTooltipScroll,
                value -> SkyblockEnhancementsConfig.enableTooltipScroll = value));
        toggles.put("showLockedSlotTint", new Toggle(
                () -> SkyblockEnhancementsConfig.showLockedSlotTint,
                value -> SkyblockEnhancementsConfig.showLockedSlotTint = value));
        toggles.put("disableResourcePackCompatibilityWarning", new Toggle(
                () -> SkyblockEnhancementsConfig.disableResourcePackCompatibilityWarning,
                value -> SkyblockEnhancementsConfig.disableResourcePackCompatibilityWarning = value));
        return toggles;
    }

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
            case OpenScreen(var target) -> openSbeScreen(target);
            case ToggleSetting(var setting) -> toggleSafeSetting(button.id(), setting);
            case UnknownAction _ -> {}
        }
    }

    private static void showProblem(String buttonId, String key) {
        HudFeedback.playClick(false);
        InventoryButtons.showButtonFeedback(
                buttonId,
                Component.translatable("skyblock_enhancements.invbuttons.tooltip." + key)
                        .withStyle(ChatFormatting.RED));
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
     * without a scheme, such as {@code wiki.hypixel.net}, gets {@code https}.
     */
    public static URI parseSafeHttpUri(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = stripNewlines(raw).trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        try {
            URI uri = new URI(trimmed);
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

    static boolean isEditorTarget(String target) {
        String normalized = target != null ? target.trim().toLowerCase(Locale.ROOT) : "";
        return normalized.equals("editor") || normalized.equals("buttons");
    }

    static Component screenTargetLabel(String target) {
        return Component.translatable(isEditorTarget(target)
                ? "skyblock_enhancements.invbuttons.screen.editor"
                : "skyblock_enhancements.invbuttons.screen.config");
    }

    static Component settingLabel(String setting) {
        String key = setting != null ? setting.trim() : "";
        return SAFE_TOGGLES.containsKey(key)
                ? Component.translatable("skyblock_enhancements.midnightconfig." + key)
                : Component.literal(key);
    }

    /** Closes the container first so a server close packet cannot discard unsaved edits in SBE screens. */
    private static void openSbeScreen(String target) {
        Minecraft client = Minecraft.getInstance();
        HudFeedback.playUiSound(SoundEvents.UI_BUTTON_CLICK, 1.0f);
        if (client.player != null) {
            client.player.closeContainer();
        }
        if (isEditorTarget(target)) {
            InventoryButtons.openEditor(null);
        } else {
            client.gui.setScreen(MidnightConfig.getScreen(null, SkyblockEnhancements.MOD_ID));
        }
    }

    private static void toggleSafeSetting(String buttonId, String setting) {
        Toggle toggle = SAFE_TOGGLES.get(setting.trim());
        if (toggle == null) {
            return;
        }
        boolean enabled = !toggle.getter().getAsBoolean();
        toggle.setter().accept(enabled);
        SkyblockEnhancementsConfig.write(SkyblockEnhancements.MOD_ID);
        HudFeedback.playClick(enabled);
        String key = enabled
                ? "skyblock_enhancements.invbuttons.tooltip.toggled_on"
                : "skyblock_enhancements.invbuttons.tooltip.toggled_off";
        InventoryButtons.showButtonFeedback(
                buttonId,
                Component.translatable(key, settingLabel(setting))
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static boolean sendCommandOrChat(String raw) {
        if (raw == null) {
            return false;
        }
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
        return StringUtil.trimChatMessage(StringUtil.filterText(stripNewlines(raw)).trim());
    }

    private static String stripNewlines(String input) {
        int cr = input.indexOf('\r');
        int lf = input.indexOf('\n');
        int cut = -1;
        if (cr >= 0 && lf >= 0) {
            cut = Math.min(cr, lf);
        } else if (cr >= 0) {
            cut = cr;
        } else if (lf >= 0) {
            cut = lf;
        }
        return cut >= 0 ? input.substring(0, cut) : input;
    }
}
