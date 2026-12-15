package dev.nooktech.conveyor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.crafting.AutoCrafterBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.upgrade.Electrode;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.Readout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;

/**
 * A Loading Arm at work ({@link LoadingArmBlock}): hovering over the belt before the machine it stands on (one of
 * {@link ConveyorBeltBlock#BELT_MACHINES}, Nookworks' or the add-on's), it picks up
 * what passes there that the machine's top takes ({@link #wants}) - one at a time, or a handful as big as the machine is
 * made faster by its gear or power setting ({@link #handful}), so a geared machine is fed as fast as it works - lifts it
 * over to its funnel and drops it in, and swings back -
 * {@link Swing#PICK}, {@link Swing#CARRY}, {@link Swing#RETURN}, a little under a second all told. Each swing is paid
 * for out of the machine's own power ({@link #SWING_FE}) as it picks up; a machine short of it is waited on (one with no
 * power of its own, Nookworks' Sifter, is fed for nothing, as a hopper over it would). A machine
 * full for now is waited on too, the thing held over the funnel. The client is told what it holds and where in its swing
 * it is (when that swing began), and draws the arm from that (LoadingArmRenderer).
 */
public class LoadingArmBlockEntity extends BlockEntity implements Readout {
    /** What a swing costs the machine it stands on: a little against what the machine spends on what it is fed. */
    public static final int SWING_FE = 60;
    /** Ticks a while it looks at the belt before it again, hovering. */
    static final int LOOK_EVERY = 2;

    /** Where in its swing it is, and for how many ticks each part goes. */
    public enum Swing {
        HOVER(0), PICK(3), CARRY(8), RETURN(5);

        public final int ticks;

        Swing(int ticks) {
            this.ticks = ticks;
        }
    }

    /**
     * What it says of itself (Jade): the machine and belt it wants, or what keeps it waiting - {@link #RUN_BACKWARD} its
     * belt's run driven back, carrying what its machine drops back to the belt it picks from.
     */
    enum Status {
        WORKING("working", TecText.GOOD), WAITING("waiting", TecText.QUIET), NO_POWER("no_power", TecText.WARN),
        FULL("full", TecText.WARN), NO_MACHINE("no_machine", TecText.WARN), NO_BELT("no_belt", TecText.WARN),
        RUN_BACKWARD("run_backward", TecText.WARN);

        final String key;
        final int color;

        Status(String key, int color) {
            this.key = "gui.nooktech.loading_arm." + key;
            this.color = color;
        }
    }

    private ItemStack held = ItemStack.EMPTY;
    /** Who set it down (BeltOwners); null for one set down before owners were kept, or by no player. */
    private java.util.@org.jspecify.annotations.Nullable UUID owner;
    private Swing swing = Swing.HOVER;
    /** The game tick its swing began. */
    private long swingAt;
    private Status status = Status.NO_MACHINE;
    /** The kinds riding the belt before it that its machine takes, as the server last worked out (clients go by it). Not saved. */
    private List<ItemStack> wanted = List.of();

    public LoadingArmBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LOADING_ARM.get(), pos, state);
    }

    /** What it holds (for its renderer). */
    public ItemStack held() {
        return this.held;
    }

    public Swing swing() {
        return this.swing;
    }

    /** How far through its swing it is, 0 to 1, at {@code partialTick} past the level's tick. */
    public float through(float partialTick) {
        if (this.swing.ticks == 0 || this.level == null) {
            return 0;
        }
        return Math.clamp((this.level.getGameTime() - this.swingAt + partialTick) / this.swing.ticks, 0.0F, 1.0F);
    }

    /**
     * The way what comes onto the belt under the machine under {@code pos} carries as it comes: a machine that stands on a
     * belt there ({@link ConveyorBeltBlock#BELT_MACHINES}; its block entity in that block - not a tall machine's upper
     * half), standing on a flat Conveyor Belt - the way that belt carries, or on a corner, the way its feeder carries into
     * it from the side (the user, 2026-10-31: an arm on a machine at a corner did nothing), so the arm turns to the feeder
     * and reaches back to it; else null.
     */
    public static @Nullable Direction beltFacing(Level level, BlockPos pos) {
        BlockPos body = body(level, pos);
        if (!ConveyorBeltBlock.standsOnBelt(level.getBlockState(pos.below())) || level.getBlockEntity(body) == null) {
            return null;
        }
        BlockState belt = level.getBlockState(body.below());
        return belt.getBlock() instanceof ConveyorBeltBlock && belt.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT
                ? ConveyorBeltBlock.entrySide(belt).getOpposite() : null;
    }

    /**
     * Where the body of the machine under the arm at {@code pos} is, its block entity and its foot on the belt: the block
     * under it, or on a machine two blocks high (Nookworks' Recycler, the arm on its intake: the user, 2026-11-23,
     * 「リサイクラーは普通に機械的な用途がある機械だから、自動化したくなるよね」) the block under that. What it drops in goes
     * through the block under it either way - the intake is the body's.
     */
    public static BlockPos body(BlockGetter level, BlockPos pos) {
        BlockState under = level.getBlockState(pos.below());
        return under.getOptionalValue(BlockStateProperties.DOUBLE_BLOCK_HALF).orElse(null) == DoubleBlockHalf.UPPER ? pos.below(2) : pos.below();
    }

    /** How many blocks further down than a single block's foot the belt it picks from lies: 0, or 1 on a two-high machine. */
    public static int depth(BlockGetter level, BlockPos pos) {
        return pos.getY() - 1 - body(level, pos).getY();
    }

    /** The belt it picks from: the one carrying into the machine's the way {@code facing} goes (flat) - behind it, or a corner's feeder; else null. */
    static @Nullable BlockPos source(Level level, BlockPos pos, Direction facing) {
        BlockPos before = body(level, pos).below().relative(facing.getOpposite());
        BlockState belt = level.getBlockState(before);
        return belt.getBlock() instanceof ConveyorBeltBlock && belt.getValue(ConveyorBeltBlock.SLOPE) == ConveyorBeltBlock.Slope.FLAT
                && belt.getValue(ConveyorBeltBlock.FACING) == facing ? before : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LoadingArmBlockEntity arm) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Direction facing = beltFacing(level, pos);
        if (facing != null && facing != state.getValue(LoadingArmBlock.FACING)) {
            level.setBlock(pos, state.setValue(LoadingArmBlock.FACING, facing), Block.UPDATE_ALL); // kept to the belt as it is turned
        }
        long now = level.getGameTime();
        if (Math.floorMod(now + pos.hashCode(), LOOK_EVERY) == 0) {
            arm.tellWanted(server, pos, facing);
        }
        switch (arm.swing) {
            case HOVER -> arm.look(server, pos, facing, now);
            case PICK -> {
                if (now - arm.swingAt >= Swing.PICK.ticks) {
                    arm.begin(Swing.CARRY, now);
                }
            }
            case CARRY -> {
                if (now - arm.swingAt >= Swing.CARRY.ticks) {
                    arm.dropIn(server, pos, now);
                }
            }
            case RETURN -> {
                if (now - arm.swingAt >= Swing.RETURN.ticks) {
                    arm.begin(Swing.HOVER, now);
                }
            }
        }
    }

    /**
     * How many it picks up at a time for {@code machine}: as many times one as the machine works faster (its speed gear,
     * power setting or electrodes; the user, 2026-10-28: a geared machine must not be held back by its arm). One swing is
     * paid for alike, the machine paying for its pace in what it draws working.
     */
    static int handful(BlockEntity machine) {
        double speed = Upgrades.factor(machine).speed();
        if (machine instanceof TecMachineBlockEntity tec) {
            speed = Math.max(speed, pace(tec));
        }
        return Math.max(1, (int) Math.round(speed));
    }

    /**
     * How many times its own pace one of the add-on's machines works: by its power setting (a heat machine), else by the
     * speed gear or electrode in a fitting of its; 1 with neither.
     */
    static double pace(TecMachineBlockEntity machine) {
        TecLayout layout = machine.layout();
        if (layout.powerSetting()) {
            return Upgrades.power(machine.powerStep()).speed();
        }
        for (int slot = 0; slot < Math.min(layout.slotCount(), machine.getContainerSize()); slot++) {
            if (layout.spots().get(slot).fitting()) {
                ItemStack part = machine.getItem(slot);
                SpeedGear gear = SpeedGear.of(part);
                if (gear != null) {
                    return gear.speed();
                }
                Electrode electrode = Electrode.of(part);
                if (electrode != null) {
                    return electrode.speed();
                }
            }
        }
        return 1.0;
    }

    /**
     * Hovering: picks up a handful of what lies on the belt before the machine that the machine takes, paying for the
     * swing. Nothing while its belt's run is driven back, a drive still asking after it (a reversed Motor there, even one
     * out of power): what the machine drops onto the belt under it rides back onto the belt it picks from, and it fed the
     * machine its own products again (a furnace's stone made smooth stone). A belt keeps its way while it stands, to
     * start again as it went: read alone, the arm went on saying its belt ran away from the machine, picking nothing, on
     * a run whose Motor was long taken away.
     */
    private void look(ServerLevel level, BlockPos pos, @Nullable Direction facing, long now) {
        if (facing == null) {
            this.status = Status.NO_MACHINE;
            return;
        }
        BlockPos from = source(level, pos, facing);
        if (from == null) {
            this.status = Status.NO_BELT;
            return;
        }
        if (level.getBlockEntity(body(level, pos).below()) instanceof ConveyorBeltBlockEntity under && under.speed() < 0 && under.driven()) {
            this.status = Status.RUN_BACKWARD;
            return;
        }
        if (Math.floorMod(now + pos.hashCode(), LOOK_EVERY) != 0) {
            return;
        }
        ResourceHandler<ItemResource> top = level.getCapability(Capabilities.Item.BLOCK, pos.below(), Direction.UP);
        BlockEntity machine = level.getBlockEntity(body(level, pos));
        if (top == null || machine == null) {
            this.status = Status.NO_MACHINE;
            return;
        }
        for (Entity entity : ConveyorBeltBlockEntity.riding(level, from, level.getBlockState(from))) {
            if (!(entity instanceof ItemEntity item) || !item.isAlive() || item.getItem().isEmpty()) {
                continue;
            }
            ItemStack lying = item.getItem();
            if (!wants(machine, lying.copyWithCount(1))) {
                continue;
            }
            if (!pay(machine)) {
                this.status = Status.NO_POWER;
                return;
            }
            int taken = Math.min(handful(machine), lying.getCount());
            ItemStack rest = lying.copy();
            this.held = rest.split(taken);
            if (rest.isEmpty()) {
                item.discard();
            } else {
                item.setItem(rest);
            }
            this.status = Status.WORKING;
            this.begin(Swing.PICK, now);
            this.sound(level, pos, TecSounds.LOADING_ARM_PICK.get());
            return;
        }
        this.status = Status.WAITING;
    }

    /**
     * Whether {@code machine} takes {@code stack} through its top at all - a furnace what it smelts, a Wire Drawer an
     * ingot, an Auto Brewer the ingredient a place of it holds or remembers - room or no room now, as a hopper over it
     * asks (its top's slots, each asked whether it takes it, and takes it through the top): what it takes is picked up and
     * held over the funnel till there is room (the belt before it held meanwhile), so none of it passes under while the
     * machine is busy with something else.
     */
    static boolean wants(@Nullable BlockEntity machine, ItemStack stack) {
        if (!(machine instanceof WorldlyContainer container)) {
            return false;
        }
        for (int slot : container.getSlotsForFace(Direction.UP)) {
            if (container.canPlaceItem(slot, stack) && container.canPlaceItemThroughFace(slot, stack, Direction.UP)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code machine} takes {@code stack} at all, room or none: {@link #wants}, but for an Auto Crafter, whose
     * top asks room as well (its cells filled evenly), whether its pattern takes it. What the belt holds at its end, so
     * an ingredient whose cells are full waits there (U2-3: it rode on under the crafter while every other machine held
     * the belt); what is picked up still asks room ({@link #wants}), or a full ingredient held over the funnel would hold
     * the belt from the one the crafter is short of.
     */
    static boolean takesAtAll(@Nullable BlockEntity machine, ItemStack stack) {
        if (machine instanceof AutoCrafterBlockEntity crafter) {
            for (int slot : crafter.getSlotsForFace(Direction.UP)) {
                if (crafter.canPlaceItem(slot, stack)) {
                    return true;
                }
            }
            return false;
        }
        return wants(machine, stack);
    }

    /**
     * Whether the belt it picks from holds {@code entity} at its end, going no further: anything while it is busy with a
     * swing, and what its machine takes always - so that waits there to be picked up, never passing under the machine,
     * and what the machine has no use for goes by while it hovers. The server asks the machine; a client goes by the
     * kinds the server last told it the machine takes ({@link #tellWanted}), since what a machine takes may hang on what a
     * client is never told (an Auto Brewer's closed places and remembered kinds), and the belt must move alike on both.
     */
    public boolean holds(Level level, Entity entity) {
        if (!(entity instanceof ItemEntity item)) {
            return false;
        }
        if (this.swing != Swing.HOVER) {
            return true;
        }
        if (level.isClientSide()) {
            for (ItemStack kind : this.wanted) {
                if (ItemStack.isSameItemSameComponents(kind, item.getItem())) {
                    return true;
                }
            }
            return false;
        }
        return takesAtAll(level.getBlockEntity(body(level, this.worldPosition)), item.getItem());
    }

    /**
     * Works out which of the kinds riding the belt it picks from its machine takes, and tells clients when that changes:
     * their belts hold back the same things as the server's ({@link #holds}). Things come onto that belt well before its
     * end, so a client knows of them before they get there.
     */
    private void tellWanted(ServerLevel level, BlockPos pos, @Nullable Direction facing) {
        List<ItemStack> now = new ArrayList<>();
        BlockPos from = facing == null ? null : source(level, pos, facing);
        BlockEntity machine = level.getBlockEntity(body(level, pos));
        if (from != null && machine != null) {
            for (Entity entity : ConveyorBeltBlockEntity.riding(level, from, level.getBlockState(from))) {
                if (entity instanceof ItemEntity item && !item.getItem().isEmpty()
                        && now.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, item.getItem()))
                        && takesAtAll(machine, item.getItem().copyWithCount(1))) {
                    now.add(item.getItem().copyWithCount(1));
                }
            }
        }
        boolean same = now.size() == this.wanted.size();
        for (int i = 0; same && i < now.size(); i++) {
            same = ItemStack.isSameItemSameComponents(now.get(i), this.wanted.get(i));
        }
        if (!same) {
            this.wanted = now;
            level.sendBlockUpdated(pos, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Over the funnel: drops what it holds into the machine's top, or holds it there while the machine has no room. If the
     * machine no longer takes it at all (an Auto Brewer's place closed meanwhile, say), it is set back on the belt before
     * the machine, to ride on under it, and the arm goes back to hovering - it never holds the belt up for good.
     */
    private void dropIn(ServerLevel level, BlockPos pos, long now) {
        BlockEntity machine = level.getBlockEntity(body(level, pos));
        if (machine != null && !wants(machine, this.held.copyWithCount(1))) {
            this.giveBack(level, pos);
            this.status = Status.WAITING;
            this.begin(Swing.RETURN, now);
            return;
        }
        ResourceHandler<ItemResource> top = level.getCapability(Capabilities.Item.BLOCK, pos.below(), Direction.UP);
        ItemStack left = top == null ? this.held : ItemUtil.insertItemReturnRemaining(top, this.held.copy(), false, null);
        if (!left.isEmpty()) {
            if (left.getCount() != this.held.getCount()) {
                this.held = left;
                this.setChanged();
            }
            this.status = top == null ? Status.NO_MACHINE : Status.FULL;
            return;
        }
        int fed = this.held.getCount();
        this.held = ItemStack.EMPTY;
        this.status = Status.WORKING;
        this.sound(level, pos, TecSounds.LOADING_ARM_DROP.get());
        TecTriggers.didNear(level, pos, TecTriggers.ARM_FED);
        dev.nooktech.advancement.TecStats.credit(level, this.owner, dev.nooktech.advancement.TecStats.ARM_FED, fed);
        this.lineFed(level, pos);
        this.begin(Swing.RETURN, now);
    }

    /** The machines fed by arms lately, by dimension, and when: three of one belt's run for the quest book's line. */
    private static final java.util.Map<net.minecraft.resources.ResourceKey<Level>, java.util.Map<BlockPos, Long>> FED_LATELY = new java.util.HashMap<>();
    /** How lately, in ticks, a machine fed counts toward a line of three: a minute. */
    private static final long LINE_WINDOW = 1200L;

    /**
     * Its machine fed: with two more machines along the same belt's run fed in the last {@link #LINE_WINDOW} ticks, a
     * line of three for those near (TecTriggers#LINE_THREE). The run is walked only when someone is near to earn it.
     */
    private void lineFed(ServerLevel level, BlockPos pos) {
        BlockPos machine = body(level, pos).immutable();
        long now = level.getGameTime();
        java.util.Map<BlockPos, Long> fed = FED_LATELY.computeIfAbsent(level.dimension(), key -> new java.util.HashMap<>());
        fed.put(machine, now);
        fed.values().removeIf(at -> Math.abs(now - at) > LINE_WINDOW);
        if (fed.size() < 3 || !TecTriggers.anyNear(level, pos)
                || !(level.getBlockEntity(machine.below()) instanceof ConveyorBeltBlockEntity belt)) {
            return;
        }
        java.util.Set<BlockPos> run = belt.runPositions(level);
        int along = 0;
        for (BlockPos other : fed.keySet()) {
            if (run.contains(other.below())) {
                along++;
            }
        }
        if (along >= 3) {
            TecTriggers.didNear(level, pos, TecTriggers.LINE_THREE);
        }
    }

    /** Who set it down, or null. */
    public java.util.@org.jspecify.annotations.Nullable UUID owner() {
        return this.owner;
    }

    public void setOwner(java.util.@org.jspecify.annotations.Nullable UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    /** {@code sound} at it, its pitch a little different each time, as a hand at work never quite repeats. */
    private void sound(ServerLevel level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    /**
     * What it holds set back where it took it from: on the belt before the machine (riding on under it), or dropped where
     * the arm stands with no belt there now.
     */
    private void giveBack(ServerLevel level, BlockPos pos) {
        if (this.held.isEmpty()) {
            return;
        }
        Direction facing = beltFacing(level, pos);
        BlockPos from = facing == null ? null : source(level, pos, facing);
        if (from != null) {
            ItemEntity item = new ItemEntity(level, from.getX() + 0.5, from.getY() + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05, from.getZ() + 0.5,
                    this.held, 0.0, 0.0, 0.0);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        } else {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), this.held);
        }
        this.held = ItemStack.EMPTY;
        this.setChanged();
    }

    /**
     * A swing out of the machine's power: all of it, or none. Taken from its store straight, as the machine spends its own
     * (a machine's store takes power in from outside and gives none out). A machine with no power of its own (Nookworks'
     * Sifter) is fed for nothing.
     */
    private static boolean pay(BlockEntity entity) {
        // Nookworks' machines, and its Planter, a machine of its own kind (on belts since its speed gear, 2026-11-14)
        net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler store = entity instanceof MachineBlockEntity machine ? machine.energy()
                : entity instanceof dev.nookworks.machine.PlanterBlockEntity planter ? planter.energy() : null;
        if (store == null) {
            return true;
        }
        long stored = store.getAmountAsLong();
        if (stored < SWING_FE) {
            return false;
        }
        store.set((int) (stored - SWING_FE));
        entity.setChanged();
        return true;
    }

    private void begin(Swing swing, long now) {
        this.swing = swing;
        this.swingAt = now;
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void readout(Consumer<Component> lines) {
        lines.accept(Component.translatable(this.status.key).withColor(this.status.color));
    }

    /** Taken away: what it held drops where it stood. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide() && !this.held.isEmpty()) {
            Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), this.held);
            this.held = ItemStack.EMPTY;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("held_item", ItemStack.OPTIONAL_CODEC, this.held);
        output.storeNullable("owner", net.minecraft.core.UUIDUtil.CODEC, this.owner);
        output.putInt("swing", this.swing.ordinal());
        output.putLong("swing_at", this.swingAt);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.held = input.read("held_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        this.owner = input.read("owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        int swing = input.getIntOr("swing", 0);
        this.swing = swing >= 0 && swing < Swing.values().length ? Swing.values()[swing] : Swing.HOVER;
        this.swingAt = input.getLongOr("swing_at", 0L);
        this.wanted = input.read("wanted_kinds", ItemStack.CODEC.listOf()).map(List::copyOf).orElse(List.of());
    }

    /** A client is told what it holds, where in its swing it is, and the kinds its machine takes off the belt now. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.putInt("swing", this.swing.ordinal());
        output.putLong("swing_at", this.swingAt);
        // each one's look alone if heavy with data, as a ghost's: a box of written books was more than a client takes in
        output.store("held_item", ItemStack.OPTIONAL_CODEC, dev.nooktech.GhostSlots.of(this.held, registries));
        output.store("wanted_kinds", ItemStack.CODEC.listOf(), this.wanted.stream().map(kind -> dev.nooktech.GhostSlots.of(kind, registries)).toList());
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
