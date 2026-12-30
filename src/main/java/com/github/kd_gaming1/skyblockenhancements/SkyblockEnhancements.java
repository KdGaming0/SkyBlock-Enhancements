package com.github.kd_gaming1.skyblockenhancements;

import com.github.kd_gaming1.skyblockenhancements.command.Commands;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.fullbright.Fullbright;
import com.github.kd_gaming1.skyblockenhancements.feature.hideitemframes.ItemFrameHider;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.InventoryButtons;
import com.github.kd_gaming1.skyblockenhancements.feature.logfilter.LogFilterRegistry;
import com.github.kd_gaming1.skyblockenhancements.feature.missingenchants.MissingEnchants;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceTooltip;
import com.github.kd_gaming1.skyblockenhancements.feature.potionoverlay.PotionOverlayRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.savecursorposition.SaveCursorPosition;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotManager;
import com.github.kd_gaming1.skyblockenhancements.feature.slotmanage.SlotOverlayRenderer;
import com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll.TooltipScroll;
import com.github.kd_gaming1.skyblockenhancements.io.AtomicFiles;
import com.github.kd_gaming1.skyblockenhancements.io.FileProblems;
import com.github.kd_gaming1.skyblockenhancements.io.ProfileIdRequester;
import com.github.kd_gaming1.skyblockenhancements.io.ProfileSession;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import eu.midnightdust.lib.config.MidnightConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SkyblockEnhancements implements ClientModInitializer {

    public static final String MOD_ID = "skyblock_enhancements";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        MidnightConfig.register(MOD_ID, SkyblockEnhancementsConfig.class);
        boolean devEnv = FabricLoader.getInstance().isDevelopmentEnvironment();
        if (!devEnv) {
            SkyblockEnhancementsConfig.hideDevOnlyEntries(MOD_ID);
        }
        Commands.register();

        // Shared infrastructure
        AtomicFiles.registerLifecycle();
        FileProblems.registerLifecycle();
        HypixelLocationState.register();
        ProfileSession.registerLifecycle();
        ProfileIdRequester.register();

        // Features
        SlotManager.init();
        InventoryButtons.init();
        MissingEnchants.init();
        PriceTooltip.init();
        TooltipScroll.init();
        Fullbright.init();
        SaveCursorPosition.init();
        // Fabric can fire this on the network thread, while the render thread uses the caches.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            ItemFrameHider.clearCache();
            PotionOverlayRenderer.clearCache();
            SlotOverlayRenderer.clearCache();
            SaveCursorPosition.clear();
            GuiContext.clear();
        }));
        if (devEnv) {
            LogFilterRegistry.register();
        }
    }
}
