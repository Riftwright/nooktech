package dev.nooktech.deck;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.BankMachineMenu;
import dev.nooktech.databank.Collected;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;

/**
 * The Tape Deck's screen: a machine's with a Data Bank's page ({@link BankMachineMenu}, the bank's music discs). What
 * plays comes as numbers: whether a song plays, which - its disc's place in the list of every disc there is, the same
 * on both sides - and the mode; how far the song has run comes as the machine's progress does. Its buttons: a disc's
 * place + {@link #PLAY_BUTTON} plays that disc, {@link #STOP}, {@link #NEXT}, {@link #PREVIOUS}, and {@link #MODE}
 * turns to the next mode.
 */
public class TapeDeckMenu extends BankMachineMenu {
    public static final int STOP = 900;
    public static final int NEXT = 901;
    public static final int PREVIOUS = 902;
    public static final int MODE = 903;
    public static final int PLAY_BUTTON = 1000;
    /** The bank's collecting slot on its page. */
    public static final int COLLECT_X = 9;
    public static final int COLLECT_Y = 97;

    private final @Nullable TapeDeckBlockEntity deck;
    private final List<Item> all;
    private final DataSlot playing;
    private final DataSlot track;
    private final DataSlot mode;

    /** Opens the screen of {@code deck} for {@code player}. */
    public static void open(Player player, TapeDeckBlockEntity deck) {
        Component title = deck.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, deck), title),
                buf -> TecMachineMenu.write(buf, TecLayout.TAPE_DECK, deck.getBlockPos()));
    }

    /** The server's, over {@code deck} (also for tests). */
    public static TapeDeckMenu server(int containerId, Inventory inventory, TapeDeckBlockEntity deck) {
        return new TapeDeckMenu(containerId, inventory, deck.slots(), TecMachineMenu.data(deck), deck, deck.getBlockPos(),
                Bank.server(Collected.Kind.DISCS, deck), deck.getLevel().recipeAccess());
    }

    public static TapeDeckMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        RecipeAccess recipes = inventory.player.level().recipeAccess();
        Container slots = new SimpleContainer(TecLayout.TAPE_DECK.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return slot == TapeDeckBlockEntity.DISC && stack.has(DataComponents.JUKEBOX_PLAYABLE);
            }
        };
        return new TapeDeckMenu(containerId, inventory, slots, TecMachineMenu.clientData(), null, pos, Bank.client(Collected.Kind.DISCS, () -> recipes),
                recipes);
    }

    private TapeDeckMenu(int containerId, Inventory inventory, Container slots, ContainerData data, @Nullable TapeDeckBlockEntity deck,
            @Nullable BlockPos pos, Bank bank, RecipeAccess recipes) {
        super(TecMenus.TAPE_DECK.get(), containerId, inventory, TecLayout.TAPE_DECK, slots, data, deck, pos, List.of(), bank, COLLECT_X, COLLECT_Y);
        this.deck = deck;
        this.all = Collected.Kind.DISCS.all(recipes);
        if (deck == null) {
            this.playing = DataSlot.standalone();
            this.track = DataSlot.standalone();
            this.mode = DataSlot.standalone();
        } else {
            this.playing = shown(() -> deck.playing() ? 1 : 0);
            this.track = shown(() -> deck.track() == null ? 0 : this.all.indexOf(deck.track()) + 1);
            this.mode = shown(() -> deck.mode().ordinal());
        }
        this.addDataSlot(this.playing);
        this.addDataSlot(this.track);
        this.addDataSlot(this.mode);
    }

    private static DataSlot shown(java.util.function.IntSupplier value) {
        return new DataSlot() {
            @Override
            public int get() {
                return value.getAsInt();
            }

            @Override
            public void set(int ignored) {}
        };
    }

    /** Every music disc there is, in the registry's order: the places the buttons count by. */
    public List<Item> all() {
        return this.all;
    }

    public boolean playing() {
        return this.playing.get() != 0;
    }

    /** The disc whose song plays, or last played; null for none. */
    public @Nullable Item track() {
        int place = this.track.get() - 1;
        return place >= 0 && place < this.all.size() ? this.all.get(place) : null;
    }

    public TapeDeckBlockEntity.Mode mode() {
        return TapeDeckBlockEntity.Mode.byId(this.mode.get());
    }

    /** Its list, as a client can tell it: the disc in its slot, then what its bank - with power - has learnt, each once. */
    public List<Item> tracks() {
        List<Item> tracks = new ArrayList<>();
        ItemStack own = this.slots.get(TapeDeckBlockEntity.DISC).getItem();
        if (own.has(DataComponents.JUKEBOX_PLAYABLE)) {
            tracks.add(own.getItem());
        }
        if (this.bankState() == 2) {
            for (Item disc : this.learnt()) {
                if (!tracks.contains(disc)) {
                    tracks.add(disc);
                }
            }
        }
        return tracks;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < STOP || id > MODE && id < PLAY_BUTTON) {
            return super.clickMenuButton(player, id);
        }
        if (this.deck == null || !(this.deck.getLevel() instanceof ServerLevel level)) {
            return true;
        }
        Item disc = null;
        switch (id) {
            case STOP -> this.deck.stop(level);
            case NEXT -> disc = this.deck.next(level);
            case PREVIOUS -> disc = this.deck.previous();
            case MODE -> this.deck.setMode(TapeDeckBlockEntity.Mode.byId((this.deck.mode().ordinal() + 1) % TapeDeckBlockEntity.Mode.values().length));
            default -> disc = id - PLAY_BUTTON < this.all.size() ? this.all.get(id - PLAY_BUTTON) : null;
        }
        if (disc != null && this.deck.play(level, disc)) {
            TecTriggers.did(player, TecTriggers.TRACK_PLAYED);
        }
        return true;
    }
}
