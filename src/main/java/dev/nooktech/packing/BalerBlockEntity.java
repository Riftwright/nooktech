package dev.nooktech.packing;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.ropeway.RopewayPierBlock;
import dev.nooktech.ropeway.RopewayStationBlock;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineTuning;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import org.jspecify.annotations.Nullable;

/**
 * Nookworks' Baler as one of the add-on's machines (the user, 2026-11-14, DECISIONS "The Baler a machine of the
 * add-on's"): Nookworks' block - its decor press, its recipe - given this block entity while the add-on is installed
 * (mixin.BalerBlockMixin), so it works as the add-on's other machines do: on power, with their screen. Beside a Ropeway
 * Station it bales the cargo the station loads and opens the bales it receives (the station does the loading:
 * RopewayStationBlockEntity#loadInto, #receive) - tying each new bale with an Iron Wire from its one slot, at {@link
 * #FE_PER_STACK} FE a stack baled and {@link #FE_PER_STACK_OPENED} a stack opened. Short of either, the cargo goes loose
 * and a bale is handed on as it is, as with no Baler; nothing waits on it.
 * <p>
 * Its power comes in by a cable at any face, or from the station beside it (the user: 「電気はケーブルでも送れるし、駅から
 * ももらえるようにして…ケーブルを優先かな」): with no cable giving it power the station fills it; with one, the cable does,
 * the station only topping it up to half while it is under ({@link #cableLive}) - its store stopped at half with no cable
 * at all, which read as a fault (the user, 2026-11-14: 「電気半分しか来ないけど、こういう仕様なの？」). It leaves the
 * station about a gondola's round trip of power ({@link RopewayStationBlockEntity#lendToBaler}). Its screen shows which one
 * powers it ({@link #guiExtra}). "Beside the station" is beside any part of it or of the piers it stands on ({@link
 * #stationBeside}: 「台座でも通電したほうが自然じゃない？」), as a hopper or a cable at a pier is the station's.
 * <p>
 * It moves as it works, drawn by the add-on (client.BalerRenderer): a stroke of its ram down onto the bale for what it
 * bales, a lift of it for a bale it opens, told to the players near by a block event, at most one each {@link
 * #STROKE_TICKS}; a coil of its wire on the crosshead's end while it has wire. Its model data says its moving parts are
 * drawn here, so Nookworks' still ram, rod and bale are left out of its block model ({@link #DRAWN}).
 */
public class BalerBlockEntity extends TecMachineBlockEntity {
    public static final int WIRE = 0;
    public static final int CAPACITY = 20_000;
    public static final int MAX_INSERT = 1_000;
    /** Power to bale a stack (a full bale of eight: 800 FE), and to open one: a stack's share for fewer. */
    public static final int FE_PER_STACK = 100;
    public static final int FE_PER_STACK_OPENED = 20;
    /** The block events of its strokes: a bale pressed and tied; a bale opened. */
    public static final int PRESS_EVENT = 1;
    public static final int OPEN_EVENT = 2;
    /** A stroke's length in ticks, its ram down and back (client.BalerRenderer); one begins at most this often. */
    public static final int STROKE_TICKS = 20;
    /** An opening's length: the ram lifted off the bale while its strap is cut, and set back. */
    public static final int OPEN_TICKS = 14;
    /** How long it reads baling or opening after it last did. */
    private static final int HOLD = 40;
    /** How long a power source it last drew on is the one shown. */
    private static final int SOURCE_HOLD = 100;
    /** What its screen is told of its power ({@link #guiExtra}): none, a cable, the station, both. */
    public static final int SOURCE_NONE = 0;
    public static final int SOURCE_CABLE = 1;
    public static final int SOURCE_STATION = 2;
    public static final int SOURCE_BOTH = 3;
    /** Its model data: its ram, rod and bale drawn moving by its renderer, not still in its block model. */
    public static final ModelProperty<Boolean> DRAWN = new ModelProperty<>();
    private static final ModelData DRAWN_DATA = ModelData.of(DRAWN, Boolean.TRUE);
    private static final int[] EVERY_FACE = {WIRE};
    /** How full a coil of wire shows, by the wire in it: none, low, half, full. */
    private static final int[] COIL_STEPS = {1, 17, 41};

    private long lastBaled = Long.MIN_VALUE / 2;
    private long lastOpened = Long.MIN_VALUE / 2;
    private long lastCable = Long.MIN_VALUE / 2;
    private long lastStation = Long.MIN_VALUE / 2;
    private long lastStroke = Long.MIN_VALUE / 2;
    /** When its station last sent cargo loose, or handed a bale on unopened, for want of its wire or its power. */
    private long lastNoWire = Long.MIN_VALUE / 2;
    private long lastNoPower = Long.MIN_VALUE / 2;
    /** Its power at the end of its last tick, to tell what came in by cable since. Not saved. */
    private int energyAfterTick = -1;
    /**
     * Whether what last filled it came in by cable (a cable, a generator or battery at it), not from its station: a cable
     * keeping it full gives all it can take. Not saved.
     */
    private boolean byCable;
    /** The last tick it was full with a cable having filled it: the cable has had room to give it power since the tick after. Not saved. */
    private long fullAt = Long.MIN_VALUE / 2;
    /** Fractions of a FE its work owes, carried on. Not saved. */
    private double owed;
    /** The coil its clients were last shown ({@link #coil}), sent again when it changes. */
    private int coilShown = -1;
    /** On a client: its coil as last told, and the stroke last begun and which. */
    private int coil;
    private long strokeAt = Long.MIN_VALUE / 2;
    private int strokeKind;
    private boolean thumpDue;
    private boolean releaseDue;

    public BalerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.BALER.get(), pos, state, WIRE + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.BALER;
    }

    // ---------------------------------------------------------------- what a station asks of it

    /** Whether it works for a station now: packing on, and its redstone setting letting it. */
    public boolean working() {
        return Bales.on() && this.redstoneAllows();
    }

    /** The Iron Wire in its slot. */
    public int wire() {
        ItemStack held = this.items.get(WIRE);
        return Bales.tie(held) ? held.getCount() : 0;
    }

    /** Takes one Iron Wire to tie a new bale: whether it had one. */
    public boolean takeWire() {
        ItemStack held = this.items.get(WIRE);
        if (!Bales.tie(held) || held.isEmpty()) {
            return false;
        }
        held.shrink(1);
        this.setChanged();
        return true;
    }

    /** Puts what fits of {@code stack} (Iron Wire) into its slot: what is left. */
    public ItemStack addWire(ItemStack stack) {
        if (!Bales.tie(stack)) {
            return stack;
        }
        ItemStack held = this.items.get(WIRE);
        if (held.isEmpty()) {
            int move = Math.min(stack.getCount(), stack.getMaxStackSize());
            this.items.set(WIRE, stack.copyWithCount(move));
            this.setChanged();
            return stack.copyWithCount(stack.getCount() - move);
        }
        if (!ItemStack.isSameItemSameComponents(held, stack)) {
            return stack;
        }
        int move = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
        held.grow(move);
        this.setChanged();
        return stack.copyWithCount(stack.getCount() - move);
    }

    /** Power an item of {@code kind} costs to bale ({@code perStack} FE a stack of it), at the server's settings. */
    private static double perItem(ItemStack kind, int perStack) {
        return (double) MachineTuning.energy(perStack) / Math.max(1, kind.getMaxStackSize());
    }

    /** How many of {@code kind} it has the power to bale now. */
    public int canBale(ItemStack kind) {
        return (int) Math.floor(this.energyStored() / perItem(kind, FE_PER_STACK) + 1e-9);
    }

    /** How many of {@code kind} it has the power to take out of a bale now. */
    public int canOpen(ItemStack kind) {
        return (int) Math.floor(this.energyStored() / perItem(kind, FE_PER_STACK_OPENED) + 1e-9);
    }

    /** {@code count} of {@code kind} baled: paid for, and its ram sent down. */
    public void baled(ItemStack kind, int count) {
        this.pay(perItem(kind, FE_PER_STACK) * count);
        if (this.level != null) {
            this.lastBaled = this.level.getGameTime();
            this.stroke(PRESS_EVENT, STROKE_TICKS);
        }
    }

    /** {@code count} of {@code kind} taken out of a bale: paid for, and its ram lifted. */
    public void opened(ItemStack kind, int count) {
        this.pay(perItem(kind, FE_PER_STACK_OPENED) * count);
        if (this.level != null) {
            this.lastOpened = this.level.getGameTime();
            this.stroke(OPEN_EVENT, OPEN_TICKS);
        }
    }

    /**
     * Its station sent cargo loose for want of its wire, or of its power - or handed a bale on unopened for want of power:
     * said for a while after, as what it could not do (a Baler at a station that only receives never wants wire, so an
     * empty slot is no alarm of itself).
     */
    public void shortOfWire() {
        if (this.level != null) {
            this.lastNoWire = this.level.getGameTime();
        }
    }

    public void shortOfPower() {
        if (this.level != null) {
            this.lastNoPower = this.level.getGameTime();
        }
    }

    private void pay(double exact) {
        this.owed += exact;
        int cost = MachineTuning.due(0, this.owed);
        this.owed -= cost;
        this.addEnergy(-cost);
    }

    /** A stroke told to the players near, unless one is still going. */
    private void stroke(int kind, int length) {
        long now = this.level.getGameTime();
        if (now - this.lastStroke >= length) {
            this.lastStroke = now;
            this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), kind, 0);
        }
    }

    // ---------------------------------------------------------------- its tick

    /** The Ropeway Station it stands beside, if it does ({@link #stationBeside}). */
    public @Nullable RopewayStationBlockEntity station() {
        return this.level == null ? null : stationBeside(this.level, this.worldPosition);
    }

    /**
     * The Ropeway Station a Baler at {@code pos} stands beside, at any of its four sides: beside the station's foot or a
     * part of it over that, or beside a pier of the stack it stands on - a pier being the station's for what goes in and
     * the power, as for a hopper or a cable there. Null for none. Either side: the screen asks it of the client's world.
     */
    public static @Nullable RopewayStationBlockEntity stationBeside(Level level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            BlockPos foot = state.getBlock() instanceof RopewayStationBlock ? RopewayStationBlock.footOf(state, at)
                    : state.getBlock() instanceof RopewayPierBlock ? RopewayPierBlock.stationOver(level, at) : null;
            if (foot != null && level.isLoaded(foot) && level.getBlockEntity(foot) instanceof RopewayStationBlockEntity station) {
                return station;
            }
        }
        return null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BalerBlockEntity baler) {
        long now = level.getGameTime();
        if (baler.energyAfterTick >= 0 && baler.energyStored() > baler.energyAfterTick) {
            baler.lastCable = now; // came in by a cable since its last tick: its station's comes in only below
            baler.byCable = true;
        }
        if (baler.energyStored() >= CAPACITY && baler.byCable) {
            baler.fullAt = now;
        }
        RopewayStationBlockEntity station = baler.station();
        // stopped by redstone it is as no Baler, drawing nothing; nor does a stranger's draw on a station in a claim it
        // could not break into (DrawRights, as every other passing between owners)
        if (station != null && baler.working() && level instanceof ServerLevel server
                && DrawRights.mayMove(server, station.getBlockPos(), station, pos, baler)) {
            // a cable giving it power first: the station only tops it up to half; with none, the station fills it
            int up = baler.cableLive(now) ? CAPACITY / 2 : CAPACITY;
            if (baler.energyStored() < up) {
                int got = station.lendToBaler(Math.min(MAX_INSERT, up - baler.energyStored()));
                if (got > 0) {
                    baler.addEnergy(got);
                    baler.lastStation = now;
                    baler.byCable = false;
                }
            }
        }
        baler.setStatus(baler.find(now, station));
        baler.energyAfterTick = baler.energyStored();
        baler.showCoil(level, pos, state);
    }

    /**
     * Whether a cable gives it power: one has given it some within {@link #SOURCE_HOLD} ticks of its having room (a full
     * one takes none, and a cable that filled it, keeping it full, is giving all it can take). Told by what came in, not
     * by what stands at it: a machine beside it that only takes power, or a pier passing the station's on, was read as a
     * cable that gave none (the self-review of 2026-11-14). A cable with no power on it goes dead after that while, and
     * the station fills it.
     */
    private boolean cableLive(long now) {
        return now - Math.max(this.lastCable, this.fullAt) < SOURCE_HOLD;
    }

    private TecStatus find(long now, @Nullable RopewayStationBlockEntity station) {
        if (!Bales.on()) {
            return TecStatus.IDLE;
        }
        if (!this.redstoneAllows()) {
            return TecStatus.REDSTONE;
        }
        if (station == null) {
            return TecStatus.NO_STATION;
        }
        if (now - this.lastBaled < HOLD) {
            return TecStatus.BALING;
        }
        if (now - this.lastOpened < HOLD) {
            return TecStatus.OPENING;
        }
        if (now - this.lastNoWire < HOLD) {
            return TecStatus.NO_WIRE;
        }
        if (now - this.lastNoPower < HOLD) {
            return TecStatus.NO_POWER;
        }
        return TecStatus.IDLE;
    }

    /** What its coil shows of {@code wire} wire: 0 none, 1 low, 2 half, 3 full. */
    static int coil(int wire) {
        int step = 0;
        for (int at : COIL_STEPS) {
            step += wire >= at ? 1 : 0;
        }
        return step;
    }

    /** Its clients told when its coil changes. */
    private void showCoil(Level level, BlockPos pos, BlockState state) {
        int now = coil(this.wire());
        if (now != this.coilShown) {
            this.coilShown = now;
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    // ---------------------------------------------------------------- on a client

    /** Its block model with its moving parts left out: its renderer draws them. */
    @Override
    public ModelData getModelData() {
        return DRAWN_DATA;
    }

    /** Come to a client - a Baler from before it had one too, when the server makes it - its block drawn again without its still parts. */
    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && this.level.isClientSide()) {
            this.requestModelDataUpdate();
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == PRESS_EVENT || id == OPEN_EVENT) {
            if (this.level != null && this.level.isClientSide()) {
                this.strokeAt = this.level.getGameTime();
                this.strokeKind = id;
                this.thumpDue = id == PRESS_EVENT;
                this.releaseDue = true;
                playCue(this.level, this.worldPosition, id == PRESS_EVENT ? TecSounds.BALER_PRESS.get() : TecSounds.BALER_LIFT.get());
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** On a client, each tick: the stroke's thump as its ram meets the bale, and the hiss and steam as it lets go - or the strap's snap. */
    public static void clientTick(Level level, BlockPos pos, BlockState state, BalerBlockEntity baler) {
        long into = level.getGameTime() - baler.strokeAt;
        if (baler.strokeKind == PRESS_EVENT) {
            if (baler.thumpDue && into >= Stroke.PRESS_LANDS) {
                baler.thumpDue = false;
                if (into < STROKE_TICKS) {
                    playCue(level, pos, TecSounds.BALER_THUMP.get());
                }
            }
            if (baler.releaseDue && into >= Stroke.PRESS_RELEASES) {
                baler.releaseDue = false;
                if (into < STROKE_TICKS) {
                    playCue(level, pos, TecSounds.BALER_HISS.get());
                    steam(level, pos, state);
                }
            }
        } else if (baler.strokeKind == OPEN_EVENT && baler.releaseDue && into >= Stroke.OPEN_SNAPS) {
            baler.releaseDue = false;
            if (into < OPEN_TICKS) {
                playCue(level, pos, TecSounds.BALER_SNAP.get());
            }
        }
    }

    /** A little steam from beside its cylinder, as its ram lets go. */
    private static void steam(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getOptionalValue(HorizontalDirectionalBlock.FACING).orElse(Direction.SOUTH);
        Direction side = facing.getClockWise();
        for (int i = 0; i < 3; i++) {
            double x = pos.getX() + 0.5 + side.getStepX() * 0.3 + (level.getRandom().nextDouble() - 0.5) * 0.1;
            double z = pos.getZ() + 0.5 + side.getStepZ() * 0.3 + (level.getRandom().nextDouble() - 0.5) * 0.1;
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 0.95, z, side.getStepX() * 0.02, 0.03, side.getStepZ() * 0.02);
        }
    }

    /** When the stroke last begun began, on the client's clock, and which: {@link #PRESS_EVENT} or {@link #OPEN_EVENT}. */
    public long strokeAt() {
        return this.strokeAt;
    }

    public int strokeKind() {
        return this.strokeKind;
    }

    /** Its coil as last told: 0 none, 1 low, 2 half, 3 full. */
    public int coilShown() {
        return this.coil;
    }

    /** Ticks into a stroke where its ram meets the bale, lets it go, and where an opening's strap snaps (client.BalerRenderer's curve). */
    public static final class Stroke {
        public static final int PRESS_LANDS = 8;
        public static final int PRESS_RELEASES = 12;
        public static final int OPEN_SNAPS = 5;

        private Stroke() {}
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("coil", coil(this.wire()));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** On a client: only its coil is told (its slots and power reach its screen by its menu). */
    @Override
    public void handleUpdateTag(ValueInput input) {
        this.coil = input.getIntOr("coil", 0);
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        this.coil = input.getIntOr("coil", 0);
    }

    // ---------------------------------------------------------------- its screen, Jade, its slot

    /** What powers it, for its screen: what came in lately (a cable keeping it full counted), else the station at it. */
    @Override
    public int guiExtra() {
        if (this.level == null) {
            return SOURCE_NONE;
        }
        long now = this.level.getGameTime();
        boolean cable = this.cableLive(now);
        boolean station = now - this.lastStation < SOURCE_HOLD;
        if (!cable && !station) {
            station = this.station() != null;
        }
        return cable && station ? SOURCE_BOTH : cable ? SOURCE_CABLE : station ? SOURCE_STATION : SOURCE_NONE;
    }

    /** No steady draw: it pays by the stack, as it works. */
    @Override
    public int guiEnergyRate() {
        return 0;
    }

    /** Its status, then its wire and what powers it, as Jade shows them. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        lines.accept(Component.translatable("gui.nooktech.baler.wire", TecText.number(this.wire())).withColor(TecText.QUIET));
        lines.accept(Component.translatable(sourceKey(this.guiExtra())).withColor(TecText.QUIET));
    }

    /**
     * Its power and the name it was given kept in the item it leaves (DECISIONS "The Baler a machine of the add-on's", point
     * 9), put on its item among {@code drops}: Nookworks' drop for it is a plain Baler (its loot table copies nothing, the
     * press having had nothing to keep), so they are put on it here, as the machines' tables copy it (MachineBlockEntity#keepEnergy) - asked as
     * its loot is rolled (mixin.BalerBlockMixin#getDrops), so mined, taken up by a Wrench or blown up alike (an explosion
     * fires no BlockDropsEvent: the self-review of 2026-11-14). Its wire falls out with its slot, as any machine's does.
     */
    public void keepOnItem(java.util.List<ItemStack> drops) {
        net.minecraft.core.component.DataComponentMap.Builder kept = net.minecraft.core.component.DataComponentMap.builder();
        if (this.energyStored() > 0) {
            dev.nookworks.machine.MachineBlockEntity.keepEnergy(this.energy(), kept);
        }
        if (this.hasCustomName()) {
            kept.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        for (ItemStack stack : drops) {
            if (stack.is(dev.nookworks.registry.ModRecycling.BALER.get()) && stack.getCount() == 1) {
                stack.applyComponents(kept.build());
                return;
            }
        }
    }

    /** The words for what powers it. */
    public static String sourceKey(int source) {
        return switch (source) {
            case SOURCE_CABLE -> "gui.nooktech.baler.power.cable";
            case SOURCE_STATION -> "gui.nooktech.baler.power.station";
            case SOURCE_BOTH -> "gui.nooktech.baler.power.both";
            default -> "gui.nooktech.baler.power.none";
        };
    }

    /** What its slot takes, as the client knows it too (SlotRules): Iron Wire. */
    public static boolean takes(int slot, ItemStack stack) {
        return slot == WIRE && stack.is(TecItems.IRON_WIRE.get());
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return EVERY_FACE;
    }
}
