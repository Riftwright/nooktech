package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * A Storage Terminal's screen (StorageTerminalBlockEntity). Its slots are only the crafting grid at its side - a result
 * and nine cells - and the player's inventory; the network's containers and items are not slots but sent as data
 * ({@link StorageView}, kept up to date by {@link #broadcastChanges}), and what the player does with them comes back as
 * requests ({@link #act}, {@link #fill}), each matched against what is really there before anything moves, inside one
 * transaction, so nothing is made or lost.
 * <p>
 * Taking a crafted item refills each cell it emptied from the chosen containers, so a shift-click crafts as many as there
 * are ingredients and room in the inventory; what a recipe leaves in a cell (a milk bucket's empty bucket) goes back to
 * the containers first. Closed, its grid goes back into the containers, and what does not fit to the player.
 */
public class StorageMenu extends AbstractContainerMenu {
    // ---- the screen's layout, which the slots' places follow
    public static final int WIDTH = 236;
    public static final int HEIGHT = 233;
    public static final int TILE = 18;
    public static final int TILES_X = 8;
    public static final int TILES_Y = 21;
    public static final int TILE_COLS = 2;
    public static final int TILE_ROWS = 6;
    public static final int LIST_X = 58;
    public static final int LIST_Y = 21;
    public static final int LIST_COLS = 9;
    public static final int LIST_ROWS = 6;
    public static final int INVENTORY_X = 38;
    public static final int INVENTORY_Y = 153;
    /** The side panel (the crafting and settings tabs' page): from just inside the screen's right rim. */
    public static final int SIDE_X = WIDTH - 4;
    public static final int SIDE_W = 108;
    public static final int GRID_X = SIDE_X + (SIDE_W - 54) / 2 + 1;
    public static final int GRID_Y = 31;
    public static final int RESULT_X = GRID_X + 18;
    /** The crafting result: its brass frame's top just under the arrow's point from the grid (StorageScreen). */
    public static final int RESULT_Y = 102;

    // ---- the slots
    public static final int GRID = 9;
    public static final int RESULT_SLOT = 0;
    public static final int GRID_START = 1;
    public static final int INVENTORY_START = GRID_START + GRID;
    public static final int INVENTORY_END = INVENTORY_START + Inventory.INVENTORY_SIZE;

    // ---- what the screen asks (StoragePayloads.Action's op)
    /** Choose containers: {@code a} 1 for all of them, else {@code ids}. */
    public static final int CHOOSE = 0;
    /** Take {@code resource} from the list: {@code a} {@link #TAKE_STACK}, {@link #TAKE_HALF} or {@link #TAKE_TO_INVENTORY}. */
    public static final int TAKE = 1;
    /** Put what is held into container {@code a} ({@link #LIST}: by the list's routing): {@code b} {@link #PUT_ALL} or {@link #PUT_ONE}. */
    public static final int PUT = 2;
    /** Lock {@code ids} ({@code a} 1) or unlock them (0). */
    public static final int LOCK = 3;
    /** Set the insert ({@code a} 0) or extract (1) priority of {@code ids} to {@code b}. */
    public static final int PRIORITY = 4;
    /** Put the crafting grid's items back into the containers. */
    public static final int CLEAR_GRID = 5;
    public static final int TAKE_STACK = 0;
    public static final int TAKE_HALF = 1;
    public static final int TAKE_TO_INVENTORY = 2;
    public static final int PUT_ALL = 0;
    public static final int PUT_ONE = 1;
    public static final int LIST = -1;

    /** How often, in ticks, the server walks the network again, and looks again into its containers. */
    private static final int SCAN_EVERY = 20;
    private static final int SYNC_EVERY = 5;
    /** The most items a cell of JEI's + is tried with: one recipe slot's choices (any planks), more than enough. */
    public static final int MOST_OPTIONS = 16;
    /**
     * What one screen is listened to in a tick at most: requests past it are let go, as a click too many. Enough for a
     * Shift-drag swept fast across a row of the list (nine cells) within a tick.
     */
    private static final int MOST_ACTS_PER_TICK = 16;
    /** The containers a terminal reaches for the quest book's "ten boxes as one". */
    private static final int TERMINAL_TEN = 10;
    /** The most crafts refilled from the containers in a tick: a shift-click crafting a stack of stacks stops past it. */
    private static final int MOST_REFILLS_PER_TICK = 256;

    private final @Nullable StorageTerminalBlockEntity terminal;
    private final BlockPos pos;
    private final Player player;
    private final CraftingContainer craft;
    private final ResultContainer result = new ResultContainer();
    /** The client's picture of the network. */
    private final StorageView view = new StorageView();
    /** On the client: whether the crafting tab is open, so its slots are shown and clicked. */
    private boolean craftingShown;

    // ---- the server's
    private StorageNetwork.Scan scan = StorageNetwork.Scan.EMPTY;
    private final Map<Long, Integer> ids = new HashMap<>();
    private final Map<Integer, StorageNetwork.Member> members = new HashMap<>();
    private final Map<Integer, StorageTile> sent = new HashMap<>();
    private List<Integer> sentOrder = List.of();
    private int sentState = -1;
    private int sentLeftOut = -1;
    private boolean sentTooLong;
    private long scannedAt = Long.MIN_VALUE / 2;
    private long syncedAt = Long.MIN_VALUE / 2;
    private boolean dirty = true;
    private int nextId = 1;
    private boolean allChosen = true;
    private final Set<Integer> chosen = new LinkedHashSet<>();
    /** While the grid is being filled or refilled: its result worked out once at the end, not after each cell. */
    private boolean placing;
    /** Why each container may not be reached, by its number (StorageNetwork#guard); none listed are free. */
    private final Map<Integer, Integer> guards = new HashMap<>();
    /** The tick the counts below are of, and what this screen asked or did in it. */
    private long tickAt = Long.MIN_VALUE;
    private int actsThisTick;
    private boolean filledThisTick;
    private int refillsThisTick;

    /** Opens the screen of {@code terminal} for {@code player}. */
    public static void open(Player player, StorageTerminalBlockEntity terminal) {
        Component title = terminal.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new StorageMenu(id, inventory, terminal, terminal.getBlockPos()), title),
                buf -> buf.writeBlockPos(terminal.getBlockPos()));
    }

    public static StorageMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new StorageMenu(containerId, inventory, null, buf.readBlockPos());
    }

    public StorageMenu(int containerId, Inventory inventory, @Nullable StorageTerminalBlockEntity terminal, BlockPos pos) {
        super(TecMenus.STORAGE.get(), containerId);
        this.terminal = terminal;
        this.pos = pos;
        this.player = inventory.player;
        this.craft = new TransientCraftingContainer(this, 3, 3);
        this.addSlot(new Result(this.player, this.craft, this.result, RESULT_X, RESULT_Y));
        for (int i = 0; i < GRID; i++) {
            this.addSlot(new Cell(this.craft, i, GRID_X + i % 3 * 18, GRID_Y + i / 3 * 18));
        }
        this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        this.addDataSlot(this.redstone);
    }

    /** The terminal's redstone mode, sent as a number as every machine screen's is. */
    private final DataSlot redstone = new DataSlot() {
        @Override
        public int get() {
            return StorageMenu.this.terminal == null ? this.shown : StorageMenu.this.terminal.redstoneMode().ordinal();
        }

        private int shown;

        @Override
        public void set(int value) {
            this.shown = value;
        }
    };

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.redstone.get());
    }

    /** The redstone button: the terminal's mode turned to the next. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && this.terminal != null) {
            this.terminal.setRedstoneMode(this.terminal.redstoneMode().next());
            return true;
        }
        return false;
    }

    public StorageView view() {
        return this.view;
    }

    public BlockPos pos() {
        return this.pos;
    }

    /** On the client: the crafting tab opened or closed, its slots shown or not. */
    public void showCrafting(boolean shown) {
        this.craftingShown = shown;
    }

    public boolean craftingShown() {
        return this.craftingShown;
    }

    /** A cell of the crafting grid: shown while its tab is open. */
    private class Cell extends Slot {
        Cell(Container container, int slot, int x, int y) {
            super(container, slot, x, y, Slot.Section.CONTAINER);
        }

        @Override
        public boolean isActive() {
            return StorageMenu.this.terminal != null || StorageMenu.this.craftingShown;
        }
    }

    /** The crafting grid's result: taken, the cells it emptied are filled again from the chosen containers. */
    private class Result extends ResultSlot {
        private final CraftingContainer grid;

        Result(Player player, CraftingContainer grid, Container result, int x, int y) {
            super(player, grid, result, 0, x, y);
            this.grid = grid;
        }

        @Override
        public boolean isActive() {
            return StorageMenu.this.terminal != null || StorageMenu.this.craftingShown;
        }

        @Override
        public void onTake(Player player, ItemStack carried) {
            List<ItemStack> before = new ArrayList<>(GRID);
            for (int i = 0; i < GRID; i++) {
                before.add(this.grid.getItem(i).copy());
            }
            super.onTake(player, carried);
            StorageMenu.this.refill(before);
            if (StorageMenu.this.terminal != null && !StorageMenu.this.members.isEmpty()) {
                TecTriggers.did(player, TecTriggers.TERMINAL_CRAFTED); // made at a terminal reaching its containers
            }
        }
    }

    // ---- the server: keeping the screen up to date

    /** Every tick the screen is open: the network walked again now and then, and the screen told what changed. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.terminal == null || !(this.player instanceof ServerPlayer serverPlayer) || this.terminal.getLevel() == null) {
            return;
        }
        long now = this.terminal.getLevel().getGameTime();
        if (now - this.scannedAt >= SCAN_EVERY) {
            this.rescan();
        }
        if (this.dirty || now - this.syncedAt >= SYNC_EVERY) {
            this.syncedAt = now;
            this.dirty = false;
            StoragePayloads.Sync sync = this.sync();
            if (sync != null) {
                StoragePayloads.send(serverPlayer, sync);
            }
        }
    }

    /** Walks the network again (none while the terminal has no power). */
    private void rescan() {
        StorageTerminalBlockEntity terminal = this.terminal;
        Level level = terminal == null ? null : terminal.getLevel();
        if (level == null) {
            return;
        }
        this.scannedAt = level.getGameTime();
        this.scan = terminal.powered() ? StorageNetwork.scan(level, this.pos) : StorageNetwork.Scan.EMPTY;
        this.members.clear();
        Set<Long> keys = new HashSet<>();
        for (StorageNetwork.Member member : this.scan.members()) {
            int id = this.ids.computeIfAbsent(member.key(), key -> this.nextId++);
            this.members.put(id, member);
            keys.add(member.key());
        }
        this.guards.clear();
        if (level instanceof ServerLevel server) {
            this.members.forEach((id, member) -> {
                int guard = StorageNetwork.guard(server, terminal, member, this.player);
                if (guard != StorageNetwork.FREE) {
                    this.guards.put(id, guard);
                }
            });
        }
        terminal.counted(this.scan.members().size());
        if (!this.scan.members().isEmpty()) {
            TecTriggers.did(this.player, TecTriggers.TERMINAL_JOINED); // its player reaches a container through it
        }
        if (this.scan.members().size() >= TERMINAL_TEN) {
            TecTriggers.did(this.player, TecTriggers.TERMINAL_TEN);
        }
        terminal.forgetBut(keys);
        this.chosen.retainAll(this.members.keySet());
    }

    /** Walks the network again now and tells the screen at once (after the player changed something). */
    public void refresh() {
        this.rescan();
        this.dirty = true;
        this.broadcastChanges();
    }

    /** What to send the screen: the tiles not as last sent, the order, the state; null if nothing changed. */
    private StoragePayloads.@Nullable Sync sync() {
        StorageTerminalBlockEntity terminal = this.terminal;
        Level level = terminal == null ? null : terminal.getLevel();
        if (level == null) {
            return null;
        }
        int state = !terminal.powered() ? terminal.redstoneMode().allows(level.hasNeighborSignal(this.pos)) ? StoragePayloads.NO_POWER
                : StoragePayloads.REDSTONE : StoragePayloads.WORKING;
        List<Integer> order = new ArrayList<>();
        List<StorageTile> changed = new ArrayList<>();
        for (StorageNetwork.Member member : this.scan.members()) {
            int id = this.ids.get(member.key());
            StorageTile tile = this.tile(level, id, member);
            if (tile == null) {
                continue;
            }
            order.add(id);
            if (!tile.equals(this.sent.get(id))) {
                changed.add(tile);
                this.sent.put(id, tile);
            }
        }
        this.sent.keySet().retainAll(order);
        if (changed.isEmpty() && order.equals(this.sentOrder) && state == this.sentState && this.scan.leftOut() == this.sentLeftOut
                && this.scan.tooLong() == this.sentTooLong) {
            return null;
        }
        this.sentOrder = order;
        this.sentState = state;
        this.sentLeftOut = this.scan.leftOut();
        this.sentTooLong = this.scan.tooLong();
        return new StoragePayloads.Sync(this.containerId, state, this.scan.leftOut(), this.scan.tooLong(), order, changed);
    }

    /** Container {@code member} as its tile shows it; null if it is gone. */
    private @Nullable StorageTile tile(Level level, int id, StorageNetwork.Member member) {
        ResourceHandler<ItemResource> handler = StorageNetwork.handler(level, member, this.player);
        if (handler == null || this.terminal == null) {
            return null;
        }
        BlockState here = level.getBlockState(member.pos());
        int guard = this.guards.getOrDefault(id, StorageNetwork.FREE);
        if (guard != StorageNetwork.FREE) {
            // not reached into: shown as there, nothing of what it holds told
            return new StorageTile(id, member.pos(), this.name(level, member, here), ItemResource.of(here.getBlock().asItem()), member.ender(), 0, 0, 0,
                    false, this.terminal.settings(member.key()), guard, List.of(), List.of());
        }
        Map<ItemResource, Long> held = new java.util.LinkedHashMap<>();
        int slots = handler.size();
        int used = 0;
        double fill = 0;
        boolean full = slots > 0;
        for (int i = 0; i < slots; i++) {
            ItemResource resource = handler.getResource(i);
            long amount = handler.getAmountAsLong(i);
            if (resource.isEmpty() || amount <= 0) {
                full = false;
                continue;
            }
            used++;
            long room = Math.max(1, handler.getCapacityAsLong(i, resource));
            fill += Math.min(1.0, (double) amount / room);
            if (amount < room) {
                full = false;
            }
            if (held.size() < StorageTile.MOST_KINDS || held.containsKey(resource)) {
                held.merge(resource, amount, Long::sum);
            }
        }
        BlockState state = level.getBlockState(member.pos());
        return new StorageTile(id, member.pos(), this.name(level, member, state), ItemResource.of(state.getBlock().asItem()), member.ender(), slots, used,
                slots == 0 ? 0 : (int) Math.round(fill * 1000 / slots), full, this.terminal.settings(member.key()), StorageNetwork.FREE, List.copyOf(held.keySet()),
                List.copyOf(held.values()));
    }

    /** A container's name: as renamed (either half of a large chest), a large chest's, or its block's. */
    private Component name(Level level, StorageNetwork.Member member, BlockState state) {
        BlockEntity entity = level.getBlockEntity(member.pos());
        if (entity instanceof Nameable named && named.hasCustomName()) {
            return named.getCustomName();
        }
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockEntity other = level.getBlockEntity(member.pos().relative(ChestBlock.getConnectedDirection(state)));
            if (other instanceof Nameable named && named.hasCustomName()) {
                return named.getCustomName();
            }
            return Component.translatable("container.chestDouble");
        }
        return state.getBlock().getName();
    }

    // ---- the server: what the player does

    /** The containers of {@code which}, as their slots are reached now, in the walk's order. */
    private List<StorageNetwork.Link> links(Set<Integer> which) {
        List<StorageNetwork.Link> links = new ArrayList<>();
        Level level = this.terminal == null ? null : this.terminal.getLevel();
        if (level == null || !this.terminal.powered()) {
            return links;
        }
        List<StorageNetwork.Member> all = this.scan.members();
        for (int i = 0; i < all.size(); i++) {
            StorageNetwork.Member member = all.get(i);
            Integer id = this.ids.get(member.key());
            if (id == null || !which.contains(id) || this.guards.containsKey(id)) {
                continue;
            }
            ResourceHandler<ItemResource> handler = StorageNetwork.handler(level, member, this.player);
            if (handler != null) {
                links.add(new StorageNetwork.Link(member, handler, this.terminal.settings(member.key()), i));
            }
        }
        return links;
    }

    /** The containers chosen on the screen. */
    private Set<Integer> chosenIds() {
        return this.allChosen ? new LinkedHashSet<>(this.members.keySet()) : new LinkedHashSet<>(this.chosen);
    }

    /**
     * The containers the item list takes from and puts into: the chosen, less the locked - unless one alone is chosen,
     * which the player means to reach into (StorageView#routable).
     */
    public List<StorageNetwork.Link> routed() {
        Set<Integer> ids = this.chosenIds();
        List<StorageNetwork.Link> chosen = this.links(ids);
        // "one alone chosen" counts the chosen as the screen does, guarded ones too: counted after the guarded were left
        // out, a locked chest chosen beside one in another's claim was taken for the one chosen, and filled and emptied
        // though the screen showed it locked (the 2026-10-29 review)
        if (ids.stream().filter(this.members::containsKey).count() == 1) {
            return chosen;
        }
        return chosen.stream().filter(link -> !link.settings().locked()).toList();
    }

    /** Whether the screen may ask one more thing this tick ({@code fill}: JEI's +, once a tick). */
    private boolean mayAsk(boolean fill) {
        this.newTick();
        if (fill ? this.filledThisTick : this.actsThisTick >= MOST_ACTS_PER_TICK) {
            return false;
        }
        if (fill) {
            this.filledThisTick = true;
        } else {
            this.actsThisTick++;
        }
        return true;
    }

    /** The counts of what was asked and done started afresh with each tick. */
    private void newTick() {
        long now = this.terminal == null || this.terminal.getLevel() == null ? 0 : this.terminal.getLevel().getGameTime();
        if (now != this.tickAt) {
            this.tickAt = now;
            this.actsThisTick = 0;
            this.filledThisTick = false;
            this.refillsThisTick = 0;
        }
    }

    /** Does what the screen asked; the screen is told at once only if anything came of it. */
    public void act(Player player, StoragePayloads.Action action) {
        if (this.terminal == null || !this.mayAsk(false)) {
            return;
        }
        boolean changed = switch (action.op()) {
            case CHOOSE -> {
                this.allChosen = action.a() == 1;
                this.chosen.clear();
                if (!this.allChosen) {
                    action.ids().stream().filter(this.members::containsKey).forEach(this.chosen::add);
                }
                yield false;
            }
            case TAKE -> this.take(player, action.resource(), action.a());
            case PUT -> this.put(action.a(), action.b() == PUT_ONE);
            case LOCK -> this.configure(action.ids(), settings -> settings.withLocked(action.a() == 1));
            case PRIORITY -> this.configure(action.ids(), settings -> action.a() == 0 ? settings.withInsert(action.b())
                    : settings.withExtract(action.b()));
            case CLEAR_GRID -> this.clearGrid(player);
            default -> false;
        };
        if (changed) {
            this.dirty = true;
            this.broadcastChanges();
        }
    }

    private boolean configure(List<Integer> which, java.util.function.UnaryOperator<StorageSettings> change) {
        if (this.terminal == null) {
            return false;
        }
        boolean changed = false;
        for (int id : which) {
            StorageNetwork.Member member = this.members.get(id);
            if (member != null) {
                StorageSettings was = this.terminal.settings(member.key());
                StorageSettings now = change.apply(was);
                if (!now.equals(was)) {
                    this.terminal.setSettings(member.key(), now);
                    changed = true;
                }
            }
        }
        return changed;
    }

    /**
     * Takes {@code resource} out of the list: a stack of it into the hand ({@link #TAKE_STACK}), half a stack
     * ({@link #TAKE_HALF}), or a stack straight into the inventory, as much as fits ({@link #TAKE_TO_INVENTORY}).
     */
    public boolean take(Player player, ItemResource resource, int how) {
        if (resource.isEmpty() || how != TAKE_TO_INVENTORY && !this.getCarried().isEmpty()) {
            return false;
        }
        List<StorageNetwork.Link> from = this.routed();
        long have = StorageNetwork.count(from, resource);
        if (have <= 0) {
            return false;
        }
        int stack = (int) Math.min(resource.getMaxStackSize(), have);
        if (how == TAKE_TO_INVENTORY) {
            ResourceHandler<ItemResource> inventory = PlayerInventoryWrapper.of(player).getMainSlots();
            try (Transaction tx = Transaction.openRoot()) {
                int room;
                try (Transaction ask = Transaction.open(tx)) {
                    room = ResourceHandlerUtil.insertStacking(inventory, resource, stack, ask); // asked only: not committed
                }
                int got = StorageNetwork.extract(from, resource, room, tx);
                int put = got == 0 ? 0 : ResourceHandlerUtil.insertStacking(inventory, resource, got, tx);
                if (got > 0 && put == got) {
                    tx.commit();
                    return true;
                }
            }
            return false;
        }
        int want = how == TAKE_HALF ? (stack + 1) / 2 : stack;
        try (Transaction tx = Transaction.openRoot()) {
            int got = StorageNetwork.extract(from, resource, want, tx);
            if (got > 0) {
                tx.commit();
                this.setCarried(resource.toStack(got));
                return true;
            }
        }
        return false;
    }

    /**
     * Puts what the player holds, or one of it, into container {@code target} - whether locked or not: it was dropped on
     * that one - or into the list ({@link #LIST}), by its routing.
     */
    public boolean put(int target, boolean one) {
        ItemStack carried = this.getCarried();
        if (carried.isEmpty()) {
            return false;
        }
        List<StorageNetwork.Link> into = target == LIST ? this.routed() : this.links(Set.of(target));
        ItemResource resource = ItemResource.of(carried);
        try (Transaction tx = Transaction.openRoot()) {
            int moved = StorageNetwork.insert(into, resource, one ? 1 : carried.getCount(), tx);
            if (moved > 0) {
                tx.commit();
                ItemStack left = carried.copy();
                left.shrink(moved);
                this.setCarried(left.isEmpty() ? ItemStack.EMPTY : left);
                return true;
            }
        }
        return false;
    }

    /** Puts {@code stack} into the list by its routing; returns what did not fit. */
    private ItemStack store(ItemStack stack) {
        return this.store(stack, this.routed());
    }

    /** Puts {@code stack} into {@code links}; returns what did not fit. */
    private ItemStack store(ItemStack stack, List<StorageNetwork.Link> links) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int moved = StorageNetwork.insert(links, ItemResource.of(stack), stack.getCount(), tx);
            tx.commit();
            ItemStack left = stack.copy();
            left.shrink(moved);
            return left;
        }
    }

    /** The crafting grid's items back into the containers, what does not fit into the inventory, the rest left in it. */
    private boolean clearGrid(Player player) {
        if (this.craft.isEmpty()) {
            return false;
        }
        this.placing = true;
        for (int i = 0; i < GRID; i++) {
            ItemStack left = this.store(this.craft.getItem(i));
            if (!left.isEmpty() && player.getInventory().add(left)) {
                left = ItemStack.EMPTY;
            }
            this.craft.setItem(i, left);
        }
        this.placing = false;
        this.slotsChanged(this.craft);
        return true;
    }

    /**
     * After a craft: each cell that held something before ({@code before}) filled again to as many as it held, from the
     * chosen containers; what the recipe left in a cell in its stead put away first (into the containers, else the
     * inventory), or the cell is left as it is.
     */
    private void refill(List<ItemStack> before) {
        if (this.terminal == null || !this.terminal.powered()) {
            return;
        }
        this.newTick();
        if (++this.refillsThisTick > MOST_REFILLS_PER_TICK) {
            return; // the grid left as the craft left it: a shift-click stops here
        }
        List<StorageNetwork.Link> from = this.routed();
        this.placing = true;
        try {
            for (int i = 0; i < GRID; i++) {
                ItemStack was = before.get(i);
                ItemStack now = this.craft.getItem(i);
                if (was.isEmpty()) {
                    continue;
                }
                if (!now.isEmpty() && !ItemStack.isSameItemSameComponents(now, was)) {
                    ItemStack left = this.store(now);
                    if (!left.isEmpty() && !this.player.getInventory().add(left)) {
                        this.craft.setItem(i, left);
                        continue;
                    }
                    this.craft.setItem(i, ItemStack.EMPTY);
                    now = ItemStack.EMPTY;
                }
                int need = was.getCount() - now.getCount();
                if (need <= 0) {
                    continue;
                }
                try (Transaction tx = Transaction.openRoot()) {
                    int got = StorageNetwork.extract(from, ItemResource.of(was), need, tx);
                    if (got > 0) {
                        tx.commit();
                        this.craft.setItem(i, was.copyWithCount(now.getCount() + got));
                    }
                }
            }
        } finally {
            this.placing = false;
        }
        this.slotsChanged(this.craft);
    }

    /**
     * JEI's +: the grid emptied into the containers, then filled from {@code cells} - each the items its recipe slot
     * takes, one of them chosen for every set ({@link GridFill}: the most sets, an earlier option where as many) - only
     * from what the list may take (the chosen containers, as routed), as the player asked: one set, or as many as there
     * are and fit ({@code max}). Worked out from one count of what the list holds, then taken in one go; short of a set,
     * nothing is taken.
     */
    public void fill(Player player, List<List<ItemResource>> cells, boolean max) {
        if (this.terminal == null || cells.size() > GRID || !this.terminal.powered() || !this.mayAsk(true)) {
            return;
        }
        this.clearGrid(player);
        if (!this.craft.isEmpty()) {
            return; // the grid would not empty: nothing is filled over what is left in it
        }
        List<StorageNetwork.Link> from = this.routed();
        // one choice for all the cells together, as the client worked it out before asking (the r25 check of 2026-11-28:
        // each cell's first option there was some of made one chest of 4 oak and 60 birch planks, or no set at all)
        GridFill.Plan plan = GridFill.plan(cells, resource -> StorageNetwork.count(from, resource), max);
        List<ItemResource> chosen = plan.chosen();
        int sets = plan.sets();
        if (sets <= 0) {
            return; // no set for it all to be had (or nothing asked): nothing taken
        }
        Map<ItemResource, Integer> perSet = new java.util.LinkedHashMap<>();
        for (ItemResource pick : chosen) {
            if (!pick.isEmpty()) {
                perSet.merge(pick, 1, Integer::sum);
            }
        }
        ResourceHandler<ItemResource> grid = VanillaContainerWrapper.of(this.craft);
        this.placing = true;
        try (Transaction tx = Transaction.openRoot()) {
            for (Map.Entry<ItemResource, Integer> need : perSet.entrySet()) {
                int want = need.getValue() * sets;
                if (StorageNetwork.extract(from, need.getKey(), want, tx) != want) {
                    return;
                }
            }
            for (int i = 0; i < chosen.size(); i++) {
                if (!chosen.get(i).isEmpty() && grid.insert(i, chosen.get(i), sets, tx) != sets) {
                    return;
                }
            }
            tx.commit();
        } finally {
            this.placing = false;
            this.slotsChanged(this.craft);
            this.dirty = true;
            this.broadcastChanges();
        }
    }

    // ---- slots

    /** Works out what the grid makes, as vanilla's crafting table does, on the server. */
    @Override
    public void slotsChanged(Container container) {
        if (container != this.craft || this.placing || this.terminal == null || !(this.player instanceof ServerPlayer serverPlayer)
                || !(this.terminal.getLevel() instanceof ServerLevel level)) {
            return;
        }
        CraftingInput input = this.craft.asCraftInput();
        ItemStack made = ItemStack.EMPTY;
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        if (recipe.isPresent() && this.result.setRecipeUsed(serverPlayer, recipe.get())) {
            ItemStack assembled = recipe.get().value().assemble(input);
            if (assembled.isItemEnabled(level.enabledFeatures())) {
                made = assembled;
            }
        }
        this.result.setItem(0, made);
        this.setRemoteSlot(RESULT_SLOT, made);
        serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(this.containerId, this.incrementStateId(), RESULT_SLOT, made));
    }

    /**
     * Shift-click: the crafted result into the inventory, crafted again while there is more and room (the grid refilled
     * each time); a cell's items into the inventory; an inventory stack into the containers by the list's routing.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == RESULT_SLOT) {
            stack.getItem().onCraftedBy(stack, player);
            if (!this.moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, original);
        } else if (index < INVENTORY_START) {
            if (!this.moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (this.terminal == null || !this.terminal.powered()) {
                return ItemStack.EMPTY; // the client waits for the server's word
            }
            ItemStack left = this.store(stack);
            if (left.getCount() == stack.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.setByPlayer(left);
            return left.isEmpty() ? original : ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        if (index == RESULT_SLOT) {
            player.drop(stack, false, net.minecraft.util.Prediction.PREDICTED);
        }
        return original;
    }

    /**
     * Ctrl+Q on the result drops one craft, as Q does: vanilla's goes on while the result stays the same, and each craft,
     * refilled from the containers, would throw the network out onto the floor in a tick.
     */
    @Override
    public void clicked(int slotIndex, int button, net.minecraft.world.inventory.ContainerInput input, Player player) {
        if (slotIndex == RESULT_SLOT && input == net.minecraft.world.inventory.ContainerInput.THROW) {
            button = 0;
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack carried, Slot target) {
        return target.container != this.result && super.canTakeItemForPickAll(carried, target);
    }

    /** Closed: the grid's items back into the containers, what does not fit to the player. */
    @Override
    public void removed(Player player) {
        super.removed(player);
        if (this.terminal != null) {
            this.placing = true;
            if (this.terminal.powered()) {
                // A player leaving the game has been saved already, their Ender Chest with them: what went into it now
                // was lost (the 2026-10-29 review). Leaving, the grid goes into the world's containers only, the rest
                // to the player as ever.
                List<StorageNetwork.Link> links = this.routed();
                if (player.isRemoved() || player instanceof net.minecraft.server.level.ServerPlayer server && server.hasDisconnected()) {
                    links = links.stream().filter(link -> !link.member().ender()).toList();
                }
                for (int i = 0; i < GRID; i++) {
                    this.craft.setItem(i, this.store(this.craft.getItem(i), links));
                }
            }
            this.clearContainer(player, this.craft);
            this.placing = false;
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return this.terminal == null || Container.stillValidBlockEntity(this.terminal, player);
    }

    /** The grid's cells and result, for tests. */
    public CraftingContainer grid() {
        return this.craft;
    }

    public ItemStack result() {
        return this.result.getItem(0);
    }

    /** For tests: what the server would send now, and the containers it reaches. */
    public List<StorageNetwork.Member> members() {
        return this.scan.members();
    }

    /** For tests: the screen's number for the container of {@code key}, or -1. */
    public int idOf(long key) {
        return this.ids.getOrDefault(key, -1);
    }
}
