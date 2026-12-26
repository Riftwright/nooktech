package dev.nooktech.woodcutting;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Woodcutter (ウッドカッター; the user, 2026-11-22: a machine that strips logs, the stonecutter's counterpart): wood
 * in from above or the sides, cut to what its screen is set to, out of the bottom - into the container below, or dropped
 * out under it. Logs and planks are set apart (the user, 2026-11-23), each by shape - stairs, say: oak planks in give
 * oak stairs, birch birch ones - or, the wood chosen, one thing alone; what cannot become the thing set is not taken
 * in, so a hopper or a belt feeding it keeps the rest. As it comes, and until its screen says otherwise, a log is
 * stripped and planks are cut into slabs. Its rates are worth the wood ({@link Woodcutting}): a cut may take several
 * planks, and waits for them.
 * Twenty ticks a piece at 10 FE/t, as the Powered Crafter; its blade turns, so a speed gear makes it faster at the
 * gears' power, several pieces in a tick past one a tick.
 * <p>
 * A setting changed over wood that cannot become the new one hands that wood down, as the Powered Crafter does stock
 * its pattern no longer uses.
 */
public class WoodcutterBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int GEAR = 2;
    public static final int FE_PER_TICK = 10;
    public static final int TICKS_PER_PIECE = 20;
    public static final int CAPACITY = 10_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    private static final int[] FROM_ABOVE_AND_SIDES = {INPUT};
    private static final int[] FROM_BELOW = {OUTPUT};

    /** The shape each kind of wood is cut to (by {@link Woodcutting.Side}); with a {@link #targets} one, that thing's shape. */
    private final Woodcutting.Shape[] shapes = {Woodcutting.Side.LOG.standard(), Woodcutting.Side.PLANKS.standard()};
    /** The one thing each kind is cut to, its wood chosen; null while any wood is cut to its shape. */
    private final @Nullable Item[] targets = new Item[2];
    /** How far through the piece being cut, in ungeared ticks (a piece is done at {@link #job}). */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, OUTPUT, 1).heldWhile(this::holdsOutput);

    public WoodcutterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.WOODCUTTER.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.WOODCUTTER;
    }

    @Override
    public void openScreen(Player player) {
        WoodcutterMenu.open(player, this);
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    public Woodcutting.Shape shape(Woodcutting.Side side) {
        return this.shapes[side.ordinal()];
    }

    public @Nullable Item target(Woodcutting.Side side) {
        return this.targets[side.ordinal()];
    }

    /**
     * Sets what {@code side}'s wood is cut to: {@code shape} of any wood, or with {@code target} that thing alone. The
     * piece in work starts over.
     */
    public void choose(Woodcutting.Side side, Woodcutting.Shape shape, @Nullable Item target) {
        if (this.shapes[side.ordinal()] == shape && this.targets[side.ordinal()] == target) {
            return;
        }
        this.shapes[side.ordinal()] = shape;
        this.targets[side.ordinal()] = target;
        this.progress = 0;
        this.setChanged();
    }

    /** A piece's work: twenty ticks, the server's machine time on it. */
    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS_PER_PIECE));
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, TICKS_PER_PIECE) * this.gear().energy();
    }

    /** The cut {@code stack} gets as it is set now; null for what it does not take, or on a client (which has no table). */
    public Woodcutting.@Nullable Cut cut(ItemStack stack) {
        Woodcutting.Side side = stack.isEmpty() ? null : Woodcutting.Side.of(stack.getItem());
        if (side == null || !(this.level instanceof ServerLevel server)) {
            return null;
        }
        return Woodcutting.of(server.getServer()).cut(stack.getItem(), this.shape(side), this.target(side));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WoodcutterBlockEntity cutter) {
        ServerLevel server = (ServerLevel) level;
        cutter.output.flush(server, pos);
        ItemStack input = cutter.items.get(INPUT);
        Woodcutting.Cut cut = cutter.cut(input);
        if (cut == null) {
            cutter.progress = 0;
            if (!input.isEmpty() && level.getGameTime() % OutputBuffer.BEAT == 0 && !cutter.holdsOutput()) {
                // wood its setting no longer cuts: handed down, a beat at a time while the container below is full;
                // stopped by redstone, it waits, as what it cut does
                cutter.items.set(INPUT, OutputBuffer.handDown(server, pos, input));
                cutter.setChanged();
            }
            cutter.setStatus(cutter.tecIdleOrHeld(cutter.output));
        } else if (input.getCount() < cut.takes()) {
            // a cut of several planks waits for them, its work kept
            cutter.setStatus(cutter.tecIdleOrHeld(cutter.output));
        } else if (!cutter.output.fits(cut.output())) {
            // what it cuts waits for room in the full container below (with none there it is dropped out, as Nookworks')
            cutter.setStatus(cutter.tecOutputWaits());
        } else if (!cutter.redstoneAllows()) {
            cutter.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = cutter.energyPerTick();
            if (cutter.energyStored() < cutter.tickCost(exact)) {
                cutter.setStatus(TecStatus.NO_POWER);
            } else {
                cutter.payTick(exact);
                cutter.setStatus(TecStatus.RUNNING);
                cutter.work(server, pos);
                cutter.setChanged();
            }
        }
        cutter.showLamp(level, pos);
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every piece's worth done cut - so a gear that does a piece
     * and a half a tick cuts three in two ticks - while there is wood left and room for what it gives. What it could not
     * use waits at a piece's worth.
     */
    private void work(ServerLevel level, BlockPos pos) {
        int job = job();
        this.progress += this.gear().speed();
        while (this.progress >= job) {
            ItemStack input = this.items.get(INPUT);
            Woodcutting.Cut cut = this.cut(input);
            if (cut == null || input.getCount() < cut.takes() || !this.output.fits(cut.output())) {
                break;
            }
            this.progress -= job;
            input.shrink(cut.takes());
            this.output.store(cut.output());
            dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.WOOD_CUT, cut.output().getCount());
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
    }

    /** Another item clicked in over the piece being cut starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == INPUT) {
            this.progress = 0;
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, job());
    }

    @Override
    public int guiProgressMax() {
        return job();
    }

    /** What {@code side}'s wood is cut to, for its Jade line: the one thing's name, or the shape's. */
    public Component product(Woodcutting.Side side) {
        Item target = this.target(side);
        return target != null ? new ItemStack(target).getHoverName() : Component.translatable(this.shape(side).translationKey());
    }

    /** Its status, what logs and planks are cut to, and the gear fitted in it. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        for (Woodcutting.Side side : Woodcutting.Side.values()) {
            lines.accept(Component.translatable("gui.nooktech.jade.woodcutter." + side.key(), this.product(side)).withColor(TecText.QUIET));
        }
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> this.cut(stack) != null;
            case GEAR -> SpeedGear.of(stack) != null;
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot == OUTPUT;
    }

    /** Broken, it drops what it kept back for want of room, with its slots. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putDouble("progress", this.progress);
        for (Woodcutting.Side side : Woodcutting.Side.values()) {
            // kept only where it is not as it came, so a Woodcutter never set saves nothing of it
            if (this.shape(side) != side.standard()) {
                output.putString(side.key() + "_shape", this.shape(side).key());
            }
            if (this.target(side) != null) {
                output.putString(side.key() + "_item", BuiltInRegistries.ITEM.getKey(this.target(side)).toString());
            }
        }
        this.output.save(output);
    }

    private static @Nullable Item item(String key) {
        Identifier id = Identifier.tryParse(key);
        Item item = id == null || key.isEmpty() ? Items.AIR : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        return item == Items.AIR ? null : item;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        double progress = input.getDoubleOr("progress", 0);
        this.progress = Double.isFinite(progress) ? Math.max(0, progress) : 0; // damaged data: NaN passed Math.max, and it stopped for good
        for (Woodcutting.Side side : Woodcutting.Side.values()) {
            Woodcutting.Shape shape = Woodcutting.Shape.byKey(input.getStringOr(side.key() + "_shape", ""));
            this.shapes[side.ordinal()] = shape == null || side == Woodcutting.Side.PLANKS && shape.logOnly() ? side.standard() : shape;
            this.targets[side.ordinal()] = item(input.getStringOr(side.key() + "_item", ""));
        }
        // one saved before logs and planks were set apart (cut_shape, cut_item): its shape where it is cut from
        Woodcutting.Shape before = Woodcutting.Shape.byKey(input.getStringOr("cut_shape", ""));
        if (before != null) {
            Woodcutting.Side side = before.logOnly() ? Woodcutting.Side.LOG : Woodcutting.Side.PLANKS;
            this.shapes[side.ordinal()] = before;
            this.targets[side.ordinal()] = item(input.getStringOr("cut_item", ""));
        }
        this.output.load(input);
    }
}
