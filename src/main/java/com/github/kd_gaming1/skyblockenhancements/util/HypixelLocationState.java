package com.github.kd_gaming1.skyblockenhancements.util;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.azureaaron.hmapi.events.HypixelPacketEvents;
import net.azureaaron.hmapi.network.HypixelNetworking;
import net.azureaaron.hmapi.network.packet.s2c.HypixelS2CPacket;
import net.azureaaron.hmapi.network.packet.v1.s2c.LocationUpdateS2CPacket;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Tracks the player's current Hypixel / SkyBlock location via HM-API location packets.
 *
 * <p>HM-API delivers packet callbacks on the client thread, so no cross-thread synchronization is
 * required. State automatically resets on both play and configuration disconnect.
 */
public final class HypixelLocationState {

    private static final String SKYBLOCK_SERVER = "SKYBLOCK";
    private static final String DUNGEON_MAP = "Dungeon";

    private static boolean onHypixel;
    private static boolean onSkyblock;
    private static boolean inDungeon;
    /** Unlike the rest, this stays the same while changing servers, until the new location arrives. */
    private static String island;

    private static final List<Consumer<String>> islandListeners = new ArrayList<>();
    private static final List<Runnable> hypixelEnterListeners = new ArrayList<>();
    private static final List<Runnable> skyblockEnterListeners = new ArrayList<>();
    private static final List<Runnable> skyblockLeaveListeners = new ArrayList<>();

    private HypixelLocationState() {}

    /** Subscribes to HM-API packets and disconnect resets. Call once during client init. */
    public static void register() {
        Object2IntOpenHashMap<CustomPacketPayload.Type<HypixelS2CPacket>> events =
                new Object2IntOpenHashMap<>();
        events.put(LocationUpdateS2CPacket.ID, 1);
        HypixelNetworking.registerToEvents(events);

        HypixelPacketEvents.HELLO.register(packet -> markOnHypixel());

        HypixelPacketEvents.LOCATION_UPDATE.register(packet -> {
            if (!(packet instanceof LocationUpdateS2CPacket location)) {
                return;
            }
            markOnHypixel();
            boolean wasOnSkyblock = onSkyblock;
            onSkyblock = location.serverType()
                    .map(SKYBLOCK_SERVER::equalsIgnoreCase)
                    .orElse(false);
            inDungeon = onSkyblock && location.map()
                    .map(DUNGEON_MAP::equals)
                    .orElse(false);

            if (onSkyblock && !wasOnSkyblock) {
                for (Runnable listener : skyblockEnterListeners) {
                    listener.run();
                }
            } else if (!onSkyblock && wasOnSkyblock) {
                for (Runnable listener : skyblockLeaveListeners) {
                    listener.run();
                }
            }
            setIsland(onSkyblock ? location.mode().map(SkyblockIslands::keyOf).orElse(null) : null);
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                client.execute(HypixelLocationState::reset));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect(client));
        ClientConfigurationConnectionEvents.DISCONNECT.register((handler, client) -> onDisconnect(client));
    }

    private static void markOnHypixel() {
        if (!onHypixel) {
            onHypixel = true;
            for (int i = 0, size = hypixelEnterListeners.size(); i < size; i++) {
                hypixelEnterListeners.get(i).run();
            }
        }
    }

    private static void onDisconnect(Minecraft client) {
        // Fabric can fire DISCONNECT on the network thread; marshal all state resets to client thread.
        client.execute(() -> {
            reset();
            setIsland(null);
        });
    }

    /** Registers a callback invoked on the client thread whenever the player joins Hypixel. */
    public static void onEnterHypixel(Runnable listener) {
        hypixelEnterListeners.add(listener);
    }

    /** Registers a callback invoked on the client thread whenever the player enters SkyBlock. */
    public static void onEnterSkyblock(Runnable listener) {
        skyblockEnterListeners.add(listener);
    }

    /** Registers a callback invoked on the client thread whenever the player leaves SkyBlock. */
    public static void onLeaveSkyblock(Runnable listener) {
        skyblockLeaveListeners.add(listener);
    }

    /**
     * Registers a callback invoked on the client thread with the key of each new island, see
     * {@link SkyblockIslands}, or null after leaving SkyBlock.
     */
    public static void onIslandChange(Consumer<String> listener) {
        islandListeners.add(listener);
    }

    private static void setIsland(String newIsland) {
        if (!Objects.equals(newIsland, island)) {
            island = newIsland;
            islandListeners.forEach(listener -> listener.accept(newIsland));
        }
    }

    /** The key of the island the player is on, or null when not on SkyBlock. */
    public static String getIsland() {
        return island;
    }

    public static boolean isOnHypixel() {
        return onHypixel;
    }

    public static boolean isOnSkyblock() {
        return onSkyblock;
    }

    public static boolean isInDungeon() {
        return inDungeon;
    }

    public static void reset() {
        onHypixel = false;
        onSkyblock = false;
        inDungeon = false;
    }
}
