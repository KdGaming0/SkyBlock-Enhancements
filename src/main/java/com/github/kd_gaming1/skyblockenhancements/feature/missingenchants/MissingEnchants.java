package com.github.kd_gaming1.skyblockenhancements.feature.missingenchants;

import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Appends cached missing and non-maxed enchantment summaries to SkyBlock item tooltips.
 *
 * <p>All mutable state belongs to the client thread. A copied stack and the active display settings
 * identify the current cached analysis; publishing new catalog data discards that cache. Toggling
 * Shift only rebuilds presentation lines without re-parsing lore or re-resolving enchantments.
 */
public final class MissingEnchants {

    private static final int MAX_LINE_WIDTH = 200;
    private static final String LIST_PREFIX = "› ";

    private static final Set<String> ROMAN_NUMERALS = Set.of(
            "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"
    );

    private static MissingEnchants instance;

    private final ToIntFunction<String> textWidth;
    private final HoveredEnchantReader enchantReader = new HoveredEnchantReader();
    private final ExclusionCache missingExclusionCache = new ExclusionCache();
    private final ExclusionCache notMaxedExclusionCache = new ExclusionCache();

    private MissingEnchantResolver resolver;
    private CachedItem cachedItem;
    private DisplaySettings cachedDisplaySettings;

    MissingEnchants(ToIntFunction<String> textWidth) {
        this.textWidth = textWidth;
    }

    public static void init() {
        MissingEnchants feature =
                new MissingEnchants(text -> Minecraft.getInstance().font.width(text));
        instance = feature;
        ItemTooltipCallback.EVENT.register(feature::onTooltip);
        EnchantDataLoader.register(feature::publishData);
        // Fabric can fire this on the network thread, while the render thread uses the caches.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(feature::clearCache));
        ScreenEvents.BEFORE_INIT.register((client, screen, w, h) ->
                ScreenEvents.remove(screen).register(removed -> feature.clearCache()));
    }

    /** Releases the cached hovered item copy and tooltip block. */
    public static void clearTransientState() {
        if (instance != null) {
            instance.clearCache();
        }
    }

    private void clearCache() {
        cachedItem = null;
    }

    /** Called on the client thread with a validated catalog snapshot. */
    void publishData(EnchantCatalog catalog) {
        resolver = new MissingEnchantResolver(catalog);
        cachedItem = null;
    }

    private void onTooltip(
            ItemStack stack, Item.TooltipContext ctx, TooltipFlag flag, List<Component> lines) {
        if (!SkyblockEnhancementsConfig.modEnabled) {
            return;
        }
        boolean showMissing = SkyblockEnhancementsConfig.showMissingEnchantments;
        boolean showNotMaxed = SkyblockEnhancementsConfig.showNotMaxedEnchantments;
        if ((!showMissing && !showNotMaxed) || !HypixelLocationState.isOnHypixel()) {
            return;
        }
        if (resolver == null) {
            EnchantDataLoader.ensureStarted();
            return;
        }
        EnchantTooltipMode mode = SkyblockEnhancementsConfig.enchantTooltipMode != null
                ? SkyblockEnhancementsConfig.enchantTooltipMode
                : EnchantTooltipMode.COMPACT_UNTIL_SHIFT;
        boolean shiftDown = isShiftDown();
        if (mode == EnchantTooltipMode.SHIFT_ONLY && !shiftDown) {
            return;
        }
        NotMaxedLevelTarget levelTarget = SkyblockEnhancementsConfig.notMaxedLevelTarget != null
                ? SkyblockEnhancementsConfig.notMaxedLevelTarget
                : NotMaxedLevelTarget.ABSOLUTE_MAX;

        Set<String> excludedMissing =
                missingExclusionCache.resolve(SkyblockEnhancementsConfig.excludedMissingEnchantments);
        Set<String> excludedNotMaxed =
                notMaxedExclusionCache.resolve(SkyblockEnhancementsConfig.excludedNotMaxedEnchantments);

        DisplaySettings settings = cachedDisplaySettings;
        if (settings == null
                || settings.showMissing() != showMissing
                || settings.showNotMaxed() != showNotMaxed
                || settings.mode() != mode
                || settings.levelTarget() != levelTarget
                || settings.excludedMissing() != excludedMissing
                || settings.excludedNotMaxed() != excludedNotMaxed) {
            settings = new DisplaySettings(
                    showMissing, showNotMaxed, mode, levelTarget, excludedMissing, excludedNotMaxed);
            cachedDisplaySettings = settings;
        }
        appendTooltip(stack, lines, settings, shiftDown);
    }

    private static boolean isShiftDown() {
        return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
    }

    void appendTooltip(
            ItemStack stack, List<Component> lines, DisplaySettings settings, boolean shiftDown) {
        if (resolver == null
                || stack.isEmpty()
                || (!settings.showMissing() && !settings.showNotMaxed())) {
            return;
        }
        if (settings.mode() == EnchantTooltipMode.SHIFT_ONLY && !shiftDown) {
            return;
        }

        boolean expanded = settings.mode() == EnchantTooltipMode.ALWAYS || shiftDown;

        CachedItem item = cachedItem;
        if (item == null
                || !item.settings.equals(settings)
                || !matchesCachedStack(stack, item)) {
            HoveredEnchantReader.HoveredItemInfo hovered =
                    enchantReader.readHoveredItemInfo(stack, lines, resolver::supportsItemType);
            if (hovered == null) {
                // Cache skipped items too so hovering non-enchantable items doesn't re-parse every frame.
                cachedItem = new CachedItem(stack, settings, Map.of(), List.of(), List.of());
                return;
            }
            List<String> missing = settings.showMissing()
                    ? resolver.findMissingEnchantNames(
                            hovered.itemType(), hovered.currentEnchants().keySet(),
                            settings.excludedMissing())
                    : List.of();
            List<String> notMaxed = settings.showNotMaxed()
                    ? resolver.findNotMaxedEnchantNames(
                            hovered.currentEnchants(), settings.levelTarget(),
                            settings.excludedNotMaxed())
                    : List.of();
            item = new CachedItem(
                    stack, settings, hovered.currentEnchants(), missing, notMaxed);
            cachedItem = item;
        }

        if (item.missing.isEmpty() && item.notMaxed.isEmpty()) {
            return;
        }
        if (item.renderBlock == null || item.expanded != expanded) {
            item.renderBlock = expanded
                    ? buildExpandedBlock(item.missing, item.notMaxed)
                    : buildCollapsedBlock(item.missing.size(), item.notMaxed.size());
            item.expanded = expanded;
        }
        lines.addAll(resolveInsertIndex(lines, item), item.renderBlock);
    }

    private static boolean matchesCachedStack(ItemStack stack, CachedItem item) {
        if (stack.getItem() != item.item) {
            return false;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != item.lore && !Objects.equals(lore, item.lore)) {
            return false;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != item.customData && !Objects.equals(customData, item.customData)) {
            return false;
        }
        // The server can send an equal item again. With its parts, the next frames need no deep comparison.
        item.lore = lore;
        item.customData = customData;
        return true;
    }

    private static List<Component> buildCollapsedBlock(int missingCount, int notMaxedCount) {
        List<Component> out = new ArrayList<>();
        out.add(Component.empty());
        if (missingCount > 0) {
            out.add(Component.translatableWithFallback(
                            "skyblock_enhancements.missing_enchants.collapsed_missing",
                            "◆ Missing enchantments: %s (hold Shift)",
                            missingCount)
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (notMaxedCount > 0) {
            out.add(Component.translatableWithFallback(
                            "skyblock_enhancements.missing_enchants.collapsed_not_maxed",
                            "◆ Not maxed: %s (hold Shift)",
                            notMaxedCount)
                    .withStyle(ChatFormatting.GOLD));
        }
        return out;
    }

    private List<Component> buildExpandedBlock(
            List<String> missingNamesSorted, List<String> notMaxedNamesSorted) {
        List<Component> out = new ArrayList<>();

        if (!missingNamesSorted.isEmpty()) {
            out.add(Component.empty());
            out.add(Component.translatableWithFallback(
                            "skyblock_enhancements.missing_enchants.header_missing",
                            "◆ Missing enchantments:")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
            appendWrappedNames(out, missingNamesSorted, ChatFormatting.GRAY);
        }

        if (!notMaxedNamesSorted.isEmpty()) {
            out.add(Component.empty());
            out.add(Component.translatableWithFallback(
                            "skyblock_enhancements.missing_enchants.header_not_maxed",
                            "◆ Not maxed enchantments:")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            appendWrappedNames(out, notMaxedNamesSorted, ChatFormatting.YELLOW);
        }

        return out;
    }

    /** Word-wraps {@code names} to fit within {@link #MAX_LINE_WIDTH} pixels. */
    private void appendWrappedNames(List<Component> out, List<String> names, ChatFormatting color) {
        int commaWidth = textWidth.applyAsInt(", ");
        int prefixWidth = textWidth.applyAsInt(LIST_PREFIX);
        int maxWidth = MAX_LINE_WIDTH - prefixWidth;

        List<String> currentLine = new ArrayList<>();
        int currentWidth = 0;

        for (String name : names) {
            int nameWidth = textWidth.applyAsInt(name);
            int addWidth = currentLine.isEmpty() ? nameWidth : (commaWidth + nameWidth);

            if (!currentLine.isEmpty() && currentWidth + addWidth > maxWidth) {
                out.add(Component.literal(LIST_PREFIX + String.join(", ", currentLine))
                        .withStyle(color));
                currentLine.clear();
                currentWidth = 0;
                addWidth = nameWidth;
            }

            currentLine.add(name);
            currentWidth += addWidth;
        }

        if (!currentLine.isEmpty()) {
            out.add(Component.literal(LIST_PREFIX + String.join(", ", currentLine))
                    .withStyle(color));
        }
    }

    private static int resolveInsertIndex(List<Component> tooltipLines, CachedItem item) {
        int size = tooltipLines.size();
        if (item.lastTooltipSize == size
                && item.lastInsertIndex >= 0
                && item.lastInsertIndex <= size
                && (item.lastAnchorIndex < 0
                        || (item.lastAnchorIndex < size
                                && Objects.equals(tooltipLines.get(item.lastAnchorIndex), item.lastAnchorLine)))) {
            return item.lastInsertIndex;
        }
        int insertIndex = findInsertIndex(tooltipLines, item);
        item.lastTooltipSize = size;
        item.lastInsertIndex = insertIndex;
        return insertIndex;
    }

    private static int findInsertIndex(List<Component> tooltipLines, CachedItem item) {
        List<String> tokens = item.normalizedTokens;
        if (tokens == null) {
            tokens = new ArrayList<>(item.currentEnchants.size());
            for (String key : item.currentEnchants.keySet()) {
                String token = normalizeEnchantToken(key);
                if (!token.isEmpty()) {
                    tokens.add(token);
                }
            }
            item.normalizedTokens = tokens;
        }

        int lastRomanLine = -1;
        int lastEnchantLine = -1;

        for (int i = 0, size = tooltipLines.size(); i < size; i++) {
            String raw = TextUtil.stripColorCodes(tooltipLines.get(i).getString());

            String trimmed = raw.stripTrailing();
            int spaceIdx = trimmed.lastIndexOf(' ');
            if (spaceIdx >= 0 && ROMAN_NUMERALS.contains(trimmed.substring(spaceIdx + 1))) {
                lastRomanLine = i;
                continue;
            }

            String line = raw.toLowerCase(Locale.ROOT);
            boolean isEnchantLine = line.contains("enchant");
            if (!isEnchantLine) {
                for (int t = 0, tokenCount = tokens.size(); t < tokenCount; t++) {
                    if (line.contains(tokens.get(t))) {
                        isEnchantLine = true;
                        break;
                    }
                }
            }
            if (isEnchantLine) {
                lastEnchantLine = i;
            }
        }

        int anchor = lastRomanLine >= 0 ? lastRomanLine
                : lastEnchantLine >= 0 ? lastEnchantLine
                : tooltipLines.size() - 1;
        item.lastAnchorIndex = anchor;
        item.lastAnchorLine = anchor >= 0 && anchor < tooltipLines.size() ? tooltipLines.get(anchor) : null;

        int base = Math.min(anchor + 1, tooltipLines.size());

        for (int i = base; i < Math.min(tooltipLines.size(), base + 8); i++) {
            if (tooltipLines.get(i).getString().isEmpty()) {
                return i;
            }
        }
        return base;
    }

    private static String normalizeEnchantToken(String enchantId) {
        return enchantId.replace("ultimate_", "")
                .replace('_', ' ')
                .toLowerCase(Locale.ROOT);
    }

    /** Snapshot of the active feature settings that affect tooltip resolution. */
    record DisplaySettings(
            boolean showMissing,
            boolean showNotMaxed,
            EnchantTooltipMode mode,
            NotMaxedLevelTarget levelTarget,
            Set<String> excludedMissing,
            Set<String> excludedNotMaxed) {}

    /** Caches normalized exclusion sets so unchanged config lists allocate nothing per frame. */
    private static final class ExclusionCache {
        private List<String> lastRaw = List.of();
        private Set<String> normalized = Set.of();

        Set<String> resolve(List<String> raw) {
            if (raw == null || raw.isEmpty()) {
                if (!lastRaw.isEmpty()) {
                    lastRaw = List.of();
                    normalized = Set.of();
                }
                return Set.of();
            }
            if (!sameStringList(raw, lastRaw)) {
                lastRaw = new ArrayList<>(raw);
                normalized = MissingEnchantResolver.normalizeExclusions(lastRaw);
            }
            return normalized;
        }

        private static boolean sameStringList(List<String> a, List<String> b) {
            int size = a.size();
            if (size != b.size()) {
                return false;
            }
            for (int i = 0; i < size; i++) {
                String x = a.get(i);
                String y = b.get(i);
                if (x != y && !Objects.equals(x, y)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Owns cached analysis and rendered lines for the currently hovered stack. */
    private static final class CachedItem {
        final Item item;
        ItemLore lore;
        CustomData customData;
        final DisplaySettings settings;
        final Map<String, Integer> currentEnchants;
        final List<String> missing;
        final List<String> notMaxed;
        List<Component> renderBlock;
        boolean expanded;
        List<String> normalizedTokens;
        int lastTooltipSize = -1;
        int lastInsertIndex = -1;
        int lastAnchorIndex = -1;
        Component lastAnchorLine;

        CachedItem(
                ItemStack sourceStack,
                DisplaySettings settings,
                Map<String, Integer> currentEnchants,
                List<String> missing,
                List<String> notMaxed) {
            this.item = sourceStack.getItem();
            this.lore = sourceStack.get(DataComponents.LORE);
            this.customData = sourceStack.get(DataComponents.CUSTOM_DATA);
            this.settings = settings;
            this.currentEnchants = currentEnchants;
            this.missing = missing;
            this.notMaxed = notMaxed;
        }
    }
}
