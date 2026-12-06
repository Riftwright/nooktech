package dev.nooktech.hopper;

import dev.nooktech.machine.CartContainers;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.Readout;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * An outlet's settings and its hand-over. Priority -5 to +5: an intake fills the outlets of the highest priority first,
 * passing over a full one, and those of one priority in turn. Its redstone mode, as a machine's: one stopped is passed
 * over (so a signal switches where the items go). It hands what reaches it into the block it faces, from that side; with
 * nothing there that takes items but open floor or something low to lie on - a Conveyor Belt - it sets it down there, as
 * Nookworks' Sorter throws onto open ground and its Item Warp Receiver drops what nothing below takes, until what it set
 * down lies piled there ({@link #MOST_LYING} stacks' worth), waiting then for that to be taken away - on a belt, piled
 * where the belt's run ends, which is where what it carries waits.
 * <p>
 * It keeps who set it down (Nookworks' DrawRights.Owned, filled in by Nookworks as for its own blocks), for an intake to
 * ask whether that player may take from it: a stranger's outlet joined from outside a claim to a line inside it gets
 * nothing from that line, as a stranger's pipe gets nothing from Nookworks' claimed pipes. What it hands into the block
 * before it is not asked, as a hopper or Nookworks' machines handing out below are not.
 * <p>
 * What it hands into is kept as found (a capability cache, as Nookworks' Sorter keeps its sides), so an intake asking
 * every beat whether it would take an item does not look the block up each time; it is looked up again when that block
 * changes.
 * <p>
 * An intake asks it every beat, and its line may run out to the edge of the loaded world: it reads the world round it
 * only while the chunks there are loaded ({@link #open}), as the line itself is read, never loading one.
 */
public class LongHopperOutletBlockEntity extends BlockEntity implements MenuProvider, Readout, DrawRights.Owned {
    public static final int MOST_PRIORITY = 5;
    /** Stacks' worth of items lying before it past which it sets no more down: a pile nobody takes away. */
    public static final int MOST_LYING = 4;
    /** Items lying before it past which it sets no more down, however few each is (sixteen odd things, one of each). */
    public static final int MOST_LYING_ITEMS = 16;
    /** Slots of what it fills looked at for room, at most: a bigger store is taken to have some. */
    private static final int ASKED_SLOTS = 54;
    /** Height under which what stands before it is something to lie on (a belt, a slab, a carpet), not a wall. */
    private static final double LOW = 0.5;
    /**
     * Blocks out each way that handing an item over reads round it: its redstone signal two (a solid block beside it
     * passes on what stands beside that), what it fills three (a chest tells the comparators beside it, and past a solid
     * block beside it). Their chunks must be loaded before it is asked anything.
     */
    private static final int READ_REACH = 3;
    /** Half an item's width (an item entity is a quarter of a block across). */
    private static final double ITEM_HALF = 0.125;
    /**
     * For each way it faces, the column of the block under the one before it that what it sets down there falls through,
     * across where it comes out ({@link #dropAcross}): a floor that stands nowhere in it (a fence post, a pane, a chain)
     * lets it fall past, out of sight.
     */
    private static final Map<Direction, VoxelShape> DROP_COLUMNS = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.values()) {
            double x = dropAcross(facing.getStepX());
            double z = dropAcross(facing.getStepZ());
            DROP_COLUMNS.put(facing, Shapes.box(x - ITEM_HALF, 0, z - ITEM_HALF, x + ITEM_HALF, 1, z + ITEM_HALF));
        }
    }

    private int priority;
    private RedstoneMode redstone = RedstoneMode.DEFAULT;
    /** What it hands into, as that block sees it from this side, kept as found; null until asked, or after it changed. */
    private @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> into;
    /** Who set it down; null for one set down before owners were kept, or by no player. */
    private @Nullable UUID owner;
    private final DrawRights drawRights = new DrawRights();

    public LongHopperOutletBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LONG_HOPPER_OUTLET.get(), pos, state);
    }

    public int priority() {
        return this.priority;
    }

    public void setPriority(int priority) {
        this.priority = Math.clamp(priority, -MOST_PRIORITY, MOST_PRIORITY);
        this.setChanged();
    }

    public RedstoneMode redstoneMode() {
        return this.redstone;
    }

    public void setRedstoneMode(RedstoneMode mode) {
        this.redstone = mode;
        this.setChanged();
    }

    /**
     * Whether its redstone mode lets items out now. On the server, only while the chunks round it are loaded
     * ({@link #surroundingsLoaded}): one at the edge of the loaded world is stopped for now and asked again at the next
     * beat. Reading its signal reads the blocks beside it, and a block read in a chunk not loaded loads it - for a tick,
     * and again at every beat of a line that reaches there.
     */
    public boolean open() {
        if (this.level == null || this.level instanceof ServerLevel server && !this.surroundingsLoaded(server)) {
            return false;
        }
        return this.redstone.allows(this.level.hasNeighborSignal(this.worldPosition));
    }

    /**
     * Whether its own chunk and every chunk within {@link #READ_REACH} blocks of it are loaded, so that handing an item
     * over - its signal read, what it fills telling its comparators - reads only loaded blocks.
     */
    private boolean surroundingsLoaded(ServerLevel level) {
        int west = SectionPos.blockToSectionCoord(this.worldPosition.getX() - READ_REACH);
        int east = SectionPos.blockToSectionCoord(this.worldPosition.getX() + READ_REACH);
        int north = SectionPos.blockToSectionCoord(this.worldPosition.getZ() - READ_REACH);
        int south = SectionPos.blockToSectionCoord(this.worldPosition.getZ() + READ_REACH);
        for (int x = west; x <= east; x++) {
            for (int z = north; z <= south; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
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
     * Whether its back (or the side it is fed from) is set against its line - a Long Hopper Pipe open on that side, or an intake's side or bottom - so
     * an intake's walk reaches it (HopperNetworks#walk).
     */
    public boolean joined() {
        if (this.level == null) {
            return false;
        }
        return LongHopperOutletBlock.lineOn(this.level, this.worldPosition, LongHopperOutletBlock.feedSide(this.getBlockState()));
    }

    /**
     * Where it stands, and what is the first thing to put right if anything is: set the wrong way round (its nozzle into
     * a pipe, or into an intake while on no line of its own), on no line, held by redstone, then what is before it - a
     * rail with no cart to fill only waited at.
     */
    public OutletStatus status(ServerLevel level) {
        BlockState ahead = this.ahead(level);
        boolean joined = this.joined();
        if (ahead.getBlock() instanceof LongHopperPipeBlock || !joined && ahead.getBlock() instanceof LongHopperIntakeBlock) {
            return OutletStatus.FACES_BACK;
        }
        if (!joined) {
            return OutletStatus.NOT_JOINED;
        }
        if (!this.open()) {
            return OutletStatus.STOPPED;
        }
        ResourceHandler<ItemResource> target = this.target(level);
        if (target != null && target.size() > 0 && ahead.getBlock() instanceof ConveyorBeltBlock && this.facing() == Direction.DOWN) {
            // a belt's top below it reads always empty, taking nothing while its run is backed up and nothing at all on a
            // slope: asked whether it would take one now (U2-2: it said it filled the belt, delivering nothing)
            if (takesOne(target)) {
                return OutletStatus.FILLS;
            }
            return ahead.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT ? OutletStatus.BELT_BACKED_UP : OutletStatus.NO_TARGET;
        }
        if (target != null && target.size() > 0) {
            return full(target) ? OutletStatus.FULL : OutletStatus.FILLS;
        }
        if (target == null && MachineIO.railBelow(level, this.worldPosition.relative(this.facing())) != null) {
            return OutletStatus.WAITS_FOR_CART;
        }
        if (target == null && this.setsDown(level)) {
            Collection<ItemEntity> before = this.lyingBefore(level);
            return piled(before, Map.of()) ? OutletStatus.CROWDED
                    : piled(this.lying(level, before), Map.of()) ? OutletStatus.BELT_BACKED_UP : OutletStatus.SETS_DOWN;
        }
        return OutletStatus.NO_TARGET;
    }

    /** What stands before its nozzle (air where that is not loaded). */
    private BlockState ahead(Level level) {
        BlockPos front = this.worldPosition.relative(this.facing());
        return level.isLoaded(front) ? level.getBlockState(front) : Blocks.AIR.defaultBlockState();
    }

    /** Whether {@code target} would take a cobblestone now: asked, and nothing kept. */
    private static boolean takesOne(ResourceHandler<ItemResource> target) {
        try (Transaction asking = Transaction.openRoot()) {
            return target.insert(ItemResource.of(Items.COBBLESTONE), 1, asking) > 0;
        }
    }

    /** Whether every slot of {@code target} (of the first {@link #ASKED_SLOTS}) is filled to what it holds. */
    private static boolean full(ResourceHandler<ItemResource> target) {
        if (target.size() > ASKED_SLOTS) {
            return false;
        }
        for (int i = 0; i < target.size(); i++) {
            ItemResource held = target.getResource(i);
            if (held.isEmpty() || target.getAmountAsLong(i) < target.getCapacityAsLong(i, held)) {
                return false;
            }
        }
        return true;
    }

    /**
     * What Jade shows of it (Nookworks' plugin reads it): its priority, then where what reaches it goes - what it fills,
     * or that it sets things down - or the first thing that keeps items from it, in Nookworks' tones.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(Component.translatable("gui.nooktech.outlet.priority_line", this.priority > 0 ? "+" + this.priority : String.valueOf(this.priority))
                .withColor(TecText.QUIET));
        if (this.level instanceof ServerLevel server) {
            OutletStatus status = this.status(server);
            lines.accept(status.line(fillsName(server, this.worldPosition, this.facing())).withColor(TecText.colour(status.tone)));
        }
    }

    /**
     * The name of what an outlet at {@code pos} facing {@code facing} fills, for its status line: the block before its
     * nozzle, or - with no block there that takes items - a cart or boat in that space or on the rail below it that
     * what it lets go would land on (r24 review, GM-09: it read "Fills: Rail", or Air, or Water). On either side.
     */
    public static Component fillsName(Level level, BlockPos pos, Direction facing) {
        BlockPos front = pos.relative(facing);
        if (!level.isLoaded(front)) {
            return Blocks.AIR.getName();
        }
        if (level.getCapability(Capabilities.Item.BLOCK, front, facing.getOpposite()) == null) {
            Entity holder = CartContainers.holderAt(level, front, facing.getOpposite());
            BlockPos rail = holder == null ? ConveyorBeltBlockEntity.railUnder(level, front) : null;
            if (rail != null) {
                holder = CartContainers.holderAt(level, rail, Direction.UP);
            }
            if (holder != null) {
                return holder.getName();
            }
        }
        return level.getBlockState(front).getBlock().getName();
    }

    /** The side it hands items out on. */
    public Direction facing() {
        return this.getBlockState().getValue(LongHopperOutletBlock.FACING);
    }

    /**
     * What it hands into, as that block sees it from this side; null with nothing there that takes items (or while that
     * is not loaded: it is not loaded for it). Kept as found, until NeoForge says it changed (a block entity set down or
     * taken away there, its chunk loaded or unloaded) or the block there changes ({@link #frontChanged}).
     */
    public @Nullable ResourceHandler<ItemResource> target(ServerLevel level) {
        if (this.isRemoved()) {
            return null; // its cache may be let go already (asking one let go throws): a screen still open on it reads nothing
        }
        Direction facing = this.facing();
        BlockPos front = this.worldPosition.relative(facing);
        if (this.into == null || !this.into.pos().equals(front)) {
            this.into = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, front, facing.getOpposite(), () -> !this.isRemoved(), () -> {});
        }
        ResourceHandler<ItemResource> block = this.into.getCapability();
        if (block != null) {
            return block;
        }
        // with no block there that takes items, a chest minecart or boat in that space, as a hopper fills one; or a cart
        // on the rail below that what it let go would land on (r24 review, CX-01: one a block lower was never filled)
        ResourceHandler<ItemResource> entity = CartContainers.at(level, front, facing.getOpposite());
        return entity != null ? entity : CartContainers.onRailBelow(level, front);
    }

    /**
     * The block before its nozzle changed (a chest beside the one it fills made it a double chest; a composter filled):
     * what it hands into is looked up anew, as NeoForge tells only of block entities coming and going.
     */
    void frontChanged() {
        this.into = null;
    }

    /**
     * Whether, with nothing before it that takes items, it sets them down there: open space with a floor under it to
     * lie on, or something low to lie on in it - a flat Conveyor Belt, a slab - that it does not point up into. Not into
     * mid-air, where what it set down would fall away out of its sight and pile up past counting below - nor over a
     * floor that stands nowhere under where it comes out (a fence post, a pane, a chain beside it), which it falls past.
     * Never onto a rail with no cart on it: what it hands on waits for the next cart, which it fills (as Nookworks'
     * machines since its f1227370, MachineIO#railAt). Nor while the entities there are not in (CartContainers#entitiesIn):
     * its line may run out 512 blocks from its intake, and what waited for its chunk all arrives once its blocks are
     * loaded, maybe before its entities - a chest boat there unseen, the pile already lying there uncounted, so each
     * arrival was set down on top; it waits as at a rail with no cart (the r25 check of 2026-11-28).
     */
    public boolean setsDown(Level level) {
        Direction facing = this.facing();
        BlockPos front = this.worldPosition.relative(facing);
        if (!level.isLoaded(front) || !CartContainers.entitiesIn(level, front) || MachineIO.railAt(level, front)) {
            return false;
        }
        BlockState ahead = level.getBlockState(front);
        VoxelShape shape = ahead.getCollisionShape(level, front);
        if (!shape.isEmpty()) {
            return facing != Direction.UP && (lyingTop(ahead, shape) <= LOW
                    || ahead.getBlock() instanceof ConveyorBeltBlock && ahead.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT);
        }
        BlockPos floor = front.below();
        if (!level.isLoaded(floor)) {
            return false;
        }
        VoxelShape under = level.getBlockState(floor).getCollisionShape(level, floor);
        return !under.isEmpty() && Shapes.joinIsNotEmpty(under, DROP_COLUMNS.get(facing), BooleanOp.AND);
    }

    /**
     * Whether what lies before it - set down by it, or anything else - is pile enough that it sets no more down:
     * {@link #MOST_LYING} stacks' worth, or {@link #MOST_LYING_ITEMS} lying things however small. Before it on a
     * Conveyor Belt, what lies at the end of the belt's run counts too ({@link #lying}).
     */
    public boolean crowded(Level level) {
        return this.crowded(level, Map.of());
    }

    /** {@link #crowded}, counting {@code coming} - on its way to it, to be set down - as lying there already. */
    private boolean crowded(Level level, Map<ItemResource, Integer> coming) {
        return piled(this.lying(level, this.lyingBefore(level)), coming);
    }

    /** What lies in the room before its nozzle ({@link #frontBox}). */
    private Collection<ItemEntity> lyingBefore(Level level) {
        return level.getEntitiesOfClass(ItemEntity.class, this.frontBox(), ItemEntity::isAlive);
    }

    /**
     * What lies where what it sets down piles up: {@code before} it, and - set down onto a Conveyor Belt - at the end of
     * that belt's run (ConveyorBeltBlockEntity#endPile), each counted once. A belt carries what is set on it off the belt
     * before the nozzle within a few ticks, and things lying on a belt do not stop one another, so what the run's end
     * does not take piles there, never before it: counting only before it, it set down everything its line carried, to
     * lie at the end of the run until it was gone.
     */
    private Collection<ItemEntity> lying(Level level, Collection<ItemEntity> before) {
        if (!(level instanceof ServerLevel server) || !(this.ahead(level).getBlock() instanceof ConveyorBeltBlock)) {
            return before;
        }
        Set<ItemEntity> all = Collections.newSetFromMap(new IdentityHashMap<>());
        all.addAll(before);
        all.addAll(ConveyorBeltBlockEntity.endPile(server, this.worldPosition.relative(this.facing())));
        return all;
    }

    /** Whether {@code lying} and {@code coming} together are pile enough that it sets no more down ({@link #crowded}). */
    private static boolean piled(Collection<ItemEntity> lying, Map<ItemResource, Integer> coming) {
        int things = lying.size();
        double stacks = 0;
        for (ItemEntity item : lying) {
            stacks += (double) item.getItem().getCount() / item.getItem().getMaxStackSize();
        }
        for (Map.Entry<ItemResource, Integer> on : coming.entrySet()) {
            int most = on.getKey().getMaxStackSize();
            stacks += (double) on.getValue() / most;
            things += (on.getValue() + most - 1) / most;
        }
        return things >= MOST_LYING_ITEMS || stacks >= MOST_LYING;
    }

    /**
     * The room before its nozzle where what it sets down lies: the block there, and the whole of the one under it - with
     * nothing in the way, what it sets down comes to rest on that floor's top however low it is (a carpet, a repeater, a
     * trapdoor shut). Only that block's top half was counted, and what lay on a carpet never was: it set down all its
     * line carried, to lie there until it was gone.
     */
    private AABB frontBox() {
        BlockPos front = this.worldPosition.relative(this.facing());
        return new AABB(front.getX(), front.getY() - 1, front.getZ(), front.getX() + 1, front.getY() + 1, front.getZ() + 1);
    }

    /**
     * How many of {@code stack} it would hand over now, asked only, once {@code coming} - what an intake has on its way
     * to it already, by item - had arrived: so a fast intake sends no more than there is room for, the rest waiting in
     * its buffer, not piling up in its pipes to be tried again and again where they arrive.
     */
    public int wouldTake(ServerLevel level, ItemStack stack, Map<ItemResource, Integer> coming) {
        if (!this.open()) {
            return 0;
        }
        ResourceHandler<ItemResource> target = this.target(level);
        if (target != null) {
            try (Transaction transaction = Transaction.openRoot()) { // never committed: asked only
                coming.forEach((item, amount) -> target.insert(item, amount, transaction));
                return target.insert(ItemResource.of(stack), stack.getCount(), transaction);
            }
        }
        return this.setsDown(level) && !this.crowded(level, coming) ? stack.getCount() : 0;
    }

    /** Hands {@code stack} over, or sets it down; returns what did not go. */
    public ItemStack handOver(ServerLevel level, ItemStack stack) {
        ResourceHandler<ItemResource> target = this.target(level);
        if (target == null) {
            if (!this.setsDown(level) || this.crowded(level)) {
                return stack;
            }
            this.setDown(level, stack);
            return ItemStack.EMPTY;
        }
        return ItemUtil.insertItemReturnRemaining(target, stack.copy(), false, null);
    }

    /**
     * How high what is set down on {@code state} lies: on a Conveyor Belt its belt, whatever stands on its rails (the
     * gearbox where a Motor drives it) - a sloped one's high end, from where it comes down onto the slope's line; on
     * anything else the top of its shape.
     */
    private static double lyingTop(BlockState state, VoxelShape shape) {
        return state.getBlock() instanceof ConveyorBeltBlock
                ? Math.max(ConveyorBeltBlock.topAt(state, 0), ConveyorBeltBlock.topAt(state, 1)) : shape.max(Direction.Axis.Y);
    }

    /**
     * Where across the block before its nozzle (0 to 1, along a way it steps {@code step}) what it sets down comes out:
     * a quarter of a block in from its nozzle, or under the nozzle's middle across it.
     */
    private static double dropAcross(int step) {
        return 0.5 - 0.25 * step;
    }

    /**
     * Sets {@code stack} down just past its nozzle, still - not thrown, as a dropper throws: on a belt it rides along,
     * on the floor it lies where it came out (pointing down, it drops from the nozzle).
     */
    private void setDown(ServerLevel level, ItemStack stack) {
        Direction facing = this.facing();
        BlockPos front = this.worldPosition.relative(facing);
        BlockState ahead = level.getBlockState(front);
        VoxelShape shape = ahead.getCollisionShape(level, front);
        double top = shape.isEmpty() ? 0 : lyingTop(ahead, shape);
        double x = front.getX() + dropAcross(facing.getStepX());
        double z = front.getZ() + dropAcross(facing.getStepZ());
        // an item's place is its bottom: out of the nozzle's middle, or on what is there if that stands higher
        double y = switch (facing) {
            case DOWN -> front.getY() + 0.625;
            case UP -> front.getY() + top;
            default -> front.getY() + Math.max(0.375, top);
        };
        level.addFreshEntity(new ItemEntity(level, x, y, z, stack.copy(), 0, 0, 0));
    }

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
        return new OutletMenu(containerId, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("priority", this.priority);
        this.redstone.save(output);
        output.storeNullable("owner", UUIDUtil.CODEC, this.owner);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.priority = Math.clamp(input.getIntOr("priority", 0), -MOST_PRIORITY, MOST_PRIORITY);
        this.redstone = RedstoneMode.load(input);
        this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }
}
