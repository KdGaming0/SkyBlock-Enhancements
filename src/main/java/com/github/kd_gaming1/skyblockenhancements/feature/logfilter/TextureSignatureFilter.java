package com.github.kd_gaming1.skyblockenhancements.feature.logfilter;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.apache.logging.log4j.message.Message;

/**
 * Suppresses noisy texture-signature errors logged by Mojang's authlib and {@code SkinManager}
 * when servers send NPCs with unsigned or malformed skin texture properties.
 */
public final class TextureSignatureFilter extends AbstractFilter {

    private static final String YGGDRASIL_KEY_INFO =
            "com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo";
    private static final String YGGDRASIL_SESSION =
            "com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService";

    private static final String SIGNATURE_MSG = "Failed to verify signature";
    private static final String DECODE_MSG = "Could not decode textures payload";
    private static final String INVALID_SIGNATURE_MSG = "invalid signature for textures property";

    public TextureSignatureFilter() {
        super(Result.DENY, Result.NEUTRAL);
    }

    @Override
    public Result filter(LogEvent event) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.hideTextureErrors
                || event == null) {
            return Result.NEUTRAL;
        }
        Level level = event.getLevel();
        if (level != Level.ERROR && level != Level.WARN) {
            return Result.NEUTRAL;
        }
        String loggerName = event.getLoggerName();
        if (loggerName == null || !isTextureLogger(loggerName)) {
            return Result.NEUTRAL;
        }
        Message msg = event.getMessage();
        return msg != null && containsTextureMessage(msg.getFormattedMessage())
                ? Result.DENY
                : Result.NEUTRAL;
    }

    @Override
    public Result filter(
            Logger logger, Level level, Marker marker, Message msg, Throwable t) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.hideTextureErrors
                || logger == null) {
            return Result.NEUTRAL;
        }
        if (level != Level.ERROR && level != Level.WARN) {
            return Result.NEUTRAL;
        }
        String loggerName = logger.getName();
        if (loggerName == null || !isTextureLogger(loggerName)) {
            return Result.NEUTRAL;
        }
        return msg != null && containsTextureMessage(msg.getFormattedMessage())
                ? Result.DENY
                : Result.NEUTRAL;
    }

    @Override
    public Result filter(
            Logger logger, Level level, Marker marker, String msg, Object... params) {
        if (!SkyblockEnhancementsConfig.modEnabled
                || !SkyblockEnhancementsConfig.hideTextureErrors
                || logger == null) {
            return Result.NEUTRAL;
        }
        return shouldDeny(logger.getName(), level, msg) ? Result.DENY : Result.NEUTRAL;
    }

    static boolean shouldDeny(String loggerName, Level level, String message) {
        if (level != Level.ERROR && level != Level.WARN) {
            return false;
        }
        if (loggerName == null || !isTextureLogger(loggerName)) {
            return false;
        }
        return containsTextureMessage(message);
    }

    private static boolean isTextureLogger(String loggerName) {
        return loggerName.equals(YGGDRASIL_KEY_INFO)
                || loggerName.equals(YGGDRASIL_SESSION)
                || loggerName.contains("SkinManager")
                || loggerName.contains("class_1071");
    }

    private static boolean containsTextureMessage(String msg) {
        if (msg == null) {
            return false;
        }
        return msg.contains(SIGNATURE_MSG)
                || msg.contains(DECODE_MSG)
                || msg.contains(INVALID_SIGNATURE_MSG);
    }
}
