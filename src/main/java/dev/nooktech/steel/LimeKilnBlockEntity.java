package dev.nooktech.steel;

import java.util.List;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecItems;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.ventilation.Ventilation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Lime Kiln (石灰焼成炉): a Limestone Lump burnt into {@link #QUICKLIME} Quicklime, its carbon dioxide given off as it
 * burns and carried along Nookworks' Ducts to the Stirring Tanks at their far ends, which carbonate quicklime slaked in
 * water into calcite only while it comes ({@link KilnGas}; the user, 2026-12-05). A heat machine, as the Sinter Machine:
 * its burners take the power setting. 30 FE/t, {@link #TICKS} ticks a lump - two Stirring Tank jobs, so one kiln keeps
 * one tank at calcite.
 */
public class LimeKilnBlockEntity extends SteelMachineBlockEntity {
    public static final int LIMESTONE = 0;
    public static final int RESULT = 1;
    /** The quicklime a lump burns to: at most two, as a calcite crushes to four powder and a lump is nine of it. */
    public static final int QUICKLIME = 2;
    public static final int FE_PER_TICK = 30;
    /** A lump's burning: its two quicklimes' calcite, at a Stirring Tank's 80 ticks a job. */
    public static final int TICKS = 160;
    private static final int[] IN = {LIMESTONE};
    private static final int[] OUT = {RESULT};
    /** How often the client looks again where its gas comes out, and how long each way out smokes after: Nookworks'. */
    private static final int SMOKE_EVERY = 20;
    /** Not looked yet (since it last lit). */
    private static final long NEVER = Long.MIN_VALUE;

    /** The Stirring Tanks on its ducts, as last found; null till it first burns. Not saved. */
    private List<BlockPos> tanks;
    /** The game time they were found. */
    private long foundAt;
    /** Which of them is offered its gas first, turned each tick. */
    private int turn;
    /** The gas no tank took, as it left its last tick (quicklimes' worth): what the client is not told, a test is. */
    private double letOut;
    /** Client: when it last looked where its gas comes out, and whether that was its own top (nothing joined to it). */
    private long smokeLooked = NEVER;
    private boolean smokesFromTop;

    public LimeKilnBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.LIME_KILN.get(), pos, state, 2, RESULT, 1, -1, FE_PER_TICK);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LimeKilnBlockEntity kiln) {
        SteelMachineBlockEntity.serverTick(level, pos, state, kiln);
        kiln.letOut = 0.0;
        if (kiln.machineStatus() == TecStatus.RUNNING) {
            kiln.breathe((ServerLevel) level, pos);
        }
    }

    /**
     * Client: while it burns, its gas shown coming out where it goes - each open duct end and chimney top it reaches
     * smoking as a range hood's do (Nookworks' Ventilation draws them), or a stream from its own top with nothing joined.
     * The ends of ducts that reach only tanks show nothing. Whether the tanks take it all is the server's: an open end
     * smokes while the kiln burns.
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, LimeKilnBlockEntity kiln) {
        if (!state.getValue(MachineBlockEntity.RUNNING)) {
            kiln.smokeLooked = NEVER;
            return;
        }
        long now = level.getGameTime();
        if (lookDue(now, kiln.smokeLooked)) {
            kiln.smokeLooked = now;
            List<Vec3> out = KilnGas.outlets(level, pos);
            kiln.smokesFromTop = out == null;
            if (out != null) {
                for (Vec3 at : out) {
                    Ventilation.markSmoking(level, at, Ventilation.chimneyOutlet(level, at), SMOKE_EVERY * 2);
                }
            }
        }
        RandomSource random = level.getRandom();
        if (kiln.smokesFromTop && random.nextFloat() < 0.3F) {
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + random.nextGaussian() * 0.1, pos.getY() + 1.02,
                    pos.getZ() + 0.5 + random.nextGaussian() * 0.1, 0.0, 0.04, 0.0);
        }
    }

    /**
     * Whether the client looks again where its gas comes out, at game time {@code now}, having last looked at
     * {@code looked}: at once when it has not looked since it lit, every {@link #SMOKE_EVERY} ticks after, and at once
     * when time was set back. (Not looked was taken from the time, and the sum ran over: it never looked. Public for tests.)
     */
    public static boolean lookDue(long now, long looked) {
        return looked == NEVER || now - looked >= SMOKE_EVERY || now < looked;
    }

    /** Not looked yet, for {@link #lookDue}. Public for tests. */
    public static long notLooked() {
        return NEVER;
    }

    /** A tick's burning given off: as much gas as the quicklime it made this tick, to the tanks on its ducts. */
    private void breathe(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        if (this.tanks == null || now - this.foundAt >= KilnGas.MEMORY) {
            this.tanks = KilnGas.tanks(level, pos);
            this.foundAt = now;
        }
        double gas = this.factor().speed() * QUICKLIME / this.job();
        if (this.tanks.isEmpty()) {
            this.letOut = gas;
            return;
        }
        this.turn = Math.floorMod(this.turn + 1, this.tanks.size());
        this.letOut = KilnGas.give(level, this.tanks, this.turn, gas);
    }

    /** The gas no tank took in its last tick (quicklimes' worth). Public for tests. */
    public double letOut() {
        return this.letOut;
    }

    /** Looks for the tanks on its ducts again at its next tick (tests: a duct laid or taken away). */
    public void forgetTanks() {
        this.tanks = null;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.LIME_KILN;
    }

    @Override
    protected int ticks() {
        return TICKS;
    }

    @Override
    protected int fePerTick() {
        return FE_PER_TICK;
    }

    @Override
    protected List<ItemStack> results() {
        if (!this.items.get(LIMESTONE).is(TecItems.LIMESTONE_LUMP.get())) {
            return null;
        }
        return List.of(new ItemStack(TecItems.QUICKLIME.get(), QUICKLIME));
    }

    @Override
    protected void consume(ServerLevel level) {
        this.items.get(LIMESTONE).shrink(1);
    }

    public static boolean takes(int slot, ItemStack stack) {
        return slot == LIMESTONE && stack.is(TecItems.LIMESTONE_LUMP.get());
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUT : IN;
    }
}
