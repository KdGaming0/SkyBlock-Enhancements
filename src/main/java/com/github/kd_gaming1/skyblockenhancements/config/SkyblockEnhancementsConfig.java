package com.github.kd_gaming1.skyblockenhancements.config;

import eu.midnightdust.lib.config.MidnightConfig;

public class SkyblockEnhancementsConfig extends MidnightConfig {

    public static final String SKYBLOCK_ENHANCEMENTS = "skyblock_enhancements";
    public static final String TOOLTIP_ENHANCEMENTS  = "tooltip_enhancements";
    public static final String GENERAL_ENHANCEMENTS  = "general_enhancements";

    @Comment(category = SKYBLOCK_ENHANCEMENTS, centered = true)
    public static Comment skyblockHeader;

    @Comment(category = TOOLTIP_ENHANCEMENTS, centered = true)
    public static Comment tooltipHeader;

    @Comment(category = GENERAL_ENHANCEMENTS, centered = true)
    public static Comment generalHeader;
}
