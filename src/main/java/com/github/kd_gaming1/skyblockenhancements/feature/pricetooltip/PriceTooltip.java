package com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.config.SkyblockEnhancementsConfig;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.PriceLines.Row;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceData;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceInfo;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.PriceKey;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.data.StackAmount;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.editor.PriceEditorScreen;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.HeldKeys;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyle;
import com.github.kd_gaming1.skyblockenhancements.feature.pricetooltip.style.PriceStyleStore;
import com.github.kd_gaming1.skyblockenhancements.util.GuiContext;
import com.github.kd_gaming1.skyblockenhancements.util.HudFeedback;
import com.github.kd_gaming1.skyblockenhancements.util.HypixelLocationState;
import com.github.kd_gaming1.skyblockenhancements.util.TextUtil;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/**
 * Adds Bazaar, NPC and auction prices to the tooltips of SkyBlock items.
 *
 * <p>Tooltips are built every frame, so the lines of the hovered item are kept until it, the settings, the
 * held keys or the prices change. Everything here belongs to the client thread.
 */
public final class PriceTooltip {

    private static Path configFolder;
    private static PriceStyleStore styles;
    private static PriceData prices;
    private static PriceTooltip instance;
    private static boolean hasActiveData;

    private final PriceData data;
    private final ToIntFunction<Component> textWidth;
    private HoveredItem hovered;

    PriceTooltip(PriceData data, ToIntFunction<Component> textWidth) {
        this.data = data;
        this.textWidth = textWidth;
    }

    public static void init() {
        configFolder = FabricLoader.getInstance().getConfigDir().resolve(SkyblockEnhancements.MOD_ID);
        ItemTooltipCallback.EVENT.register(PriceTooltip::onTooltip);
        // So that the prices are there for the first tooltip.
        HypixelLocationState.onEnterSkyblock(() -> {
            if (isEnabled()) {
                PriceTooltip feature = ensureInitialized();
                hasActiveData = true;
                feature.data.refreshIfDue(styles.get());
            } else if (hasActiveData) {
                clearCache();
            }
        });
        // The prices stay, since rejoining would download them all again, or show none while a server is down.
        ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(PriceTooltip::forgetHovered));
    }

    private static PriceTooltip ensureInitialized() {
        if (instance == null) {
            Path folder = configFolder != null
                    ? configFolder
                    : FabricLoader.getInstance().getConfigDir().resolve(SkyblockEnhancements.MOD_ID);
            styles = new PriceStyleStore(
                    folder.resolve("price_tooltip.json"),
                    () -> HudFeedback.sendError("skyblock_enhancements.price_editor.save_failed"));
            prices = PriceData.create(folder.resolve("data"), Minecraft.getInstance());
            instance = new PriceTooltip(prices, text -> Minecraft.getInstance().font.width(text));
        }
        return instance;
    }

    private static void forgetHovered() {
        if (instance != null) {
            instance.hovered = null;
        }
    }

    /** Releases cached hover state and all in-memory price maps, for when the feature is disabled. */
    public static void clearCache() {
        hasActiveData = false;
        forgetHovered();
        if (prices != null) {
            prices.clearAll();
        }
    }

    /** Evicts price lists no longer referenced by the newly saved style. */
    public static void onStyleSaved(PriceStyle style) {
        if (prices != null) {
            prices.evictUnused(style);
        }
    }

    /** Releases price lists loaded solely for editor preview when the feature itself is still disabled. */
    public static void onEditorClosedWithoutSaving() {
        if (!isEnabled()) {
            clearCache();
        }
    }

    private static boolean isEnabled() {
        return SkyblockEnhancementsConfig.modEnabled && SkyblockEnhancementsConfig.enablePriceTooltips;
    }

    private static void onTooltip(ItemStack stack, Item.TooltipContext ctx, TooltipFlag flag, List<Component> lines) {
        Minecraft client = Minecraft.getInstance();
        // The game can also build tooltips in the background, to make items searchable.
        if (!client.isSameThread()) {
            return;
        }
        if (!isEnabled()) {
            if (hasActiveData) {
                clearCache();
            }
            return;
        }
        if (!HypixelLocationState.isOnSkyblock()) {
            return;
        }
        // The editor adds the lines itself, with the style that is not saved yet.
        if (!(client.gui.screen() instanceof PriceEditorScreen)) {
            PriceTooltip feature = ensureInitialized();
            hasActiveData = true;
            feature.append(
                    stack, lines, styles.get(), Place.current(client), HeldKeys.current(client), System.currentTimeMillis());
        }
    }

    void append(
            ItemStack stack, List<Component> lines, PriceStyle style, Place place, HeldKeys keys, long now) {
        if (stack.isEmpty()) {
            return;
        }
        HoveredItem item = hovered;
        if (item == null || !item.matches(stack, place)) {
            item = new HoveredItem(stack, place, data);
            hovered = item;
        }
        if (item.key == null) {
            return;
        }
        // Prices are only kept up to date while they are looked at.
        data.refreshIfDue(style, now);
        int revision = data.revision();
        long minute = style.showsAge() ? now / 60_000L : 0L;
        if (!item.matchesState(style, keys, revision, minute)) {
            item.cachedStyle = style;
            item.cachedKeys = keys;
            item.cachedRevision = revision;
            item.cachedMinute = minute;
            PriceInfo info = PriceInfo.of(item.key, item.amount, item.maxStack, place.inRift(), data, now);
            List<Row> rows = PriceLines.build(info, style, keys, textWidth);
            if (!PriceLines.hasPrice(info, style)) {
                rows = data.isLoading(style, item.key)
                        ? PriceLines.withLoading(rows)
                        : PriceLines.withUnavailable(rows, data.unavailableServers(style, item.key));
            }
            int size = rows.size();
            if (size == 0) {
                item.lines = List.of();
            } else {
                Component[] texts = new Component[size];
                for (int i = 0; i < size; i++) {
                    texts[i] = rows.get(i).text();
                }
                item.lines = List.of(texts);
            }
        }
        List<Component> cached = item.lines;
        for (int i = 0, size = cached.size(); i < size; i++) {
            lines.add(cached.get(i));
        }
    }

    /** Does nothing outside a world, where the items in the editor cannot be drawn yet. */
    public static void openEditor(Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (configFolder != null && client.player != null) {
            ensureInitialized();
            GuiContext.closeOpenContainer();
            client.gui.setScreen(new PriceEditorScreen(
                    parent, styles, prices, client.player.getMainHandItem(), Place.current(client).inRift()));
        }
    }

    /** What the price of an item depends on besides the item. */
    record Place(boolean inRift, boolean inHuntingBox) {

        private static final String RIFT = "rift";
        private static final String HUNTING_BOX = "Hunting Box";
        private static final Place NORMAL = new Place(false, false);
        private static final Place IN_RIFT = new Place(true, false);
        private static final Place IN_HUNTING_BOX = new Place(false, true);
        private static final Place IN_BOTH = new Place(true, true);

        static Place of(boolean inRift, boolean inHuntingBox) {
            return inRift
                    ? (inHuntingBox ? IN_BOTH : IN_RIFT)
                    : (inHuntingBox ? IN_HUNTING_BOX : NORMAL);
        }

        private static Place current(Minecraft client) {
            // The title starts with the number of the page if there are several.
            String title = GuiContext.getTitleOrNull(client.gui.screen());
            return of(RIFT.equals(HypixelLocationState.getIsland()), title != null && title.endsWith(HUNTING_BOX));
        }
    }

    private static final class HoveredItem {
        private final Item item;
        private final int count;
        private ItemLore lore;
        private CustomData customData;
        private Component name;
        private final Place place;
        /** Null if it has no price. */
        private final PriceKey key;
        private final long amount;
        private final int maxStack;
        private PriceStyle cachedStyle;
        private HeldKeys cachedKeys;
        private int cachedRevision = Integer.MIN_VALUE;
        private long cachedMinute = Long.MIN_VALUE;
        private List<Component> lines = List.of();

        HoveredItem(ItemStack stack, Place place, PriceData data) {
            item = stack.getItem();
            count = stack.getCount();
            lore = stack.get(DataComponents.LORE);
            customData = stack.get(DataComponents.CUSTOM_DATA);
            name = stack.get(DataComponents.CUSTOM_NAME);
            this.place = place;
            PriceKey known = PriceKey.of(stack, data);
            key = known == null && place.inHuntingBox() && name != null
                    ? PriceKey.ofShardNamed(TextUtil.stripColorCodes(name.getString()))
                    : known;
            amount = key != null ? StackAmount.of(stack) : 1;
            maxStack = stack.getMaxStackSize();
        }

        boolean matches(ItemStack stack, Place place) {
            if (stack.getItem() != item
                    || stack.getCount() != count
                    || (this.place != place && !this.place.equals(place))) {
                return false;
            }
            ItemLore newLore = stack.get(DataComponents.LORE);
            CustomData newData = stack.get(DataComponents.CUSTOM_DATA);
            Component newName = stack.get(DataComponents.CUSTOM_NAME);
            if (newLore == lore && newData == customData && newName == name) {
                return true;
            }
            boolean same = Objects.equals(newName, name)
                    && Objects.equals(newLore, lore)
                    && Objects.equals(newData, customData);
            if (same) {
                // The server can send an equal item again. With its parts, the next frames need no deep comparison.
                lore = newLore;
                customData = newData;
                name = newName;
            }
            return same;
        }

        boolean matchesState(PriceStyle style, HeldKeys keys, int revision, long minute) {
            return cachedRevision == revision
                    && cachedMinute == minute
                    && (cachedKeys == keys || Objects.equals(cachedKeys, keys))
                    && (cachedStyle == style || Objects.equals(cachedStyle, style));
        }
    }
}
