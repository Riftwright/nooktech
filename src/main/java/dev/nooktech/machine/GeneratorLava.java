package dev.nooktech.machine;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nookworks.machine.GaugePouring;
import dev.nookworks.machine.GeneratorBlockEntity;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.menu.tab.LiquidTab;
import dev.nookworks.oil.OilFluids;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * Lava as a liquid in Nookworks' Generator, which the add-on gives it (mixin.GeneratorMixin): a tank of its own beside the
 * Generator's liquid fuel, filled by a Lava Pipe - or by the bucket in its Liquids tab - and burnt a gulp at a time when
 * nothing in its fuel slot or its liquid fuel burns. The user, 2026-12-26: 「溶岩用のパイプとタンク、普通の発電機に溶岩が
 * 液体として入る、という機能だけ作ろう。」 Nookworks alone is as it was, a Lava Bucket in its fuel slot (「NWでは溶岩用の
 * タンクやパイプないから、バケツでいいし溶岩用の液体バーは要らないでしょ?」): the tank, its way in and its burning are the
 * add-on's, and Nookworks only makes room on the screen for its bar (its MachineLayout#addTanks, the release after 1.16.2).
 */
public final class GeneratorLava {
    /** The lava tank's size, in mB: the Generator's own liquid fuel tank's. */
    public static final int TANK = GeneratorBlockEntity.FUEL_TANK;
    /**
     * Ticks a millibucket burns: a bucket by pipe burns as long as a Lava Bucket in the fuel slot does (20,000 ticks, the
     * game's own figure for a furnace).
     */
    public static final int TICKS_PER_MB = 20;
    /** What it takes at once, in mB, as the Generator gulps its oil. */
    public static final int GULP = GeneratorBlockEntity.GULP;
    /** What a millibucket gives at x1, in FE: less than the Arc Furnace spends melting it (steel.ArcMelting#FE_PER_MB). */
    public static final int FE_PER_MB = TICKS_PER_MB * GeneratorBlockEntity.FE_PER_TICK;

    /** Whether Nookworks made room on the Generator's screen for the tank's bar ({@link #makeRoom}). */
    private static boolean room;

    private GeneratorLava() {}

    /**
     * Asks Nookworks for the room, as the add-on is constructed, on client and server alike: one tank on the right of the
     * Generator's own, pouring in. A Nookworks from before it had any (1.16.2 and older) turns the Generator down, and the
     * Generator then stays as Nookworks has it - no tank that no screen would show.
     */
    public static void makeRoom() {
        try {
            MachineLayout.addTanks(MachineLayout.GENERATOR, List.of(MachineLayout.Flow.IN));
            room = true;
        } catch (IllegalArgumentException older) {
            room = false;
            NookTech.LOGGER.info("This Nookworks has no room on the Generator's screen for a lava tank: it takes lava by the bucket in its fuel slot only");
        }
    }

    /** Whether the Generator has its lava tank: its way in by pipe, its bar, its row in the Liquids tab. */
    public static boolean offered() {
        return room;
    }

    /**
     * What a hand pours into a Generator in its Liquids tab, for the faded hint in that slot: Nookworks' two liquid
     * fuels, and lava.
     */
    public static List<Fluid> poured() {
        return List.of(OilFluids.SOURCE.get(), OilFluids.BIODIESEL.get(), Fluids.LAVA);
    }

    /** Lava and nothing else. */
    public static boolean holds(Fluid fluid) {
        return fluid == Fluids.LAVA;
    }

    /** A Generator with the add-on's lava tank (mixin.GeneratorMixin). */
    public interface Held {
        /** The tank itself. */
        FluidStacksResourceHandler nooktech$lavaTank();

        /** What it holds (mB). */
        default int nooktech$lavaStored() {
            return this.nooktech$lavaTank().getAmountAsInt(0);
        }
    }

    /** A machine screen's menu, which on a Generator's has the lava tank's number in it (mixin.MachineMenuMixin). */
    public interface Shown {
        /** Whether this menu has it. */
        boolean nooktech$lavaShown();

        /** What the tank holds, as the server last said. */
        int nooktech$lavaAmount();
    }

    /**
     * The Generator's tanks as its Liquids tab works them, with the lava tank after Nookworks' own: a Lava Bucket pours
     * into it, an empty bucket fills from it. Everything else is Nookworks' rule, asked as it was.
     */
    public static final class Liquids implements LiquidTab.Tanks {
        private final LiquidTab.Tanks own;
        private final MachineMenu menu;

        public Liquids(LiquidTab.Tanks own, MachineMenu menu) {
            this.own = own;
            this.menu = menu;
        }

        /** Whether {@code menu} is a Generator's, and the Generator has the tank. */
        public static boolean of(MachineMenu menu) {
            return offered() && menu.layout() == MachineLayout.GENERATOR;
        }

        @Override
        public int count() {
            return this.own.count() + 1;
        }

        /** Whether tank {@code tank} of the tab is the lava tank: the one after Nookworks' own. */
        public boolean lava(int tank) {
            return tank == this.own.count();
        }

        private @Nullable FluidStacksResourceHandler handler() {
            BlockEntity machine = this.menu.machine();
            return machine instanceof Held held ? held.nooktech$lavaTank() : null;
        }

        @Override
        public boolean drawable(int tank) {
            return this.lava(tank) ? ((Shown) this.menu).nooktech$lavaAmount() > 0 : this.own.drawable(tank);
        }

        /** Lava is poured in to be burnt: the Generator makes no liquid. */
        @Override
        public boolean makes(int tank) {
            return !this.lava(tank) && this.own.makes(tank);
        }

        @Override
        public boolean takes(ItemStack filled) {
            Fluid fluid = LiquidTab.fluidIn(filled);
            return fluid != null && holds(fluid) || this.own.takes(filled);
        }

        @Override
        public ItemStack draw(int tank, ItemStack empty, boolean simulate) {
            if (!this.lava(tank)) {
                return this.own.draw(tank, empty, simulate);
            }
            FluidStacksResourceHandler handler = this.handler();
            return this.changed(handler == null ? ItemStack.EMPTY : GaugePouring.drawItem(empty, handler, GeneratorLava::holds, simulate), simulate);
        }

        @Override
        public ItemStack pour(ItemStack filled, boolean simulate) {
            Fluid fluid = LiquidTab.fluidIn(filled);
            FluidStacksResourceHandler handler = fluid != null && holds(fluid) ? this.handler() : null;
            ItemStack out = handler == null ? ItemStack.EMPTY : GaugePouring.pourItem(filled, handler, GeneratorLava::holds, simulate);
            return out.isEmpty() ? this.own.pour(filled, simulate) : this.changed(out, simulate);
        }

        @Override
        public boolean pours() {
            return true;
        }

        private ItemStack changed(ItemStack out, boolean simulate) {
            if (!out.isEmpty() && !simulate && this.menu.machine() != null) {
                this.menu.machine().setChanged();
            }
            return out;
        }
    }
}
