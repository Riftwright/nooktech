package dev.nooktech.storage;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * What a Storage Terminal's screen and the server tell each other beyond a menu's slots: the network's containers and what
 * they hold ({@link Sync}, server to client), and what the player does with them ({@link Action}, {@link Fill}, client to
 * server). The server decides everything; a client's word is only ever a request, matched against what is really there.
 * And the terminal's power, taken on any side.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class StoragePayloads {
    /** The screen's state: working, without power, or stopped by redstone. */
    public static final int WORKING = 0;
    public static final int NO_POWER = 1;
    public static final int REDSTONE = 2;

    /**
     * Server to client, for the screen open as {@code containerId}: whether the terminal works, how many containers were
     * left out past the most a network joins, whether its cables ran past the most walked, every container's number in
     * order, and the tiles that changed since last sent (a number in no tile sent and not in the order is gone).
     */
    public record Sync(int containerId, int state, int leftOut, boolean tooLong, List<Integer> order, List<StorageTile> tiles)
            implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(NookTech.id("storage_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::containerId,
                ByteBufCodecs.VAR_INT, Sync::state,
                ByteBufCodecs.VAR_INT, Sync::leftOut,
                ByteBufCodecs.BOOL, Sync::tooLong,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StorageNetwork.MAX_CONTAINERS)), Sync::order,
                StorageTile.STREAM_CODEC.apply(ByteBufCodecs.list(StorageNetwork.MAX_CONTAINERS)), Sync::tiles,
                Sync::new);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: something the player did on the screen open as {@code containerId} ({@link StorageMenu}'s ops:
     * choosing containers, taking an item from the list, putting what is held into it or onto a container, locking,
     * setting a priority, clearing the crafting grid), with its figures, the item it is about and the containers it is to.
     */
    public record Action(int containerId, int op, int a, int b, ItemResource resource, List<Integer> ids) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(NookTech.id("storage_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::containerId,
                ByteBufCodecs.VAR_INT, Action::op,
                ByteBufCodecs.VAR_INT, Action::a,
                ByteBufCodecs.VAR_INT, Action::b,
                ItemResource.STREAM_CODEC, Action::resource,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StorageNetwork.MAX_CONTAINERS)), Action::ids,
                Action::new);

        public Action(int containerId, int op, int a, int b) {
            this(containerId, op, a, b, ItemResource.EMPTY, List.of());
        }

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: JEI's + on a crafting recipe - the grid filled cell by cell, each from the first of its items
     * there is one of, among what the list shows and the player carries; {@code max} as many sets as fit.
     */
    public record Fill(int containerId, List<List<ItemResource>> cells, boolean max) implements CustomPacketPayload {
        public static final Type<Fill> TYPE = new Type<>(NookTech.id("storage_fill"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fill> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fill::containerId,
                ItemResource.STREAM_CODEC.apply(ByteBufCodecs.list(64)).apply(ByteBufCodecs.list(StorageMenu.GRID)), Fill::cells,
                ByteBufCodecs.BOOL, Fill::max,
                Fill::new);

        @Override
        public Type<Fill> type() {
            return TYPE;
        }
    }

    /** Client to server: the count typed on the Stock Sensor screen open as {@code containerId} (made sound by the sensor). */
    public record SensorCount(int containerId, int count) implements CustomPacketPayload {
        public static final Type<SensorCount> TYPE = new Type<>(NookTech.id("stock_sensor_count"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SensorCount> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SensorCount::containerId, ByteBufCodecs.VAR_INT, SensorCount::count, SensorCount::new);

        @Override
        public Type<SensorCount> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("storage-1");
        registrar.playToClient(Sync.TYPE, Sync.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof StorageMenu menu && menu.containerId == payload.containerId()) {
                menu.view().apply(payload);
            }
        });
        registrar.playToServer(Action.TYPE, Action.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof StorageMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                menu.act(player, payload);
            }
        });
        registrar.playToServer(SensorCount.TYPE, SensorCount.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof StockSensorMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                menu.setCount(payload.count());
            }
        });
        registrar.playToServer(Fill.TYPE, Fill.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof StorageMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                menu.fill(player, payload.cells(), payload.max());
            }
        });
    }

    /** The terminal takes power on any side; it offers no slots. */
    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.STORAGE_TERMINAL.get(), (be, side) -> be.energy());
    }

    /** Sends {@code payload} to {@code player}, if it can hear it (a test's stand-in player cannot). */
    static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload.type())) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private StoragePayloads() {}
}
