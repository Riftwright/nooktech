package dev.nooktech.databank;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nookworks.spawner.SpawnerControllerBlockEntity;
import dev.nookworks.spawner.SpawnerControllerMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Data Bank page's wiring beyond Nookworks' slots, numbers and buttons: the bank's book and redstone map sent to a
 * player whose Spawner Controller screen is open, again whenever either changes ({@link Book}); and the two things a
 * click on the page asks that carry a mob - switch the spawners to it, or map a strength to it ({@link Action}).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class DataBankNetwork {
    /** What each player's open controller screen was last sent: its menu, the bank and the bank's revision. */
    private static final Map<Player, Integer> SENT = new WeakHashMap<>();

    /** Server to client: the book of the bank the screen {@code containerId} works ({@code present} false: no bank). */
    public record Book(int containerId, boolean present, List<Identifier> book, List<String> map, Optional<Identifier> lastMob)
            implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(NookTech.id("data_bank_book"));
        public static final StreamCodec<ByteBuf, Book> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Book::containerId, ByteBufCodecs.BOOL, Book::present,
                Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), Book::book,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Book::map,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Book::lastMob, Book::new);

        @Override
        public Type<Book> type() {
            return TYPE;
        }
    }

    /** Client to server: on the screen {@code containerId}, switch to {@code mob} ({@link #SWITCH}) or map {@code strength} to it. */
    public record Action(int containerId, int op, Identifier mob, int strength) implements CustomPacketPayload {
        public static final int SWITCH = 0;
        public static final int MAP = 1;
        public static final Type<Action> TYPE = new Type<>(NookTech.id("data_bank_action"));
        public static final StreamCodec<ByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::containerId, ByteBufCodecs.VAR_INT, Action::op, Identifier.STREAM_CODEC, Action::mob,
                ByteBufCodecs.VAR_INT, Action::strength, Action::new);

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Book.TYPE, Book.STREAM_CODEC, (payload, context) -> DataBankView.heard(payload));
        registrar.playToServer(Action.TYPE, Action.STREAM_CODEC, (payload, context) -> act(context.player(), payload));
    }

    /**
     * {@code player} asks {@code action} of the bank their open controller screen works: only that screen, still in reach,
     * never a spectator. Public for tests.
     */
    public static MobDataBankBlockEntity.@Nullable Result act(Player player, Action action) {
        if (player.isSpectator() || !(player.containerMenu instanceof SpawnerControllerMenu menu) || menu.containerId != action.containerId()
                || !menu.stillValid(player) || menu.controller() == null || !(player.level() instanceof ServerLevel level)) {
            return null;
        }
        MobDataBankBlockEntity bank = DataBankExtension.bank(menu.controller());
        if (bank == null) {
            return null;
        }
        return switch (action.op()) {
            case Action.SWITCH -> bank.switchTo(level, action.mob());
            // its page does not open without power: nor does its map change
            case Action.MAP -> bank.powered() ? bank.map(level, action.strength(), action.mob()) : bank.noPower(level);
            default -> null;
        };
    }

    /** Each tick, a player whose controller screen is open is sent its bank's book when it is new to them or has changed. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof SpawnerControllerMenu menu) || menu.controller() == null) {
            SENT.remove(player);
            return;
        }
        Book book = book(menu.containerId, menu.controller());
        int key = 31 * (31 * menu.containerId + (book.present() ? 1 : 0)) + book.hashCode();
        Integer sent = SENT.get(player);
        if ((sent == null || sent != key) && player.connection.hasChannel(Book.TYPE)) {
            SENT.put(player, key);
            PacketDistributor.sendToPlayer(player, book);
        }
    }

    /** What the screen {@code containerId} open on {@code controller} is to be sent. Public for tests. */
    public static Book book(int containerId, SpawnerControllerBlockEntity controller) {
        MobDataBankBlockEntity bank = DataBankExtension.bank(controller);
        if (bank == null) {
            return new Book(containerId, false, List.of(), List.of(), Optional.empty());
        }
        List<String> map = new ArrayList<>();
        for (int i = 0; i < MobDataBankBlockEntity.STRENGTHS; i++) {
            Identifier mob = bank.mapped(i);
            map.add(mob == null ? "" : mob.toString());
        }
        return new Book(containerId, true, List.copyOf(bank.book()), map, Optional.ofNullable(bank.lastMob()));
    }

    private DataBankNetwork() {}
}
