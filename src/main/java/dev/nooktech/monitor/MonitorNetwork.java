package dev.nooktech.monitor;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Monitor's wiring: what a player's controller screen tells the server that no click carries - its settings, whole,
 * each time the player changes them (a line typed, a colour picked) -, what the server tells a client of a note sounded
 * for a visualizer, and the controller's power taken in on any side.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class MonitorNetwork {
    /** Client to server: the settings of the controller whose screen is open as {@code containerId}. */
    public record Settings(int containerId, MonitorSettings settings) implements CustomPacketPayload {
        public static final Type<Settings> TYPE = new Type<>(NookTech.id("monitor_settings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Settings> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Settings::containerId, MonitorSettings.STREAM_CODEC.cast(), Settings::settings, Settings::new);

        @Override
        public Type<Settings> type() {
            return TYPE;
        }
    }

    /**
     * Server to client: a note block joined to the controller at {@code pos} sounded {@code note} (0 to 24) on the
     * instrument numbered {@code instrument} (NoteBlockInstrument's order), for its visualizer page.
     */
    public record Note(net.minecraft.core.BlockPos pos, int instrument, int note) implements CustomPacketPayload {
        public static final Type<Note> TYPE = new Type<>(NookTech.id("monitor_note"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Note> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.core.BlockPos.STREAM_CODEC, Note::pos, ByteBufCodecs.VAR_INT, Note::instrument, ByteBufCodecs.VAR_INT, Note::note,
                Note::new);

        @Override
        public Type<Note> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Note.TYPE, Note.STREAM_CODEC, (payload, context) -> dev.nooktech.client.monitor.VisualizerClient.heard(payload));
        // only into the player's own open controller screen, still in reach; made sound before it is kept
        event.registrar("1").playToServer(Settings.TYPE, Settings.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof MonitorMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                menu.apply(payload.settings());
            }
        });
    }

    @SubscribeEvent
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.MONITOR_CONTROLLER.get(), (be, side) -> be.energy());
    }

    private MonitorNetwork() {}
}
