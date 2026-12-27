package com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon;

import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.icon.IconEntry.Group;
import com.github.kd_gaming1.skyblockenhancements.feature.invbuttons.model.ButtonModel.VanillaIcon;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Every item of the game, in the groups and order of the creative menu. */
public record VanillaIcons(List<IconEntry> entries, List<Group> groups) {

    public static VanillaIcons load(Minecraft client) {
        fillCreativeTabs(client);
        List<Group> groups = new ArrayList<>();
        Map<Item, Group> groupOf = new LinkedHashMap<>();
        for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY || tab.getDisplayItems().isEmpty()) {
                continue;
            }
            Group group = new Group(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab).toString(), tab.getDisplayName());
            groups.add(group);
            for (ItemStack stack : tab.getDisplayItems()) {
                groupOf.putIfAbsent(stack.getItem(), group); // Some items are in several tabs.
            }
        }

        // What only commands can give, or is new in a mod without a tab.
        Group other = new Group("other", Component.translatable("skyblock_enhancements.invbuttons.icon_group.other"));
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && groupOf.putIfAbsent(item, other) == null && !groups.contains(other)) {
                groups.add(other);
            }
        }

        List<IconEntry> entries = new ArrayList<>(groupOf.size());
        groupOf.forEach((item, group) -> entries.add(entry(item, group, entries.size())));
        return new VanillaIcons(List.copyOf(entries), List.copyOf(groups));
    }

    private static IconEntry entry(Item item, Group group, int rank) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        String name = item.components()
                .getOrDefault(DataComponents.ITEM_NAME, CommonComponents.EMPTY)
                .getString()
                .toLowerCase(Locale.ROOT);
        return new IconEntry(id, null, name, new VanillaIcon(id), group, rank);
    }

    /**
     * Does the same as opening the creative menu. That one only fills its search if it was the first to
     * fill the tabs, so this has to do both.
     */
    private static void fillCreativeTabs(Minecraft client) {
        LocalPlayer player = client.player;
        ClientPacketListener connection = client.getConnection();
        if (player == null || connection == null) {
            return;
        }
        boolean showOperatorItems = player.canUseGameMasterBlocks() && client.options.operatorItemsTab().get();
        RegistryAccess registries = player.level().registryAccess();
        if (CreativeModeTabs.tryRebuildTabContents(connection.enabledFeatures(), showOperatorItems, registries)) {
            List<ItemStack> searchable = List.copyOf(CreativeModeTabs.searchTab().getDisplayItems());
            connection.searchTrees().updateCreativeTooltips(registries, searchable);
            connection.searchTrees().updateCreativeTags(searchable);
        }
    }
}
