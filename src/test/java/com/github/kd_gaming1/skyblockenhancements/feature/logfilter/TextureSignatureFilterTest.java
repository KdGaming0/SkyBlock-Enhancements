package com.github.kd_gaming1.skyblockenhancements.feature.logfilter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.impl.Log4jLogEvent;
import org.apache.logging.log4j.message.SimpleMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TextureSignatureFilterTest {

    @AfterEach
    void resetConfig() {
        SkyblockEnhancementsConfig.hideTextureErrors = false;
    }

    @Test
    void deniesKnownTextureSignatureErrors() {
        assertTrue(
                TextureSignatureFilter.shouldDeny(
                        "com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo",
                        Level.ERROR,
                        "Failed to verify signature on property"));
        assertTrue(
                TextureSignatureFilter.shouldDeny(
                        "com.mojang.authlib.yggdrasil.YggdrasilMinecraftSessionService",
                        Level.WARN,
                        "Could not decode textures payload"));
        assertTrue(
                TextureSignatureFilter.shouldDeny(
                        "net.minecraft.client.resources.SkinManager",
                        Level.WARN,
                        "Profile contained invalid signature for textures property"));
    }

    @Test
    void allowsUnrelatedLoggersLevelsAndMessages() {
        assertFalse(
                TextureSignatureFilter.shouldDeny(
                        "com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo",
                        Level.INFO,
                        "Failed to verify signature on property"));
        assertFalse(
                TextureSignatureFilter.shouldDeny(
                        "net.minecraft.client.Minecraft",
                        Level.ERROR,
                        "Failed to verify signature on property"));
        assertFalse(
                TextureSignatureFilter.shouldDeny(
                        "net.minecraft.client.resources.SkinManager",
                        Level.ERROR,
                        "Completely unrelated skin error"));
        assertFalse(TextureSignatureFilter.shouldDeny(null, Level.ERROR, "Failed to verify signature"));
        assertFalse(
                TextureSignatureFilter.shouldDeny(
                        "net.minecraft.client.resources.SkinManager", Level.ERROR, null));
    }

    @Test
    void respectsConfigToggle() {
        TextureSignatureFilter filter = new TextureSignatureFilter();
        Log4jLogEvent event =
                Log4jLogEvent.newBuilder()
                        .setLoggerName("com.mojang.authlib.yggdrasil.YggdrasilServicesKeyInfo")
                        .setLevel(Level.ERROR)
                        .setMessage(new SimpleMessage("Failed to verify signature on property"))
                        .build();

        SkyblockEnhancementsConfig.hideTextureErrors = false;
        assertEquals(Filter.Result.NEUTRAL, filter.filter(event));

        SkyblockEnhancementsConfig.hideTextureErrors = true;
        assertEquals(Filter.Result.DENY, filter.filter(event));
    }
}
