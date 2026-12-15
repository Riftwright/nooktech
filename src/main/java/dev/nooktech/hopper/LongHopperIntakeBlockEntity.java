package dev.nooktech.hopper;

import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.machine.TecText;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.Readout;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * A Long Hopper's intake. Five buffer slots, filled from any side (a machine above handing down, a hopper, a sorter's
 * outlet beside it), drawn from the container above as a hopper draws, and from items lying above it. Every so often - a
 * hopper's beat, or faster by its speed gear (SpeedGear) - it sends from its buffer to an outlet on its line: the highest
 * priority that takes the item, those of one priority in turn, a full or stopped one passed over. What it sends goes
 * along the pipes unseen, so many ticks a pipe, and is handed over at the outlet; one that cannot be handed over waits
 * there, or goes on to another outlet that takes it. A pipe taken away drops what was passing through it; what was on
 * its way to an outlet taken off the line waits a while for it to come back ({@link #LOST_WAIT}) before it comes back to
 * the buffer. It sends an outlet no more than it has room for, counting what is on its way there already: what nothing
 * takes waits in its buffer, where a comparator reads it, not in its pipes.
 * <p>
 * Its line is walked when it is loaded and again only when something on it changes (HopperNetworks); each outlet's block
 * entity is kept as found, and each outlet keeps what it hands into (a capability cache), so choosing where to send asks
 * the world for nothing it already knows.
 * <p>
 * It keeps who set it down, as its outlets do (Nookworks' DrawRights.Owned), and sends nothing to an outlet whose owner
 * may not take from where it stands (DrawRights.mayMove, asked only once the outlet would take something, the answer
 * kept): a stranger's pipe and outlet joined from outside a claim to a line inside it get nothing, as a stranger's pipe
 * joined to Nookworks' claimed pipes gets nothing. Drawing from the container above and picking up what lies on it are
 * not asked, as a hopper's, Nookworks' Sorter's and its Magnet Chest's are not.
 */
public class LongHopperIntakeBlockEntity extends BlockEntity implements WorldlyContainer, MenuProvider, Readout, DrawRights.Owned {
    public static final int BUFFER = 5;
    /**
     * Items on their way at once past which it waits for some to arrive, over what its longest route holds at its
     * gear's pace ({@link #mostInTransit}): room for some waiting at an outlet that cannot take them yet.
     */
    static final int SPARE_IN_TRANSIT = 64;
    /** Items on their way at once at most, whatever a pack's gear: one slow along its pipes and quick to send waits here. */
    static final int MOST_IN_TRANSIT = 4096;
    /** Ticks between tries of something that could not be handed over at its outlet. */
    private static final int RETRY = 8;
    /**
     * Ticks what was on its way to an outlet taken off the line - turned away by the Wrench, broken to be set down again
     * - waits for it, with no other outlet taking it, before coming back to the buffer: the Wrench going round an
     * outlet's six ways, or an outlet broken and set down again, gave back everything on its way at the first click,
     * and what the buffer had no room for was spilled.
     */
    public static final int LOST_WAIT = 200;
    /** The height of its bowl's floor in its block: what lies on it is in its funnel. */
    private static final double BOWL_FLOOR = 11.5 / 16.0;
    private static final int[] SLOTS = {0, 1, 2, 3, 4};

    private final NonNullList<ItemStack> items = NonNullList.withSize(BUFFER, ItemStack.EMPTY);
    private final SimpleContainer gear = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return SpeedGear.of(stack) != null;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            LongHopperIntakeBlockEntity.this.gearChanged();
        }
    };
    private RedstoneMode redstone = RedstoneMode.DEFAULT;
    private final List<Transit> transits = new ArrayList<>();
    /**
     * What came back from the line with no room in its buffer: held, and taken into the buffer before anything above as
     * room frees. Set down in its bowl, it lay there while the block above kept the buffer fed, each freed place drawn
     * full before the funnel looked, and was gone in five minutes (U2-1). Saved; dropped with the block.
     */
    private final List<ItemStack> givenBack = new ArrayList<>();
    private List<HopperNetworks.Route> routes = List.of();
    /** Each route's outlet as last found, by the routes' order: null until found, or while its chunk is not loaded. */
    private @Nullable LongHopperOutletBlockEntity[] found = new LongHopperOutletBlockEntity[0];
    /** Outlets beside its line pointing their nozzles into it, as last walked: why it has none, when it has none. */
    private int facingBack;
    /** Whether it has walked its line since it was loaded. */
    private boolean walked;
    /** Times it has walked its line since it was loaded. */
    private int walks;
    /** When it walks its line again with nothing changed on it: its last walk stopped short, or found no outlet. */
    private long lookAgainAt = Long.MAX_VALUE;
    /** For each priority, whose turn it is next among its outlets. */
    private final Map<Integer, Integer> turn = new HashMap<>();
    /** What no outlet would take this tick: not offered again until the next. */
    private final List<ItemResource> refused = new ArrayList<>();
    /** What stands above it, as a pipe or hopper there sees it from below, kept as found. */
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> above;
    private int nextSlot;
    private int sendCooldown;
    private int drawCooldown;
    private int pickupCooldown;
    HopperStatus status = HopperStatus.IDLE;
    /** Who set it down; null for one set down before owners were kept, or by no player. */
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public LongHopperIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LONG_HOPPER_INTAKE.get(), pos, state);
    }

    public Container gearSlot() {
        return this.gear;
    }

    public SpeedGear speed() {
        return SpeedGear.orNone(this.gear.getItem(0));
    }

    /** Whether its redstone mode lets it take things in now (a Conveyor Belt over it asks before handing down, conveyor.BeltIntake). */
    public boolean takesIn() {
        return this.level != null && this.redstone.allows(this.level.hasNeighborSignal(this.worldPosition));
    }

    public RedstoneMode redstoneMode() {
        return this.redstone;
    }

    public void setRedstoneMode(RedstoneMode mode) {
        this.redstone = mode;
        this.setChanged();
    }

    public HopperStatus status() {
        return this.status;
    }

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public DrawRights drawRights() {
        return this.drawRights;
    }

    /**
     * Its screen's status line, in its tone's colour, for Jade (Nookworks' plugin reads it): whether it sends, and if not,
     * why - no outlet on its line, every outlet full - without being opened. Its buffer and gear Jade lists itself.
     */
    @Override
    public void readout(java.util.function.Consumer<Component> lines) {
        lines.accept(Component.translatable(this.status.translationKey(), this.outlets(), this.inTransit())
                .withColor(TecText.colour(this.status.tone)));
    }

    /** Outlets on its line, as last walked. */
    public int outlets() {
        return this.routes.size();
    }

    public int inTransit() {
        return this.transits.size();
    }

    /** How many items it holds come back from the line, waiting for room in its buffer. */
    public int givenBackCount() {
        return this.givenBack.stream().mapToInt(ItemStack::getCount).sum();
    }

    /** Times it has walked its line since it was loaded: a change elsewhere in the level does not make it walk again. */
    public int walks() {
        return this.walks;
    }

    /** The band round its waist follows the gear fitted. */
    private void gearChanged() {
        this.setChanged();
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        LongHopperIntakeBlock.Band band = bandOf(this.gear.getItem(0));
        BlockState state = this.getBlockState();
        if (state.hasProperty(LongHopperIntakeBlock.GEAR) && state.getValue(LongHopperIntakeBlock.GEAR) != band) {
            this.level.setBlock(this.worldPosition, state.setValue(LongHopperIntakeBlock.GEAR, band), Block.UPDATE_CLIENTS);
        }
    }

    /** The band for a gear: by its item's name, so a pack's own speed gear shows as the nearest of Nookworks' four. */
    static LongHopperIntakeBlock.Band bandOf(ItemStack gear) {
        if (gear.isEmpty()) {
            return LongHopperIntakeBlock.Band.NONE;
        }
        String id = gear.typeHolder().getRegisteredName();
        if (id.contains("velarium")) {
            return LongHopperIntakeBlock.Band.VELARIUM;
        }
        if (id.contains("netherite")) {
            return LongHopperIntakeBlock.Band.NETHERITE;
        }
        if (id.contains("diamond")) {
            return LongHopperIntakeBlock.Band.DIAMOND;
        }
        return LongHopperIntakeBlock.Band.GOLD;
    }

    /**
     * Holds it from drawing in, picking up and sending for {@code ticks}: made from a pipe by the Wrench on its way round
     * to an outlet, it took from the chest over it at once, and the next click handed that to the player
     * (LongHopperRoles#cycle).
     */
    void pause(int ticks) {
        this.drawCooldown = ticks;
        this.pickupCooldown = ticks;
        this.sendCooldown = ticks;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LongHopperIntakeBlockEntity intake) {
        ServerLevel server = (ServerLevel) level;
        intake.refused.clear();
        intake.refreshRoutes(server);
        intake.moveTransits(server);
        SpeedGear gear = intake.speed();
        if (!intake.redstone.allows(level.hasNeighborSignal(pos))) {
            intake.status = HopperStatus.REDSTONE;
            return;
        }
        intake.takeBackGiven();
        if (--intake.drawCooldown <= 0) {
            intake.drawCooldown = gear.interval();
            intake.drawFromAbove(server, pos, gear.batch());
        }
        if (--intake.pickupCooldown <= 0) {
            intake.pickupCooldown = Math.max(4, gear.interval());
            intake.pickUp(server, pos);
        }
        if (--intake.sendCooldown <= 0) {
            intake.sendCooldown = gear.interval();
            intake.send(server, gear);
        }
    }

    // ---- the line ----

    /**
     * Walks its line when it has none yet, when something on it changed, or - its last walk stopped at the edge of the
     * loaded world, or found no outlet - a second or two after; then settles what was on its way.
     */
    private void refreshRoutes(ServerLevel level) {
        boolean changed = HopperNetworks.stale(level, this.worldPosition);
        if (this.walked && !changed && level.getGameTime() < this.lookAgainAt) {
            return;
        }
        HopperNetworks.Walk walk = HopperNetworks.walk(level, this.worldPosition);
        HopperNetworks.walked(level, this.worldPosition, walk.places());
        this.walked = true;
        this.walks++;
        this.routes = walk.routes();
        this.found = new LongHopperOutletBlockEntity[this.routes.size()];
        this.facingBack = walk.facingBack();
        this.lookAgainAt = walk.cut() || this.routes.isEmpty() ? HopperNetworks.lookAgain(level.getGameTime(), this.worldPosition) : Long.MAX_VALUE;
        this.settle(level);
    }

    /**
     * What is on its way, after a walk: given its route's pipes again if it came from a save; dropped where a pipe of its
     * path is gone; sent on to another outlet if its own is no longer on the line, or else left to wait for it
     * ({@link #givenUp}) and given back to the buffer once it has waited {@link #LOST_WAIT} ticks - and for as long as
     * it takes while its outlet is out of the loaded world, until the line is found whole (a long line loaded from its
     * near end gave everything on it back, and what the buffer had no room for spilled).
     */
    private void settle(ServerLevel level) {
        Map<long[], @Nullable BlockPos> broken = new IdentityHashMap<>(); // each path asked once: the transits on a route share it
        boolean changed = false;
        for (Iterator<Transit> it = this.transits.iterator(); it.hasNext();) {
            Transit transit = it.next();
            HopperNetworks.Route route = this.routeTo(transit.outlet);
            if (transit.path == null && route != null) {
                transit.path = route.path();
            }
            BlockPos breach = transit.path == null ? null : brokenAt(level, transit.path, broken);
            if (breach != null && LongHopperRoles.of(level.getBlockState(breach)) != null) {
                // a pipe of its path made an outlet by the Wrench: nothing was broken, so nothing is spilled - it goes on
                // to another outlet that takes it, or back to the buffer (one made an intake its line passes through)
                if (!this.reroute(level, transit)) {
                    it.remove();
                    this.giveBack(level, transit.stack);
                }
                changed = true;
                continue;
            }
            if (breach != null) {
                Containers.dropItemStack(level, breach.getX(), breach.getY(), breach.getZ(), transit.stack);
                it.remove();
                changed = true;
                continue;
            }
            if (route != null) {
                transit.lostAt = Transit.ON_LINE;
            } else if (!this.reroute(level, transit) && this.givenUp(level, transit)) {
                it.remove();
                this.giveBack(level, transit.stack);
                changed = true;
            }
        }
        if (changed) {
            MachineBlockEntity.savePower(this);
        }
    }

    /**
     * The first place of {@code path} that is no longer a pipe or an intake its line passes through (where it is loaded),
     * or null; each path worked out once in {@code known}.
     */
    private static @Nullable BlockPos brokenAt(ServerLevel level, long[] path, Map<long[], @Nullable BlockPos> known) {
        if (known.containsKey(path)) {
            return known.get(path);
        }
        BlockPos breach = null;
        for (long at : path) {
            BlockPos pos = BlockPos.of(at);
            LevelChunk chunk = MachineIO.loadedChunk(level, pos);
            LongHopperRoles.Role role = chunk == null ? null : LongHopperRoles.of(chunk.getBlockState(pos));
            if (chunk != null && role != LongHopperRoles.Role.PIPE && role != LongHopperRoles.Role.INTAKE) {
                breach = pos;
                break;
            }
        }
        known.put(path, breach);
        return breach;
    }

    private HopperNetworks.@Nullable Route routeTo(BlockPos outlet) {
        for (HopperNetworks.Route route : this.routes) {
            if (route.outlet().equals(outlet)) {
                return route;
            }
        }
        return null;
    }

    /**
     * The outlet of route {@code index}, as found: looked up again only once that one is gone; none while its chunk is not
     * loaded. A chunk that falls out of the loaded world keeps its block entities a while, and one asked there - its
     * signal read, an item handed in - loaded the chunk for a tick at every beat.
     */
    private @Nullable LongHopperOutletBlockEntity outlet(ServerLevel level, int index) {
        LevelChunk chunk = MachineIO.loadedChunk(level, this.routes.get(index).outlet());
        if (chunk == null) {
            this.found[index] = null;
            return null;
        }
        LongHopperOutletBlockEntity outlet = this.found[index];
        if (outlet == null || outlet.isRemoved()) {
            BlockPos at = this.routes.get(index).outlet();
            outlet = chunk.getBlockEntity(at) instanceof LongHopperOutletBlockEntity there ? there : null;
            this.found[index] = outlet;
        }
        return outlet;
    }

    /**
     * The outlet at {@code at} if it is one of its line's, as found; none for one no longer on the line - turned away,
     * taken away and set down facing elsewhere - which what was on its way to it waits for instead of going into it.
     */
    private @Nullable LongHopperOutletBlockEntity outletAt(ServerLevel level, BlockPos at) {
        for (int i = 0; i < this.routes.size(); i++) {
            if (this.routes.get(i).outlet().equals(at)) {
                return this.outlet(level, i);
            }
        }
        return null;
    }

    /** Sends {@code transit} on to another outlet that takes it, from where it is; false with none. */
    private boolean reroute(ServerLevel level, Transit transit) {
        Choice choice = this.choose(level, transit.stack);
        if (choice == null) {
            return false;
        }
        transit.outlet = choice.route.outlet();
        transit.path = choice.route.path();
        transit.ticks = Math.max(transit.ticks, RETRY);
        transit.lostAt = Transit.ON_LINE;
        MachineBlockEntity.savePower(this);
        return true;
    }

    /**
     * Whether {@code transit}, its outlet off the line and no other taking it, has waited for it long enough to come
     * back: {@link #LOST_WAIT} ticks from when it was first found so. One whose outlet is out of the loaded world waits
     * for the line to be found whole, however long.
     */
    private boolean givenUp(ServerLevel level, Transit transit) {
        if (MachineIO.loadedChunk(level, transit.outlet) == null) {
            transit.lostAt = Transit.ON_LINE;
            return false;
        }
        long now = level.getGameTime();
        if (transit.lostAt == Transit.ON_LINE) {
            transit.lostAt = now;
        }
        return now - transit.lostAt >= LOST_WAIT;
    }

    /**
     * What comes back from the line goes back into the buffer; what it has no room for is held ({@link #givenBack}), to
     * go in before anything else as room frees.
     */
    private void giveBack(ServerLevel level, ItemStack stack) {
        ItemStack left = this.addToBuffer(stack);
        if (!left.isEmpty()) {
            this.givenBack.add(left);
            this.setChanged();
        }
    }

    /** What it holds come back from the line, into its buffer as far as it has room: before anything is drawn or picked up. */
    private void takeBackGiven() {
        for (java.util.Iterator<ItemStack> it = this.givenBack.iterator(); it.hasNext(); ) {
            if (this.addToBuffer(it.next()).isEmpty()) {
                it.remove();
            }
        }
    }

    /**
     * Counts down what is on its way and hands over what arrived. Only an arrival marks it to be saved, and then without
     * telling comparators (Nookworks' savePower): the buffer they read is as it was. Telling them each tick anything was
     * on its way sent a neighbour update round it every tick.
     */
    private void moveTransits(ServerLevel level) {
        List<Transit> arrived = null;
        for (Transit transit : this.transits) {
            if (--transit.ticks <= 0) {
                if (arrived == null) {
                    arrived = new ArrayList<>();
                }
                arrived.add(transit);
            }
        }
        if (arrived == null) {
            return;
        }
        for (Transit transit : arrived) {
            this.deliver(level, transit);
        }
        MachineBlockEntity.savePower(this);
    }

    /** The pipes a delivery comes through for the quest book's "the far box": 32. */
    private static final int FAR_PIPES = 32;

    /**
     * Hands {@code transit} over at its outlet; what is left waits there, or goes on to another that takes it. One whose
     * outlet is off the line waits for it, and comes back to the buffer once it has waited its while ({@link #givenUp}).
     */
    private void deliver(ServerLevel level, Transit transit) {
        ItemStack left = transit.stack;
        LongHopperOutletBlockEntity outlet = this.outletAt(level, transit.outlet);
        if (outlet != null && outlet.open() && DrawRights.mayMove(level, this.worldPosition, this, transit.outlet, outlet)) {
            left = outlet.handOver(level, transit.stack);
            int handed = transit.stack.getCount() - left.getCount();
            if (handed > 0) {
                // what its outlet put in counted to the outlet's owner; brought FAR_PIPES pipes or more, the quest book's
                dev.nooktech.advancement.TecStats.credit(level, outlet.owner(), dev.nooktech.advancement.TecStats.LONG_HOPPER_DELIVERED, handed);
                HopperNetworks.Route route = this.routeTo(transit.outlet);
                int pipes = transit.path != null ? transit.path.length : route != null ? route.pipes() : 0;
                if (pipes >= FAR_PIPES) {
                    dev.nooktech.advancement.TecTriggers.didOwner(level, outlet.owner(), dev.nooktech.advancement.TecTriggers.HOPPER_FAR);
                }
            }
        }
        if (left.isEmpty()) {
            this.transits.remove(transit);
            return;
        }
        transit.stack = left;
        Choice choice = this.choose(level, left);
        if (choice != null && !choice.route.outlet().equals(transit.outlet)) {
            transit.outlet = choice.route.outlet();
            transit.path = choice.route.path();
            transit.ticks = Math.max(1, choice.route.pipes() * this.speed().pipeTicks());
            transit.lostAt = Transit.ON_LINE;
        } else if (this.routeTo(transit.outlet) == null && this.givenUp(level, transit)) {
            this.transits.remove(transit);
            this.giveBack(level, left);
        } else {
            transit.ticks = RETRY;
        }
    }

    // ---- taking in ----

    private void drawFromAbove(ServerLevel level, BlockPos pos, int most) {
        if (level.getBlockEntity(pos.above()) instanceof CrafterBlockEntity) {
            // a crafter's grid is its recipe, not a store: one over the intake, facing down, crafts into it; drawn from,
            // it was left nothing to craft with (as Nookworks' sorter, its 644723aa; the user, 2026-11-25)
            return;
        }
        if (this.above == null) {
            this.above = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, pos.above(), Direction.DOWN, () -> !this.isRemoved(), () -> {});
        }
        ResourceHandler<ItemResource> handler = this.above.getCapability();
        if (handler == null) {
            return;
        }
        for (int index = 0; index < handler.size(); index++) {
            ItemResource resource = handler.getResource(index);
            if (resource.isEmpty()) {
                continue;
            }
            int room = Math.min(most, this.roomFor(resource.toStack(1)));
            if (room <= 0) {
                continue;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int taken = handler.extract(resource, room, transaction);
                if (taken > 0) {
                    transaction.commit();
                    this.addToBuffer(resource.toStack(taken));
                    return;
                }
            }
        }
    }

    /**
     * Picks up items lying in its bowl and the block above it, as a hopper does - over its own funnel only, gear or none
     * (the user, 2026-11-25: 「ホッパーと同じで、真上だけでいいよ。マグネットチェストの存在意義なくなるじゃん」; a gear's
     * wider reach before had items turn up in it from round about). Under a belt whose floor is closed - a Sorting or
     * Splitter Tunnel, which hands nothing down - only what lies in its bowl: what rides through the tunnel is the
     * tunnel's to sort (the self-check of 2026-11-28: every few ticks it took all that rode through). What a plain belt
     * over it carries it takes, as before.
     */
    private void pickUp(ServerLevel level, BlockPos pos) {
        double top = dev.nooktech.conveyor.ConveyorBeltBlockEntity.closedFloor(level, pos.above()) ? 1.0 : 2.0;
        AABB box = new AABB(pos.getX(), pos.getY() + BOWL_FLOOR, pos.getZ(), pos.getX() + 1, pos.getY() + top, pos.getZ() + 1);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive)) {
            ItemStack stack = entity.getItem();
            ItemStack left = this.addToBuffer(stack.copy());
            if (left.getCount() == stack.getCount()) {
                continue;
            }
            if (left.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(left);
            }
        }
    }

    /** How many of {@code stack}'s item the buffer has room for. */
    private int roomFor(ItemStack stack) {
        int room = 0;
        for (ItemStack held : this.items) {
            if (held.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameComponents(held, stack)) {
                room += held.getMaxStackSize() - held.getCount();
            }
        }
        return room;
    }

    /** Puts {@code stack} into the buffer, topping up stacks first; returns what did not fit. */
    ItemStack addToBuffer(ItemStack stack) {
        int before = stack.getCount();
        for (int i = 0; i < BUFFER && !stack.isEmpty(); i++) {
            ItemStack held = this.items.get(i);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack)) {
                int move = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < BUFFER && !stack.isEmpty(); i++) {
            if (this.items.get(i).isEmpty()) {
                this.items.set(i, stack.split(stack.getMaxStackSize()));
            }
        }
        if (stack.getCount() != before) {
            this.setChanged();
        }
        return stack;
    }

    // ---- sending ----

    private record Choice(HopperNetworks.Route route, int amount) {}

    /** An open outlet of its line and its priority, as one choice is made. */
    private record Open(HopperNetworks.Route route, LongHopperOutletBlockEntity outlet, int priority) {}

    /**
     * Items on their way at once past which it waits for some to arrive: what its longest route holds when it sends at
     * its gear's pace - one sent each beat, each that many beats along it - and {@link #SPARE_IN_TRANSIT} more. (A fixed
     * 128 held any line longer than that below its gear's pace: a 512-pipe line ran at a quarter of a hopper's.)
     */
    int mostInTransit(SpeedGear gear) {
        int longest = this.routes.isEmpty() ? 0 : this.routes.getLast().pipes();
        return (int) Math.min(MOST_IN_TRANSIT, (long) longest * gear.pipeTicks() / gear.interval() + SPARE_IN_TRANSIT);
    }

    private void send(ServerLevel level, SpeedGear gear) {
        if (this.routes.isEmpty()) {
            this.status = this.facingBack > 0 ? HopperStatus.OUTLET_FACES_BACK : HopperStatus.NO_OUTLET;
            return;
        }
        if (this.transits.size() >= this.mostInTransit(gear)) {
            this.status = HopperStatus.JAMMED;
            return;
        }
        boolean anything = false;
        for (int k = 0; k < BUFFER; k++) {
            int slot = (this.nextSlot + k) % BUFFER;
            ItemStack held = this.items.get(slot);
            if (held.isEmpty()) {
                continue;
            }
            anything = true;
            Choice choice = this.choose(level, held.copyWithCount(Math.min(gear.batch(), held.getCount())));
            if (choice == null) {
                continue;
            }
            ItemStack sent = held.split(choice.amount);
            this.nextSlot = (slot + 1) % BUFFER;
            int ticks = choice.route.pipes() * gear.pipeTicks();
            Transit transit = new Transit(sent, choice.route.outlet(), choice.route.path(), ticks);
            this.transits.add(transit);
            if (ticks <= 0) {
                this.deliver(level, transit);
            }
            this.setChanged();
            this.status = HopperStatus.RUNNING;
            return;
        }
        // an empty buffer with things still on their way is still sending: under a machine handing down one thing at a
        // time, its line (and Jade) flickered between "Sending" and "Nothing to send" at every beat
        this.status = anything ? HopperStatus.FULL : this.transits.isEmpty() ? HopperStatus.IDLE : HopperStatus.RUNNING;
    }

    /**
     * Where {@code offer} goes: the highest priority among the outlets that would take some of it now - counting what is
     * on its way to each already - open ones only, whose owner may take from here (claims); of that priority, the next in
     * turn. Null when none takes it, and then not asked again this tick for that item. Its outlets are as found and each
     * keeps what it hands into, and only the priorities down to the first with a taker are asked.
     */
    private @Nullable Choice choose(ServerLevel level, ItemStack offer) {
        ItemResource resource = ItemResource.of(offer);
        if (this.refused.contains(resource)) {
            return null;
        }
        // the open outlets of its line, highest priority first; of one priority in the line's order, nearest first
        List<Open> open = new ArrayList<>(this.routes.size());
        for (int i = 0; i < this.routes.size(); i++) {
            LongHopperOutletBlockEntity outlet = this.outlet(level, i);
            if (outlet != null && outlet.open()) {
                open.add(new Open(this.routes.get(i), outlet, outlet.priority()));
            }
        }
        open.sort(Comparator.comparingInt(candidate -> -candidate.priority()));
        Map<BlockPos, Map<ItemResource, Integer>> coming = open.isEmpty() ? Map.of() : this.coming();
        int from = 0;
        while (from < open.size()) {
            int priority = open.get(from).priority();
            List<Choice> takers = new ArrayList<>();
            int to = from;
            for (; to < open.size() && open.get(to).priority() == priority; to++) {
                Open candidate = open.get(to);
                BlockPos at = candidate.route().outlet();
                int takes = candidate.outlet().wouldTake(level, offer, coming.getOrDefault(at, Map.of()));
                if (takes > 0 && DrawRights.mayMove(level, this.worldPosition, this, at, candidate.outlet())) {
                    takers.add(new Choice(candidate.route(), takes));
                }
            }
            if (!takers.isEmpty()) {
                int next = Math.floorMod(this.turn.getOrDefault(priority, 0), takers.size());
                this.turn.put(priority, next + 1);
                return takers.get(next);
            }
            from = to;
        }
        this.refused.add(resource);
        return null;
    }

    /**
     * The containers its line's outlets fill, in the order a Large Quarry beside it fills them straight, bypassing its
     * buffer and its gear's pace (the user, 2026-12-03, of a Velarium-geared intake's stack a tick against the quarry's
     * hundreds of thousands of items a second: 「1で直していいよ」): its open outlets, highest priority first, of one
     * priority nearest first, each one's container - an outlet that would set things down on the floor or a belt is passed,
     * as the quarry never drops anything - and only those whose owner may take from here (claims), as it sends. Empty while
     * its redstone mode holds it; null with no outlet on its line that fills a container, when the quarry fills its buffer
     * as anything else's.
     */
    public @Nullable List<ResourceHandler<ItemResource>> straightTargets(ServerLevel level) {
        this.refreshRoutes(level);
        if (!this.redstone.allows(level.hasNeighborSignal(this.worldPosition))) {
            return List.of();
        }
        List<Open> open = new ArrayList<>(this.routes.size());
        for (int i = 0; i < this.routes.size(); i++) {
            LongHopperOutletBlockEntity outlet = this.outlet(level, i);
            if (outlet != null && outlet.open()) {
                open.add(new Open(this.routes.get(i), outlet, outlet.priority()));
            }
        }
        open.sort(Comparator.comparingInt(candidate -> -candidate.priority()));
        List<ResourceHandler<ItemResource>> targets = new ArrayList<>(open.size());
        boolean any = false;
        for (Open candidate : open) {
            ResourceHandler<ItemResource> target = candidate.outlet().target(level);
            if (target == null) {
                continue;
            }
            any = true;
            if (DrawRights.mayMove(level, this.worldPosition, this, candidate.route().outlet(), candidate.outlet())) {
                targets.add(target);
            }
        }
        if (!any) {
            return null;
        }
        if (!targets.isEmpty()) {
            this.status = HopperStatus.RUNNING;
        }
        return targets;
    }

    /** What is on its way to each outlet now, by item. */
    private Map<BlockPos, Map<ItemResource, Integer>> coming() {
        Map<BlockPos, Map<ItemResource, Integer>> coming = new HashMap<>();
        for (Transit transit : this.transits) {
            coming.computeIfAbsent(transit.outlet, at -> new HashMap<>()).merge(ItemResource.of(transit.stack), transit.stack.getCount(), Integer::sum);
        }
        return coming;
    }

    /**
     * Everything it holds - its buffer, its gear, what it has on its way along its line and what came back - taken out of it, for the
     * Wrench to give to the player who makes it a pipe or an outlet (LongHopperRoles): nothing is dropped or lost.
     */
    public List<ItemStack> takeEverything() {
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 0; i < BUFFER; i++) {
            if (!this.items.get(i).isEmpty()) {
                taken.add(this.items.get(i));
                this.items.set(i, ItemStack.EMPTY);
            }
        }
        ItemStack gear = this.gear.removeItemNoUpdate(0);
        if (!gear.isEmpty()) {
            taken.add(gear);
        }
        for (Transit transit : this.transits) {
            taken.add(transit.stack);
        }
        this.transits.clear();
        taken.addAll(this.givenBack); // come back along its line with no room for it
        this.givenBack.clear();
        this.setChanged();
        return taken;
    }

    // ---- as a container: in from any side, never out ----

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return true;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int getContainerSize() {
        return BUFFER;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack taken = ContainerHelper.removeItem(this.items, slot, count);
        if (!taken.isEmpty()) {
            this.setChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        this.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
    }

    /** Taken away, or its chunk unloaded: its walk is let go (one loaded again walks anew). */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level != null && !this.level.isClientSide()) {
            HopperNetworks.forget(this.level, this.worldPosition);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            Containers.dropContents(this.level, pos, this.gear);
            for (Transit transit : this.transits) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), transit.stack);
            }
            this.transits.clear();
            for (ItemStack stack : this.givenBack) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            this.givenBack.clear();
        }
    }

    // ---- screen and saving ----

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    /**
     * Its place, for the client's menu, whichever way the screen is opened: a spectator's click opens it with no writer of
     * its own, and the client, reading a place that was never sent, was disconnected (r21 review, T01-1, X05-1).
     */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(this.worldPosition);
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new IntakeMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.store("gear", ItemStack.OPTIONAL_CODEC, this.gear.getItem(0));
        if (!this.transits.isEmpty()) {
            output.store("transits", Transit.CODEC.listOf(), List.copyOf(this.transits));
        }
        if (!this.givenBack.isEmpty()) {
            output.store("given_back", ItemStack.CODEC.listOf(), List.copyOf(this.givenBack));
        }
        this.redstone.save(output);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);
        this.gear.setItem(0, input.read("gear", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        this.transits.clear();
        this.transits.addAll(input.read("transits", Transit.CODEC.listOf()).orElse(List.of()));
        this.givenBack.clear();
        input.read("given_back", ItemStack.CODEC.listOf()).orElse(List.of()).forEach(stack -> this.givenBack.add(stack.copy()));
        this.redstone = RedstoneMode.load(input);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        this.walked = false;
    }
}
