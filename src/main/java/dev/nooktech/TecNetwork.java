package dev.nooktech;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.crafting.AutoCrafterMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What the server tells a player: which parts of the add-on it has, machine upgrades among them. The start-up settings
 * are each side's own file, and recipes and advancements are the server's; so the client follows the server's parts
 * (TecStartupConfig.part) - its creative tab, JEI, and a Nookworks machine's menu, whose upgrade slot must be on both
 * sides or on neither - until it leaves. Sent as the server's data is (OnDatapackSyncEvent, on joining and on /reload),
 * ahead of the recipes that set JEI going, as Nookworks sends its world's parts. And what a player's screen tells the
 * server that no click carries: an Auto Crafter's pattern set from JEI, a ghost slot set from JEI (GhostSlots), and a
 * bucket or bottle clicked on a tank's gauge. And the blocks in the way of a cable a player was refused, shown to them.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecNetwork {
    /**
     * Server to client: this server's parts, by name ({@link TecParts#names()}); {@code joining} when the player has just
     * joined (not a /reload), so a setting the client cannot follow is told of once.
     */
    public record Parts(Map<String, Boolean> parts, boolean joining) implements CustomPacketPayload {
        public static final Type<Parts> TYPE = new Type<>(NookTech.id("parts"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Parts> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.<RegistryFriendlyByteBuf, String, Boolean, Map<String, Boolean>>map(LinkedHashMap::new,
                        ByteBufCodecs.stringUtf8(64), ByteBufCodecs.BOOL, 64), Parts::parts,
                ByteBufCodecs.BOOL, Parts::joining, Parts::new);

        @Override
        public Type<Parts> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: an Auto Crafter's whole pattern, set from a recipe by JEI's + (or one cell, an item dragged from
     * JEI's list onto it), for the screen open as {@code containerId}. Ghosts only - nothing is taken from the player. Its
     * cells are read as vanilla reads the one item a client may send it (a creative inventory's slot): each must be an
     * item a save can hold, or the packet is refused - a modified client's ghost with data no save takes (a stack size
     * of 0, a negative damage) was kept as the pattern, shown to every player who opened it and lost at the next save.
     */
    public record Pattern(int containerId, List<ItemStack> cells) implements CustomPacketPayload {
        public static final Type<Pattern> TYPE = new Type<>(NookTech.id("auto_crafter_pattern"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pattern> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pattern::containerId,
                ItemStack.validatedStreamCodec(ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC).apply(ByteBufCodecs.list(AutoCrafterBlockEntity.STOCK)),
                Pattern::cells, Pattern::new);

        @Override
        public Type<Pattern> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: an item dragged from JEI's list onto ghost slot {@code slot} of the screen open as
     * {@code containerId} ({@link GhostSlots}: the Stock Sensor's item, a Monitor's stock line). A ghost - nothing is
     * taken from the player; read as {@link Pattern}'s cells are, so only an item a save can hold comes over.
     */
    public record Ghost(int containerId, int slot, ItemStack item) implements CustomPacketPayload {
        public static final Type<Ghost> TYPE = new Type<>(NookTech.id("ghost_slot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ghost> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ghost::containerId, ByteBufCodecs.VAR_INT, Ghost::slot,
                ItemStack.validatedStreamCodec(ItemStack.OPTIONAL_UNTRUSTED_STREAM_CODEC), Ghost::item, Ghost::new);

        @Override
        public Type<Ghost> type() {
            return TYPE;
        }
    }

    /**
     * Server to client: a cable from {@code from} to {@code to} (its ends' tie points) was refused for the blocks in its
     * way, {@code blocks}: shown to the player who tried, its way swept with light and each block traced round
     * (client/ObstacleMarks), so they need not hunt for what the message means.
     */
    public record Obstacles(Vec3 from, Vec3 to, List<BlockPos> blocks) implements CustomPacketPayload {
        /** How many blocks are shown at most: enough to see a wall of them, not to flood the sky. */
        public static final int MOST = 24;
        public static final Type<Obstacles> TYPE = new Type<>(NookTech.id("obstacles"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Obstacles> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC, Obstacles::from, Vec3.STREAM_CODEC, Obstacles::to,
                BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)), Obstacles::blocks, Obstacles::new);

        @Override
        public Type<Obstacles> type() {
            return TYPE;
        }
    }

    /** Shows {@code player} the blocks in the way of the cable from {@code from} to {@code to} (none for a test's stand-in). */
    public static void showObstacles(@Nullable Player player, Vec3 from, Vec3 to, List<BlockPos> blocks) {
        if (player instanceof ServerPlayer server && server.connection != null && server.connection.hasChannel(Obstacles.TYPE) && !blocks.isEmpty()) {
            PacketDistributor.sendToPlayer(server, new Obstacles(from, to, blocks.subList(0, Math.min(blocks.size(), Obstacles.MOST))));
        }
    }

    /**
     * Client to server: the player struck the line they look at (client.LineStrikes) - a wire, a zipline cable or a ropeway
     * span, which a hit lands on no block or entity of. Nothing in it: the server picks the line again from where the
     * player looks (WireCutting#strike), as shears used on it would.
     */
    public record StrikeLine() implements CustomPacketPayload {
        public static final Type<StrikeLine> TYPE = new Type<>(NookTech.id("strike_line"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StrikeLine> STREAM_CODEC = StreamCodec.unit(new StrikeLine());

        @Override
        public Type<StrikeLine> type() {
            return TYPE;
        }
    }

    /**
     * Server to client: everything the Woodcutter can cut (woodcutting.Woodcutting, read off the server's crafting
     * recipes, which a client has none of), for JEI's pages. Sent as the server's data is, before the recipes that set
     * JEI going.
     */
    public record Woodcuts(List<dev.nooktech.woodcutting.Woodcutting.Made> made) implements CustomPacketPayload {
        public static final Type<Woodcuts> TYPE = new Type<>(NookTech.id("woodcuts"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Woodcuts> STREAM_CODEC = StreamCodec.of(
                (buf, payload) -> dev.nooktech.woodcutting.Woodcutting.Made.write(buf, payload.made()),
                buf -> new Woodcuts(dev.nooktech.woodcutting.Woodcutting.Made.read(buf)));

        @Override
        public Type<Woodcuts> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: the whole design of the Powered Loom open as {@code containerId}, from its design screen (each
     * change there, an undo, a saved design, a banner copied).
     */
    public record LoomDesign(int containerId, dev.nooktech.loom.BannerDesign design) implements CustomPacketPayload {
        public static final Type<LoomDesign> TYPE = new Type<>(NookTech.id("loom_design"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LoomDesign> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, LoomDesign::containerId, dev.nooktech.loom.BannerDesign.STREAM_CODEC, LoomDesign::design, LoomDesign::new);

        @Override
        public Type<LoomDesign> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        // "5": the gauge click payload went with the machine tabs (a bucket or bottle is filled and poured in the Liquid tab)
        // "6": block states the add-on's blocks have changed, which a client of another version would read as other blocks:
        // the Conveyor Trestle, the H-Beams and the Catwalk take water (the r25 check of 2026-11-28), so a 0.8.0 client is
        // turned away from a server with them, and the other way round
        // "7": the advancements redone, the statistics and a data component of the add-on's own (where a packed barrel was
        // packed) - registries a client of another version would not have (0.9.0)
        // "8": the Solar Trough and the Large Quarry (blocks, items, a menu) and the Large Quarry's held items as a data
        // component of its item - registries a 0.9.x client would not have (0.10.0)
        // "9": the Powered Loom's design sent whole from its design screen - a payload a 0.10.0 server would not know
        // "10": the Steel Brace (a block and its item) and the Motor's screen told of one thing more - a registry entry and a
        // number a 1.3.x client or server would not have (1.4.0)
        // "11": the Hand Truck's chosen chest boat or cart, a synced entity datum a 1.4.x client or server would not have
        // (1.5.0)
        // "12": the Quarry's screen, a unit's and a gear's slots where a 1.5 client has three for books
        // "13": the Lava Pipe and the Lava Tank (blocks, items, block entities) and the data map of what the Arc Furnace
        // melts - registries a 1.6 client would not have -, the Chunk Loader's screen without its gear's slot and the
        // lava the add-on's tank in Nookworks' Generator tells its screen of (1.7.0)
        // "14": the Brine Cauldron keeps what it quenched (a new block-state property, so block-state ids differ; 1.8.0)
        var registrar = event.registrar("14");
        registrar.playToClient(Parts.TYPE, Parts.STREAM_CODEC, (payload, context) -> heard(payload, context.connection().isMemoryConnection(),
                message -> context.player().sendSystemMessage(message)));
        // only into the player's own open Auto Crafter screen, still in reach; an item the world has switched off (an
        // experiment's) sets no cell, as vanilla's creative slot takes none
        registrar.playToClient(Obstacles.TYPE, Obstacles.STREAM_CODEC, (payload, context) -> dev.nooktech.client.ObstacleMarks.show(payload));
        registrar.playToClient(Woodcuts.TYPE, Woodcuts.STREAM_CODEC, (payload, context) -> dev.nooktech.woodcutting.Woodcutting.heard(payload.made()));
        registrar.playToServer(Pattern.TYPE, Pattern.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof AutoCrafterMenu menu && menu.containerId == payload.containerId() && menu.stillValid(player)) {
                FeatureFlagSet enabled = player.level().enabledFeatures();
                menu.setPattern(payload.cells().stream().map(cell -> cell.isItemEnabled(enabled) ? cell : ItemStack.EMPTY).toList());
                menu.patternSetBy(player);
            }
        });
        registrar.playToServer(Ghost.TYPE, Ghost.STREAM_CODEC, (payload, context) -> ghostSet(context.player(), payload));
        registrar.playToServer(LoomDesign.TYPE, LoomDesign.STREAM_CODEC, (payload, context) -> {
            Player player = context.player();
            if (!player.isSpectator() && player.containerMenu instanceof dev.nooktech.loom.PoweredLoomMenu menu && menu.containerId == payload.containerId()
                    && menu.stillValid(player)) {
                menu.setDesign(player, payload.design());
            }
        });
        registrar.playToServer(StrikeLine.TYPE, StrikeLine.STREAM_CODEC, (payload, context) -> {
            if (context.player().level() instanceof net.minecraft.server.level.ServerLevel level) {
                dev.nooktech.wire.WireCutting.strike(level, context.player());
            }
        });
    }

    /** The server's parts first: the creative tab and JEI, set going by the recipes that follow, show only those. */
    @SubscribeEvent
    static void datapackSync(OnDatapackSyncEvent event) {
        Map<String, Boolean> parts = TecStartupConfig.localParts();
        ServerPlayer joining = event.getPlayer();
        event.getRelevantPlayers()
                .filter((ServerPlayer player) -> player.connection.hasChannel(Parts.TYPE)) // a test's stand-in player has none
                .forEach(player -> PacketDistributor.sendToPlayer(player, new Parts(parts, player == joining)));
        Woodcuts woodcuts = new Woodcuts(dev.nooktech.woodcutting.Woodcutting.of(event.getPlayerList().getServer()).made());
        event.getRelevantPlayers().filter((ServerPlayer player) -> player.connection.hasChannel(Woodcuts.TYPE))
                .forEach(player -> PacketDistributor.sendToPlayer(player, woodcuts));
    }

    /**
     * A client hears the server's parts: it follows them, unless the server is its own (single player, or the host of a
     * LAN game: the same file), and is told, on joining, of a setting it cannot follow. Public for tests.
     */
    public static void heard(Parts payload, boolean ownServer, Consumer<Component> tell) {
        if (ownServer) {
            return;
        }
        TecStartupConfig.followServer(payload.parts());
        if (payload.joining()) {
            TecStartupConfig.mismatch(payload.parts()).ifPresent(tell);
        }
    }

    /**
     * A ghost dropped from JEI heard: only into the player's own open screen, the one it was dropped on, still in reach,
     * never a spectator's; an item the world has switched off sets nothing. True if a slot was set. Public for tests.
     */
    public static boolean ghostSet(Player player, Ghost payload) {
        return !player.isSpectator() && player.containerMenu instanceof GhostSlots slots && player.containerMenu.containerId == payload.containerId()
                && player.containerMenu.stillValid(player) && payload.item().isItemEnabled(player.level().enabledFeatures())
                && slots.setGhost(payload.slot(), GhostSlots.of(payload.item(), player.level().registryAccess()));
    }

    private TecNetwork() {}
}
