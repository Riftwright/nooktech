package dev.nooktech.automation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.shaft.GearboxPlacing;
import dev.nookworks.NookworksConfig;
import dev.nookworks.drive.Belts;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Block Placer (ブロック設置機): sets the blocks in its nine slots (from the first that holds one) into the space in
 * front of it, as its owner would set them by hand: through the game's own placing (BlockItem#place) by Nookworks'
 * stand-in for its owner (Permission.actor), looking out of its front - so a log lies along its line, stairs and a
 * furnace face back at it, a sapling wants its soil, a torch or a sign goes up on the placer's own face as on a block
 * clicked, a block entity set down (another machine) is its owner's - and only where its owner may place (their claims
 * and spawn protection asked as a hand's placing asks them). A space taken by something that is not to be replaced
 * (anything but air, a liquid, grass and the like) it leaves alone.
 * <p>
 * A block that cannot stand there it keeps, and tries again a beat later, not every tick; a space its owner may not
 * place in it asks about again only every {@link #PROTECTED_RECHECK} ticks, or as soon as that space (or which space,
 * turned by a wrench) or its owner changes: the asking sets a block in the world and puts it back, and posts the place
 * event claim mods answer.
 * <p>
 * A block takes {@link #FE_PER_BLOCK} FE (the server's energy setting on it); on and on it sets one every
 * {@link #INTERVAL} ticks, or one a pulse ({@link FrontMachineBlockEntity}). Its slots take blocks from automation on
 * any side and give nothing out.
 */
public class BlockPlacerBlockEntity extends FrontMachineBlockEntity {
    public static final int SLOTS = 9;
    public static final int FE_PER_BLOCK = 20;
    public static final int CAPACITY = 2_000;
    public static final int MAX_INSERT = 200;
    /** Ticks between blocks set while it works on and on: a hopper's beat, five a second at most. */
    public static final int INTERVAL = 4;
    /** The block event that tells the players near it a block was set: its ram's stroke ({@link #rammedAt}). */
    public static final int RAM_EVENT = 1;
    /** Ticks a space its owner may not place in is taken as still not theirs, unless it or its owner changes first. */
    public static final int PROTECTED_RECHECK = 40;
    private static final int[] ALL = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    /**
     * How a placing refused after it was made is taken back: as quietly as it was made (its blocks were set with nothing
     * told while their snapshots were kept), clients told, no neighbour or shape updates, and no block entity's last words.
     * A block taken back with them let fall what its item put in it - a chest's contents - while its item stayed in the
     * slot, every try (the placing audit, 2026-12-10: a claim mod refusing the placing but not Nookworks' question before
     * it, five diamonds each try); a two-block thing's other half taken back first broke the first half by its shape
     * update, with the same fall.
     */
    public static final int UNDO = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    /** Ticks until it may set the next block. */
    private int cooldown;
    /** When it last set a block, on a client near it (that client's own clock); not saved. */
    private long rammedAt = Long.MIN_VALUE / 2;
    /**
     * The space in front, where it was and as it stood, and the owner, when the owner was last found not to be allowed to
     * place there, and the game time until which that answer holds; not saved (loaded, it asks again). Where it was, for
     * Nookworks' Wrench turns the placer to another front, which the same block (air) may well stand in.
     */
    private @Nullable BlockPos protectedAt;
    private @Nullable BlockState protectedFront;
    private @Nullable UUID protectedOwner;
    private long protectedUntil = Long.MIN_VALUE;
    /**
     * The space in front and what it would set there when a drive belt last took a placing of it back, and the game time
     * until which that answer holds; not saved. A belt in the way of the block in front is asked of Nookworks before
     * placing (Belts#keepsOut, which lets a belt whose own leave there has lapsed give way as a hand's placing does), so a
     * try it would refuse plays no place sound (the sound check of 2026-11-14, B7; the self-review of 2026-11-15: asked
     * by Nookworks' older check, a lapsed belt kept its claim's owner's Placer out for good). A block of two, a door or a
     * bed, is told only by placing it - its other half in a belt's way - and that refusal held for
     * {@link #PROTECTED_RECHECK} ticks, a place sound every two seconds at most, not every try.
     */
    private @Nullable BlockPos beltAt;
    private @Nullable BlockState beltBlock;
    private long beltUntil = Long.MIN_VALUE;
    /** How many times it has tried to set a block since it was loaded; not saved (for the GameTests). */
    private int attempts;
    /** The slot it last set from, or found none of its could stand from (its screen frames it); -1 before; not saved. */
    private int next = -1;

    public BlockPlacerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.BLOCK_PLACER.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BLOCK_PLACER;
    }

    /**
     * What its slots take: anything that sets a block down (blocks, and seeds, which are blocks in hand) but a bucket of
     * powder snow, which gives its bucket back only to a hand: set down here, the bucket was lost (r21 review, T04-2). A
     * Packed Storage Barrel is one: set down packed (dev.nooktech.packing.PackedBarrelBlock).
     */
    public static boolean takes(ItemStack stack) {
        return stack.getItem() instanceof BlockItem && !(stack.getItem() instanceof net.minecraft.world.item.SolidBucketItem);
    }

    /**
     * A block's power, the server's energy setting on it: Nookworks' energy use alone, as the Block Breaker's and the
     * Quarry's - it sets a block on a beat of its own, which the work time setting does not lengthen (r21 review, D10-6).
     */
    public static int cost() {
        return (int) Math.ceil(FE_PER_BLOCK * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY));
    }

    /** The slot it sets from next: the first holding something; -1 for none. */
    public int nextSlot() {
        for (int i = 0; i < SLOTS; i++) {
            if (takes(this.items.get(i))) {
                return i;
            }
        }
        return -1;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlockPlacerBlockEntity placer) {
        placer.tick((ServerLevel) level, pos);
    }

    private void tick(ServerLevel level, BlockPos pos) {
        this.readSignal(level);
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        int slot = this.nextSlot();
        BlockPos at = this.target();
        TecStatus status;
        if (slot < 0) {
            this.spend();
            status = TecStatus.NOTHING_TO_PLACE;
        } else if (!this.mayWork()) {
            status = this.waiting();
        } else if (!level.getBlockState(at).canBeReplaced()) {
            this.spend();
            status = TecStatus.FRONT_TAKEN;
        } else if (this.cooldown > 0) {
            status = this.tecStatus;
        } else if (this.energyStored() < cost()) {
            status = TecStatus.NO_POWER;
        } else {
            status = this.place(level, slot);
            this.spend();
        }
        this.setStatus(status);
        this.showLamp(level, pos);
    }

    /**
     * Sets one block in front, as its owner looking out of its front would, from the first slot whose block can stand
     * there: running, or why it could not (its owner may not place there, or no block of its can stand there). A slot
     * whose block cannot (a sapling before stone, a torch in the air) is passed over for the next - it stopped the whole
     * Placer, the other slots full (the user, 2026-11-06, D11-5). Whether a block can stand there is judged first
     * ({@link #placement}), as the game's own placing judges it, so that a block that cannot never asks its owner's claims.
     */
    private TecStatus place(ServerLevel level, int first) {
        this.attempts++;
        Direction front = this.front();
        BlockPos at = this.target();
        BlockState there = level.getBlockState(at);
        if (level.getGameTime() < this.protectedUntil && at.equals(this.protectedAt) && there == this.protectedFront
                && Objects.equals(this.owner, this.protectedOwner)) {
            return TecStatus.FRONT_PROTECTED;
        }
        FakePlayer actor = Permission.actor(level, this.owner);
        Vec3 centre = Vec3.atCenterOf(this.worldPosition);
        actor.setPos(centre.x, centre.y - actor.getEyeHeight(), centre.z);
        actor.setYRot(front.getAxis().isHorizontal() ? front.toYRot() : 0.0F);
        actor.setXRot(front == Direction.UP ? -90.0F : front == Direction.DOWN ? 90.0F : 0.0F);
        actor.setYHeadRot(actor.getYRot());
        BlockHitResult hit = new BlockHitResult(centre.relative(front, 0.5), front, this.worldPosition, false);
        int slot = -1;
        ItemStack stack = ItemStack.EMPTY;
        BlockItem item = null;
        ItemStack one = ItemStack.EMPTY;
        BlockPlaceContext context = null;
        BlockState placing = null;
        for (int i = first; i < SLOTS && slot < 0; i++) {
            ItemStack held = this.items.get(i);
            if (!takes(held)) {
                continue;
            }
            ItemStack trying = held.copyWithCount(1);
            BlockPlaceContext asked = new BlockPlaceContext(level, actor, InteractionHand.MAIN_HAND, trying, hit);
            BlockState stands = placement((BlockItem) held.getItem(), asked, level, at);
            if (stands != null && asked.canPlace() && level.isUnobstructed(stands, at, CollisionContext.placementContext(actor))) {
                slot = i;
                stack = held;
                item = (BlockItem) held.getItem();
                one = trying;
                context = asked;
                placing = stands;
            }
        }
        if (slot < 0) {
            this.next = first;
            this.cooldown = INTERVAL;
            return TecStatus.CANNOT_PLACE;
        }
        this.next = slot;
        if (level.getGameTime() < this.beltUntil && at.equals(this.beltAt) && placing == this.beltBlock || Belts.keepsOut(level, at, placing, actor)) {
            // a belt would take it back, or took it back a moment ago (#beltAt): not tried
            this.cooldown = INTERVAL;
            return TecStatus.BELT_IN_WAY;
        }
        if (!Permission.mayPlace(level, at, front.getOpposite(), actor, placing)) {
            this.protectedAt = at;
            this.protectedFront = there;
            this.protectedOwner = this.owner;
            this.protectedUntil = level.getGameTime() + PROTECTED_RECHECK;
            return TecStatus.FRONT_PROTECTED;
        }
        actor.setItemInHand(InteractionHand.MAIN_HAND, one);
        InteractionResult result;
        // placed as NeoForge places a hand's block: every block it sets kept back, then the place event posted for them all
        // with the owner as the one placing - claims asked of a bed's head and a door's top too, not only the block in
        // front; Nookworks' bookkeeping told (whose a block is, a log set down not felled as a tree) - and undone if refused
        // (r21 review, T04-3, D10-1, D10-5: placed past the event, those were skipped)
        boolean refused;
        boolean beltRefused = false;
        List<BlockSnapshot> snapshots;
        level.captureBlockSnapshots = true;
        try {
            try {
                result = item.place(context);
            } finally {
                level.captureBlockSnapshots = false;
            }
            snapshots = new ArrayList<>(level.capturedBlockSnapshots);
            level.capturedBlockSnapshots.clear();
            // the event posted with the block still in hand, as NeoForge's own placing posts it: Nookworks' listeners
            // read it there (a Lodestone's anvil name, a campfire set down lit) and found an empty hand (U10-1)
            actor.setItemInHand(InteractionHand.MAIN_HAND, stack.copyWithCount(1));
            refused = result.consumesAction() && (snapshots.size() > 1 ? EventHooks.onMultiBlockPlace(actor, snapshots, front.getOpposite())
                    : snapshots.size() == 1 && EventHooks.onBlockPlace(actor, snapshots.getFirst(), front.getOpposite()));
            if (refused) {
                // every block it set asked, as it stands set: a door's top or a bed's head in a belt's way too (the
                // self-review of 2026-11-15: only the block in front was asked, and the refusal taken for a claim's)
                for (BlockSnapshot snapshot : snapshots) {
                    beltRefused |= Belts.keepsOut(level, snapshot.getPos(), level.getBlockState(snapshot.getPos()), actor);
                }
                for (BlockSnapshot snapshot : snapshots.reversed()) {
                    level.restoringBlockSnapshots = true;
                    snapshot.restore(UNDO);
                    level.restoringBlockSnapshots = false;
                }
            } else {
                for (BlockSnapshot snapshot : snapshots) {
                    BlockState was = snapshot.getState();
                    BlockState now = level.getBlockState(snapshot.getPos());
                    now.onPlace(level, snapshot.getPos(), was, false);
                    level.markAndNotifyBlock(snapshot.getPos(), level.getChunkAt(snapshot.getPos()), was, now, snapshot.getFlags(), 512);
                }
            }
        } finally {
            actor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        if (refused) {
            if (beltRefused) {
                // refused by Nookworks' drive belts, not a claim: its own word, and no claim's recheck (U10-2); held a
                // moment, so a try the belt refuses is not made, and heard, every four ticks (#beltAt)
                this.beltAt = at;
                this.beltBlock = placing;
                this.beltUntil = level.getGameTime() + PROTECTED_RECHECK;
                this.cooldown = INTERVAL;
                return TecStatus.BELT_IN_WAY;
            }
            this.protectedAt = at;
            this.protectedFront = there;
            this.protectedOwner = this.owner;
            this.protectedUntil = level.getGameTime() + PROTECTED_RECHECK;
            return TecStatus.FRONT_PROTECTED;
        }
        if (!result.consumesAction()) {
            this.cooldown = INTERVAL;
            return TecStatus.CANNOT_PLACE;
        }
        GearboxPlacing.placed(level, at); // as a player's placing tells of it (its placing posts no event)
        // the block it set counted to its owner, by the block (the quest book's box of dirt: coarse dirt set down)
        dev.nooktech.advancement.TecStats.credit(level, this.owner, dev.nooktech.advancement.TecStats.PLACED_BY_MACHINE.get(),
                level.getBlockState(at).getBlock(), 1);
        stack.shrink(1);
        this.addEnergy(-cost());
        this.cooldown = INTERVAL;
        this.setChanged();
        level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), RAM_EVENT, 0);
        return TecStatus.RUNNING;
    }

    /**
     * The block {@code item} would stand at {@code at}, or null where it cannot stand: asked of the block itself, as
     * BlockItem#place asks it. A torch, a sign, a banner, a coral fan or a hanging sign also has a wall form, which the
     * game puts up where its standing form has nothing to stand on (or hang from) - against the placer's own face, or a
     * block beside the space - so with no floor there it is the wall form that is asked; which of the two the game sets
     * where both could stand is its own choice, by where the placer looks, and the claims are asked with either.
     */
    private static @Nullable BlockState placement(BlockItem item, BlockPlaceContext context, ServerLevel level, BlockPos at) {
        BlockState standing = item.getBlock().getStateForPlacement(context);
        if (standing != null && standing.canSurvive(level, at)) {
            return standing;
        }
        Block wall = wallForm(item);
        return wall == null ? null : wall.getStateForPlacement(context); // (each wall form offers only a face it can hang on)
    }

    /**
     * The wall form of {@code item}'s block (a wall torch for a torch), or null for a block with none. The item lists the
     * blocks it sets when it is registered (Item#BY_BLOCK), and that listing is the one way to its wall form the game
     * leaves open; a throwaway map takes it here.
     */
    private static @Nullable Block wallForm(BlockItem item) {
        if (!(item instanceof StandingAndWallBlockItem)) {
            return null;
        }
        Map<Block, Item> forms = new HashMap<>(4);
        item.registerBlocks(forms, item);
        forms.remove(item.getBlock());
        return forms.isEmpty() ? null : forms.keySet().iterator().next();
    }

    /** A block set, on a client near it: when, for its ram's stroke. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == RAM_EVENT) {
            if (this.level != null && this.level.isClientSide()) {
                this.rammedAt = this.level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** When it last set a block (a client's own clock), for its ram's stroke; long ago on the server and before the first. */
    public long rammedAt() {
        return this.rammedAt;
    }

    /** How many times it has tried to set a block since it was loaded, set or not. */
    public int attempts() {
        return this.attempts;
    }

    @Override
    public int guiEnergyRate() {
        return cost();
    }

    /**
     * For its screen: the slot it sets from next, framed there - the one it last found could stand in front, while that
     * still holds a block; else the first holding one ({@link #nextSlot}); -1 for none.
     */
    @Override
    public int guiExtra() {
        return this.next >= 0 && this.next < SLOTS && takes(this.items.get(this.next)) ? this.next : this.nextSlot();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("cooldown", this.cooldown);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.cooldown = input.getIntOr("cooldown", 0);
    }
}
