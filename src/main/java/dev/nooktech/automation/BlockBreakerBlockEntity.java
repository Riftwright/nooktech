package dev.nooktech.automation;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.storage.StorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * The Block Breaker (ブロック破壊機): breaks the block in front of it as its owner would with a netherite pickaxe - no
 * enchantment on it, no tool put in: it digs for power alone, as the Quarry does (DECISIONS) - taking as long as such a
 * pickaxe takes (stone in a quarter of a second, obsidian in eight), the block's cracks showing as it goes, and paying
 * the Quarry's price for it when it comes away: {@link QuarryBlockEntity#BASE_FE} and
 * {@link QuarryBlockEntity#FE_PER_HARDNESS} for each point of hardness (the server's machine time and energy settings on
 * both). What drops goes into its result slots and on into the container below, as the other machines' (MachineIO's
 * way: with none there it drops out) - or, pointing down, whose space below is the hole it digs, into the container on
 * top of it, or onto it. A container broken has what it held taken in too, as the Quarry takes it.
 * <p>
 * It works on a pulse or on and on, as its redstone mode says ({@link FrontMachineBlockEntity}). It never breaks what no
 * tool breaks (bedrock) nor a Storage Barrel too full to break by hand, takes no liquid, and asks its owner's claims of
 * the place in front (Nookworks' DrawRights) as the Quarry does: in another's claim it does nothing and says so.
 */
public class BlockBreakerBlockEntity extends FrontMachineBlockEntity implements dev.nookworks.carry.CarryAware {
    public static final int RESULTS = 9;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: a block of obsidian's price in a tick, so a store run down fills again at once. */
    public static final int MAX_INSERT = 2_000;
    /** The pickaxe it breaks as: what a block's drops and its time are worked out with. */
    private static final ItemStack PICKAXE = new ItemStack(Items.NETHERITE_PICKAXE);

    private final OutputBuffer output = new OutputBuffer(this.items, 0, RESULTS).heldWhile(this::holdsOutput);
    /** How far through breaking the block in front, 0 to 1. */
    private double progress;
    /** The block it is breaking, as it stood when it began: another there starts it over. Not saved (it starts over). */
    private @Nullable BlockState breaking;
    /** Its work this tick, as its screen shows it: the ticks the block in front takes, and its power a tick. */
    private int ticks;
    private int rate;
    /** The cracks it last showed on the block in front, 0..9, or -1 for none. */
    private int cracks = -1;

    public BlockBreakerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.BLOCK_BREAKER.get(), pos, state, RESULTS, CAPACITY, MAX_INSERT);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BLOCK_BREAKER;
    }

    /** Where it hands what it breaks: below, or, pointing down, on top. */
    public Direction outSide() {
        return this.front() == Direction.DOWN ? Direction.UP : Direction.DOWN;
    }

    /**
     * The ticks breaking {@code state} at {@code pos} takes it, as a player's netherite pickaxe would on the ground: the
     * pickaxe's speed on it over its hardness, a thirtieth of that a tick (a hundredth where the pickaxe is not the tool
     * for it), the server's machine time on it. Public for tests.
     */
    public static int ticksFor(Level level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness <= 0) {
            return 1;
        }
        boolean right = !state.requiresCorrectToolForDrops() || PICKAXE.isCorrectToolForDrops(state);
        double perTick = PICKAXE.getDestroySpeed(state) / hardness / (right ? 30.0 : 100.0);
        return Math.max(1, MachineTuning.time((int) Math.ceil(1.0 / perTick)));
    }

    /**
     * Whether it would ever break {@code state}: something that a tool breaks (no air, no liquid, no bedrock, nothing a
     * pack keeps from it: NotDug) - nor a
     * bubble column, water that is no liquid block: broken, its soul sand set it going again, and the Breaker paid for it
     * over and over (r21 review, T04-4).
     */
    public static boolean breakable(Level level, BlockPos pos, BlockState state) {
        return !state.isAir() && !(state.getBlock() instanceof LiquidBlock) && !state.is(net.minecraft.world.level.block.Blocks.BUBBLE_COLUMN)
                && state.getDestroySpeed(level, pos) >= 0 && !dev.nooktech.quarry.NotDug.leaves(state);
    }

    /**
     * Whether the block at {@code at} is a Nookworks Storage Barrel holding more than a hand may break, which Nookworks keeps
     * every machine from breaking too. Asked here, as DrawRights no longer says so since Nookworks 1.3: it asks as taking
     * from a block (Permission.mayTake), which such a barrel lets by.
     */
    private static boolean tooFullToBreak(Level level, BlockPos at) {
        return level.getBlockEntity(at) instanceof StorageBlockEntity barrel && barrel.tooFullToBreak();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlockBreakerBlockEntity breaker) {
        breaker.tick((ServerLevel) level, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        this.output.flush(level, pos, this.outSide());
        this.readSignal(level);
        BlockPos at = this.target();
        BlockState there = level.getBlockState(at);
        this.rate = 0;
        TecStatus status;
        if (this.output.blocked()) {
            status = this.tecOutputWaits();
        } else if (!breakable(level, at, there) || tooFullToBreak(level, at)) {
            this.spend();
            this.stop(level);
            // a barrel too full says so, with what puts it right: not as bedrock, which nothing breaks (U9-4)
            status = there.isAir() || there.getBlock() instanceof LiquidBlock ? TecStatus.NOTHING_TO_BREAK
                    : breakable(level, at, there) ? TecStatus.TOO_FULL_TO_BREAK : TecStatus.CANNOT_BREAK;
        } else if (!this.mayWork()) {
            this.stop(level);
            status = this.waiting();
        } else if (this.owner == null) {
            // no one's: it breaks nothing, as a Chunk Loader with none keeps nothing - asked for nobody, a claim let it
            // dig (r21 review, D10-2). One set down by a player, or a Block Placer, is theirs
            status = TecStatus.NO_OWNER;
        } else if (!this.drawRights().couldBreak(level, pos, at, this.owner)) {
            this.spend();
            this.stop(level);
            status = TecStatus.FRONT_PROTECTED;
        } else {
            if (this.breaking != there) {
                this.progress = 0;
                this.breaking = there;
            }
            this.ticks = ticksFor(level, at, there);
            // never more than it holds: before obsidian, on a server with energyUse at 10, it waited for ever for a price its
            // store could not have (the review of 2026-12-14)
            int cost = Math.min(CAPACITY, QuarryBlockEntity.costOf(there.getDestroySpeed(level, at), 0, 0));
            this.rate = (int) Math.ceil((double) cost / this.ticks);
            if (this.energyStored() < cost) {
                status = TecStatus.NO_POWER;
            } else {
                status = TecStatus.RUNNING;
                this.progress += 1.0 / this.ticks;
                if (this.progress >= 1.0 - 1e-9) {
                    this.addEnergy(-cost);
                    this.breakFront(level, at, there);
                    this.spend();
                    this.stop(level);
                    this.output.flush(level, pos, this.outSide());
                } else {
                    this.showCracks(level, at, (int) (this.progress * 10.0));
                }
                this.setChanged();
            }
        }
        this.setStatus(status);
        this.showLamp(level, pos);
    }

    /** No block being broken: its progress and its cracks gone. */
    private void stop(ServerLevel level) {
        this.progress = 0;
        this.breaking = null;
        this.showCracks(level, this.target(), -1);
    }

    /** Shows {@code stage} of cracks on the block at {@code at} (-1 for none), as a player's digging shows them. */
    private void showCracks(ServerLevel level, BlockPos at, int stage) {
        if (stage != this.cracks) {
            this.cracks = stage;
            level.destroyBlockProgress(this.crackId(), at, stage);
        }
    }

    /** The id its cracks are shown by: one of its own, as a player's is theirs. */
    private int crackId() {
        return -1 - Math.floorMod(this.worldPosition.hashCode(), 1 << 30);
    }

    /**
     * Breaks {@code state} at {@code at} as its owner would with the pickaxe, its drops taken in - and what came off with
     * it: a container's contents spilled as it went, and what broke beside it for want of it (a door's other half, a
     * bed's head, a torch or a ladder on it), as the Quarry takes them in (r21 review, T04-1: those lay where they fell).
     * A liquid it held (a waterlogged block) left standing, as a player's breaking leaves it.
     */
    private void breakFront(ServerLevel level, BlockPos at, BlockState state) {
        BlockEntity entity = level.getBlockEntity(at);
        List<ItemStack> got = new ArrayList<>(Block.getDrops(state, level, at, entity, Permission.actor(level, this.owner), PICKAXE));
        AABB round = new AABB(at).inflate(1.5);
        java.util.Set<ItemEntity> lying = new java.util.HashSet<>(level.getEntitiesOfClass(ItemEntity.class, round, ItemEntity::isAlive));
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, at, Block.getId(state)); // heard as a player's break is (r21 round 3, T3-1)
        level.removeBlock(at, false);
        // the block it broke counted to its owner, by the block (the quest book's box of dirt: dirt taken up)
        dev.nooktech.advancement.TecStats.credit(level, this.owner, dev.nooktech.advancement.TecStats.BROKEN_BY_MACHINE.get(), state.getBlock(), 1);
        for (ItemEntity fell : level.getEntitiesOfClass(ItemEntity.class, round, e -> e.isAlive() && !lying.contains(e))) {
            got.add(fell.getItem().copy());
            fell.discard();
        }
        // and what a Storage Barrel holds past the stacks it spills at once (r21 review, X03-1; StorageSpill#takePending)
        got.addAll(dev.nookworks.storage.StorageSpill.takePending(level, at));
        got.forEach(this.output::store);
    }

    @Override
    public int guiEnergyRate() {
        return this.rate;
    }

    @Override
    public int guiProgress() {
        return (int) Math.round(this.progress * this.ticks);
    }

    @Override
    public int guiProgressMax() {
        return this.ticks;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == this.outSide() ? this.output.slots() : new int[0];
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == this.outSide() && this.output.isResult(slot);
    }

    /**
     * Carried off (Nookworks' carried blocks: the Hand Truck, a rope): the cracks it showed on the block before it go, as
     * when it is broken; what it kept back goes with it, in its data. Its progress was never saved: set down, it starts on
     * whatever is before it then.
     */
    @Override
    public void beforeCarried(ServerLevel level) {
        this.stop(level);
    }

    /** Broken, it drops what it kept back for want of room, and the cracks it showed go. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel server) {
            this.output.drop(server, pos);
            this.showCracks(server, pos.relative(this.front()), -1);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.output.load(input);
    }
}
