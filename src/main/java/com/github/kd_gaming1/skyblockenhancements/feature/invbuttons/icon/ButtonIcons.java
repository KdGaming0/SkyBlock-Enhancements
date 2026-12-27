package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.CustomImageIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.IconSpec;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.MissingIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkullIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.SkyblockIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.UnknownIcon;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import com.github.kd_gaming1.skyblockenhancements.ui.UiGraphic;
import com.github.kd_gaming1.skyblockenhancements.util.SkyblockItemUtil;
import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.ResourceReloaderKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

/** Pre-baked icon cache and held-item icon capture for Inventory Buttons. */
public final class ButtonIcons {

    private static final int MAX_CACHE_ENTRIES = 256;
    private static final Map<IconSpec, UiGraphic> CACHE = new HashMap<>();
    private static long cacheGeneration;

    /** The items whose vanilla model uses the dye color; it has no effect on any other. */
    private static final Set<String> DYEABLE_ITEMS = Set.of(
            "minecraft:leather_helmet",
            "minecraft:leather_chestplate",
            "minecraft:leather_leggings",
            "minecraft:leather_boots",
            "minecraft:leather_horse_armor",
            "minecraft:wolf_armor");

    /** Components that an icon keeps, or that do not change how an item is drawn. */
    private static final Set<DataComponentType<?>> KEPT_COMPONENTS = Set.of(
            DataComponents.PROFILE,
            DataComponents.DYED_COLOR,
            DataComponents.ITEM_MODEL,
            DataComponents.CUSTOM_MODEL_DATA,
            DataComponents.ENCHANTMENT_GLINT_OVERRIDE,
            DataComponents.ENCHANTMENTS,
            DataComponents.CUSTOM_DATA,
            DataComponents.CUSTOM_NAME,
            DataComponents.ITEM_NAME,
            DataComponents.LORE,
            DataComponents.RARITY,
            DataComponents.UNBREAKABLE,
            DataComponents.TOOLTIP_DISPLAY,
            DataComponents.ATTRIBUTE_MODIFIERS);

    private ButtonIcons() {}

    /** Icons are made for the models that exist, so they have to be made again after those reload. */
    public static void init() {
        Identifier id = Identifier.fromNamespaceAndPath(SkyblockEnhancements.MOD_ID, "button_icons");
        ResourceLoader loader = ResourceLoader.get(PackType.CLIENT_RESOURCES);
        ResourceManagerReloadListener listener = _ -> clearCache();
        loader.registerReloadListener(id, listener);
        loader.addListenerOrdering(ResourceReloaderKeys.Client.MODELS, id);
    }

    /** What to draw for an icon. Keep it only as long as {@link #getCacheGeneration} stays the same. */
    public static UiGraphic graphic(IconSpec spec) {
        UiGraphic cached = CACHE.get(spec);
        if (cached == null) {
            if (CACHE.size() >= MAX_CACHE_ENTRIES) {
                CACHE.clear();
            }
            cached = createGraphic(spec);
            CACHE.put(spec, cached);
        }
        return cached;
    }

    /** Like {@link #graphic}, for a caller that keeps many of them itself. */
    public static UiGraphic createGraphic(IconSpec spec) {
        UiGraphic image = spec instanceof CustomImageIcon(var fileName) ? CustomIcons.get(fileName) : null;
        return image != null ? image : UiGraphic.of(bakeStack(spec));
    }

    public static long getCacheGeneration() {
        return cacheGeneration;
    }

    public static boolean isDyeable(String itemId) {
        return DYEABLE_ITEMS.contains(itemId);
    }

    public static void clearCache() {
        CACHE.clear();
        cacheGeneration++;
    }

    /**
     * Captures a persistent {@link IconSpec} from a live {@link ItemStack} (such as the player's
     * held item), preserving custom skull textures, leather dye, glint, and custom item models.
     */
    public static IconSpec captureFromItemStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        boolean glint = stack.hasFoil();
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        Integer dyeColor = dyed != null ? (dyed.rgb() & 0xFFFFFF) : null;
        // Every item has a model of its own by default, which says nothing about this stack.
        Identifier itemModel = stack.hasNonDefault(DataComponents.ITEM_MODEL)
                ? stack.get(DataComponents.ITEM_MODEL)
                : null;
        CustomModelData cmd = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        Float cmdFloat = cmd != null && !cmd.floats().isEmpty() ? cmd.floats().getFirst() : null;
        if (cmdFloat != null && !Float.isFinite(cmdFloat)) {
            cmdFloat = null; // JSON cannot have it, so the buttons could not be saved.
        }
        String skullTexture = extractSkullTexture(stack);
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String skyblockId = SkyblockItemUtil.getSkyblockId(stack).orElse("");

        if (skullTexture != null && itemModel == null && cmdFloat == null && !glint && skyblockId.isEmpty()) {
            return new SkullIcon(skullTexture);
        }
        if (!skyblockId.isEmpty() || itemModel != null || cmdFloat != null || skullTexture != null) {
            return new SkyblockIcon(
                    skyblockId,
                    itemId,
                    itemModel != null ? itemModel.toString() : null,
                    cmdFloat,
                    skullTexture,
                    dyeColor,
                    glint);
        }
        return new VanillaIcon(itemId, glint, dyeColor);
    }

    /**
     * The icon of an item as in {@code /give}, such as {@code player_head[profile=…]}, or null if the game
     * cannot read it.
     */
    public static ImportedIcons.Icon fromItemText(String text) {
        ClientLevel level = Minecraft.getInstance().level;
        RegistryAccess registries = level != null
                ? level.registryAccess()
                : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        return fromItemText(text, registries);
    }

    public static ImportedIcons.Icon fromItemText(String text, HolderLookup.Provider registries) {
        try {
            StringReader reader = new StringReader(text);
            ItemStack stack = new ItemParser(registries).parse(reader).createItemStack(1);
            IconSpec icon = captureFromItemStack(stack);
            return icon != null
                    ? new ImportedIcons.Icon(icon, !keepsLook(stack) || !isCount(reader.getRemaining()))
                    : null;
        } catch (CommandSyntaxException | RuntimeException e) {
            return null; // Often from another Minecraft version.
        }
    }

    /** Whether nothing is left of an item but how many there are. The game stops at data from before 1.20.5. */
    private static boolean isCount(String rest) {
        return rest.strip().chars().allMatch(c -> c >= '0' && c <= '9');
    }

    private static boolean keepsLook(ItemStack stack) {
        if (stack.hasNonDefault(DataComponents.PROFILE) && extractSkullTexture(stack) == null) {
            return false; // Only the name of a player.
        }
        CustomModelData modelData = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        boolean keepsModelData = modelData == null
                || (modelData.floats().size() <= 1
                        && modelData.flags().isEmpty()
                        && modelData.strings().isEmpty()
                        && modelData.colors().isEmpty());
        return keepsModelData
                && stack.getComponentsPatch().forget(KEPT_COMPONENTS::contains).isEmpty();
    }

    static ItemStack bakeStack(IconSpec spec) {
        return switch (spec) {
            case VanillaIcon(var itemId, boolean glint, var dyeColor) -> bakeVanilla(itemId, glint, dyeColor);
            case SkyblockIcon s -> bakeSkyblock(s);
            case SkullIcon(var base64) -> bakeSkull(base64);
            case CustomImageIcon _, MissingIcon _, UnknownIcon _ -> fallbackStack();
        };
    }

    private static ItemStack bakeVanilla(String itemId, boolean glint, Integer dyeColor) {
        Item item = resolveItem(itemId);
        ItemStack stack = new ItemStack(item);
        applyCosmetics(stack, glint, dyeColor);
        return stack;
    }

    private static ItemStack bakeSkyblock(SkyblockIcon icon) {
        ItemStack stack;
        if (icon.skullTexture() != null && !icon.skullTexture().isBlank()) {
            stack = bakeSkull(icon.skullTexture());
        } else {
            stack = new ItemStack(resolveItem(icon.itemId()));
        }
        applyCosmetics(stack, icon.glint(), icon.dyeColor());
        if (icon.itemModel() != null && !icon.itemModel().isBlank()) {
            Identifier modelId = Identifier.tryParse(icon.itemModel().trim());
            if (modelId != null && hasModel(modelId)) {
                stack.set(DataComponents.ITEM_MODEL, modelId);
            }
        }
        if (icon.customModelData() != null) {
            stack.set(
                    DataComponents.CUSTOM_MODEL_DATA,
                    new CustomModelData(List.of(icon.customModelData()), List.of(), List.of(), List.of()));
        }
        return stack;
    }

    /** Whether the item has a model of its own, but is drawn without it. */
    public static boolean isModelMissing(SkyblockIcon icon) {
        Identifier modelId = icon.itemModel() != null ? Identifier.tryParse(icon.itemModel().trim()) : null;
        return modelId != null && !hasModel(modelId);
    }

    /** Hypixel's own models are only there while its resource pack is. */
    private static boolean hasModel(Identifier modelId) {
        return !(Minecraft.getInstance().getModelManager().getItemModel(modelId) instanceof MissingItemModel);
    }

    private static ItemStack bakeSkull(String textureBase64) {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        if (textureBase64 != null && !textureBase64.isBlank()) {
            String trimmed = textureBase64.trim();
            UUID uuid = UUID.nameUUIDFromBytes(trimmed.getBytes(StandardCharsets.UTF_8));
            PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", trimmed)));
            GameProfile profile = new GameProfile(uuid, "sbe_icon", properties);
            stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
        }
        return stack;
    }

    private static void applyCosmetics(ItemStack stack, boolean glint, Integer dyeColor) {
        if (glint) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.TRUE);
        }
        if (dyeColor != null) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(dyeColor & 0xFFFFFF));
        }
    }

    private static String extractSkullTexture(ItemStack stack) {
        ResolvableProfile profile = stack.get(DataComponents.PROFILE);
        if (profile == null) {
            return null;
        }
        Collection<Property> textures = profile.partialProfile().properties().get("textures");
        for (Property prop : textures) {
            if (prop != null && prop.value() != null && !prop.value().isBlank()) {
                return prop.value();
            }
        }
        return null;
    }

    private static Item resolveItem(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return Items.BARRIER;
        }
        Identifier id = Identifier.tryParse(rawId.trim());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return Items.BARRIER;
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return item == Items.AIR ? Items.BARRIER : item;
    }

    private static ItemStack fallbackStack() {
        return new ItemStack(Items.BARRIER);
    }
}
