package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects the active SkyBlock profile UUID from Hypixel's automatic {@code Profile ID: <uuid>}
 * system chat messages and feeds it into {@link ProfileSession}.
 *
 * <p>On single-profile accounts where Hypixel does not emit the message automatically, this waits
 * 10 seconds on SkyBlock, sends {@code /profileid} once, and suppresses the command's chat reply.
 */
public final class ProfileIdRequester {

    private static final Pattern PROFILE_ID_PATTERN =
            Pattern.compile("^profile id:\\s*([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})$");
    private static final String SUGGEST_LINE = "click this to suggest it in chat";

    private static final int WAIT_TICKS = 200;
    private static final int REQUEST_TIMEOUT_TICKS = 100;
    private static final int SUPPRESS_TICKS_AFTER_SEND = 60;
    private static final int SUPPRESS_TICKS_AFTER_REPLY = 20;

    private enum Phase {
        WAITING_IN_SKYBLOCK,
        AWAITING_REPLY,
        DONE
    }

    private static Phase phase = Phase.WAITING_IN_SKYBLOCK;
    private static int phaseTicks;
    private static int suppressOutputTicks;

    private ProfileIdRequester() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ProfileIdRequester::tick);
        ClientReceiveMessageEvents.ALLOW_GAME.register(
                (message, overlay) -> overlay || onGameMessage(message));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(ProfileIdRequester::reset));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ProfileIdRequester::reset));
    }

    public static void reset() {
        phase = Phase.WAITING_IN_SKYBLOCK;
        phaseTicks = 0;
        suppressOutputTicks = 0;
    }

    private static boolean onGameMessage(Component message) {
        if (message == null || !HypixelLocationState.isOnHypixel()) {
            return true;
        }
        String raw = message.getString();
        if (suppressOutputTicks <= 0 && !containsProfileIdHint(raw)) {
            return true;
        }

        String text = TextUtil.stripColorCodes(raw).trim().toLowerCase(Locale.ROOT);
        if (suppressOutputTicks > 0 && text.contains(SUGGEST_LINE)) {
            return false;
        }

        String profileId = extractProfileId(text);
        if (profileId == null) {
            return true;
        }

        boolean wasOurRequest = phase == Phase.AWAITING_REPLY;
        if (wasOurRequest) {
            phase = Phase.DONE;
            suppressOutputTicks = SUPPRESS_TICKS_AFTER_REPLY;
        }

        ProfileSession.getInstance().onProfileSeen(profileId);
        return !wasOurRequest;
    }

    /** Extracts a strict UUID from a stripped, lowercased, trimmed {@code Profile ID:} line, or {@code null}. */
    static String extractProfileId(String normalizedLine) {
        if (normalizedLine == null) {
            return null;
        }
        Matcher matcher = PROFILE_ID_PATTERN.matcher(normalizedLine);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private static boolean containsProfileIdHint(String raw) {
        int colon = raw.indexOf(':');
        if (colon < 10) {
            return false;
        }
        int limit = colon - 7;
        for (int i = 0; i <= limit; i++) {
            if (raw.regionMatches(true, i, "profile", 0, 7)) {
                return true;
            }
        }
        return false;
    }

    private static void tick(Minecraft client) {
        if (suppressOutputTicks > 0) {
            suppressOutputTicks--;
        }

        switch (phase) {
            case WAITING_IN_SKYBLOCK -> tickWaiting(client);
            case AWAITING_REPLY -> tickAwaitingReply();
            case DONE -> {}
        }
    }

    private static void tickWaiting(Minecraft client) {
        if (ProfileSession.getInstance().isConfirmed()) {
            phase = Phase.DONE;
            return;
        }
        if (client.player == null
                || client.getConnection() == null
                || !HypixelLocationState.isOnSkyblock()
                || !SkyblockEnhancementsConfig.modEnabled
                || (!SkyblockEnhancementsConfig.enableSlotLocking
                        && !SkyblockEnhancementsConfig.enableSlotBinding)) {
            phaseTicks = 0;
            return;
        }
        if (++phaseTicks >= WAIT_TICKS) {
            SkyblockEnhancements.LOGGER.debug(
                    "No SkyBlock profile ID seen after {}s; requesting /profileid once",
                    WAIT_TICKS / 20);
            phase = Phase.AWAITING_REPLY;
            phaseTicks = 0;
            suppressOutputTicks = SUPPRESS_TICKS_AFTER_SEND;
            client.getConnection().sendCommand("profileid");
        }
    }

    private static void tickAwaitingReply() {
        if (++phaseTicks >= REQUEST_TIMEOUT_TICKS) {
            SkyblockEnhancements.LOGGER.warn(
                    "No reply to /profileid after {}s; giving up until reconnect",
                    REQUEST_TIMEOUT_TICKS / 20);
            phase = Phase.DONE;
        }
    }
}
