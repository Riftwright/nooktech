package dev.nooktech.machine;

import org.jspecify.annotations.Nullable;

import dev.nooktech.dye.MethanolStore;
import dev.nooktech.registry.TecFluids;
import dev.nookworks.machine.GaugePouring;
import dev.nookworks.machine.GuiTank;
import dev.nookworks.menu.tab.LiquidTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * One of the add-on's machines' tanks as its screen's Liquid tab works them (Nookworks' LiquidTab, the user's design of
 * 2026-11-08: a bucket or bottle filled from the machine or poured into it by hand, about a second each): one for each
 * gauge, in the gauges' order, by the rule of Nookworks' own machines (dev.nookworks.machine.MachineLiquids), so the two
 * mods' tabs work alike (the user: 「そこと基準がずれると、UI的に使いにくい」). A filled bucket or bottle pours only into a
 * tank its screen shows flowing in - a machine takes its inputs, not what it makes (the Tar Still's coal tar, not its
 * creosote oil or benzene; the Dye Works' benzene and methanol; the Enchanter's, the Enchantment Extractor's experience;
 * the Auto Brewer's water); an empty one fills from any tank that holds liquid, an input drawn back as well as what it
 * makes (the Centrifuge's vegetable oil, the Coke Oven's coal tar, the Fishing Machine's experience). A machine with no
 * tank flowing in shows no bottom slot ({@link #pours}).
 * <p>
 * What each tank holds is read off the menu's numbers, which the server reads live and the client is sent, so the bottom
 * slot's rule is the same on both sides. The tank worked is the machine's own (TecMachineInfo#gaugeTank), by hand past
 * the rules that keep a pipe one way, by Nookworks' GaugePouring: water, experience, vegetable oil and methanol as
 * Nookworks' gauges hold them, the add-on's coal tar, creosote oil and benzene by their own liquids; bottles by
 * Nookworks' bottle table (where the add-on registers its own: TecFluids.Setup), 250 mB.
 */
public final class TecTanks implements LiquidTab.Tanks {
    private final TecMachineMenu menu;

    public TecTanks(TecMachineMenu menu) {
        this.menu = menu;
    }

    @Override
    public int count() {
        return Math.min(this.menu.layout().shownTanks().size(), LiquidTab.MAX_TANKS);
    }

    private TecLayout.Flow flow(int tank) {
        return tank >= 0 && tank < this.count() ? this.menu.layout().shownTanks().get(tank).flow() : TecLayout.Flow.NONE;
    }

    /** Whether tank {@code tank} is filled from a bucket or bottle (shown flowing in). */
    public boolean poursInto(int tank) {
        return this.flow(tank) == TecLayout.Flow.IN;
    }

    /** Whether tank {@code tank} fills a bucket or bottle: any tank of liquid, flowing in or out, as on Nookworks' machines. */
    public boolean drawsFrom(int tank) {
        return this.flow(tank) != TecLayout.Flow.NONE;
    }

    /** Only a machine with a tank shown flowing in takes anything (not the Centrifuge, the Coke Oven, the Fishing Machine). */
    @Override
    public boolean pours() {
        return this.menu.layout().shownTanks().stream().anyMatch(tank -> tank.flow() == TecLayout.Flow.IN);
    }

    @Override
    public boolean drawable(int tank) {
        return this.drawsFrom(tank) && this.menu.tankAmount(tank) > 0;
    }

    /**
     * A tank shown flowing out holds what the machine makes: until the player picks one, the top slot draws from such a
     * tank first (the user, 2026-12-22: a Tar Still's tab opened on its coal tar, what was put in), as Nookworks' own tab.
     */
    @Override
    public boolean makes(int tank) {
        return this.flow(tank) == TecLayout.Flow.OUT;
    }

    @Override
    public boolean takes(ItemStack filled) {
        Fluid fluid = LiquidTab.fluidIn(filled);
        if (fluid == null) {
            return false;
        }
        for (int i = 0; i < this.count(); i++) {
            if (this.poursInto(i) && holds(this.menu.tankKind(i), fluid)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack draw(int tank, ItemStack empty, boolean simulate) {
        if (!this.drawsFrom(tank)) {
            return ItemStack.EMPTY;
        }
        ResourceHandler<FluidResource> handler = this.handler(tank);
        TankKind kind = this.menu.tankKind(tank);
        ItemStack out = handler == null ? ItemStack.EMPTY : GaugePouring.drawItem(empty, handler, fluid -> holds(kind, fluid), simulate);
        return this.changed(out, simulate);
    }

    @Override
    public ItemStack pour(ItemStack filled, boolean simulate) {
        for (int i = 0; i < this.count(); i++) {
            if (!this.poursInto(i)) {
                continue;
            }
            ResourceHandler<FluidResource> handler = this.handler(i);
            TankKind kind = this.menu.tankKind(i);
            ItemStack out = handler == null ? ItemStack.EMPTY : GaugePouring.pourItem(filled, handler, fluid -> holds(kind, fluid), simulate);
            if (!out.isEmpty()) {
                return this.changed(out, simulate);
            }
        }
        return ItemStack.EMPTY;
    }

    private ItemStack changed(ItemStack out, boolean simulate) {
        if (!out.isEmpty() && !simulate && this.menu.machine() != null) {
            this.menu.machine().setChanged();
        }
        return out;
    }

    /** The tank behind gauge {@code tank}: the machine's own, or none on a client (which never works one). */
    private @Nullable ResourceHandler<FluidResource> handler(int tank) {
        TecMachineInfo info = this.menu.info();
        return info != null ? info.gaugeTank(tank) : null;
    }

    /** Whether a tank of {@code kind} holds {@code fluid}: what may be poured into it by hand, and drawn out of it. */
    public static boolean holds(TankKind kind, Fluid fluid) {
        return switch (kind) {
            case WATER -> GaugePouring.holds(GuiTank.Kind.WATER, fluid);
            case EXPERIENCE -> GaugePouring.holds(GuiTank.Kind.EXPERIENCE, fluid);
            case VEGETABLE_OIL -> GaugePouring.holds(GuiTank.Kind.VEGETABLE_OIL, fluid);
            // the Dye Works' methanol: any mod's, as by pipe (MethanolStore)
            case METHANOL -> MethanolStore.holds(fluid);
            case COAL_TAR -> fluid.isSame(TecFluids.COAL_TAR.get());
            case CREOSOTE_OIL -> fluid.isSame(TecFluids.CREOSOTE_OIL.get());
            case BENZENE -> fluid.isSame(TecFluids.BENZENE.get());
            case LAVA -> fluid.isSame(net.minecraft.world.level.material.Fluids.LAVA);
        };
    }

    /**
     * A machine's liquid pushed out into {@code there} beside it, {@code rate} mB a tick of the {@code stored} it holds:
     * what went. What takes whole buckets or nothing - a cauldron - is asked again with all it holds, as Nookworks' own
     * machines ask (its Tanks.wouldTake, tools-trial f86c4f65), so an empty cauldron beside the Tar Still or the
     * Centrifuge fills as beside a Nookworks machine.
     */
    public static int push(ResourceHandler<FluidResource> there, FluidResource liquid, int stored, int rate) {
        int sent = dev.nookworks.experience.Move.insert(there, liquid, Math.min(rate, stored));
        if (sent == 0 && stored > rate && dev.nookworks.fluid.Tanks.wouldTake(there, liquid, stored)) {
            sent = dev.nookworks.experience.Move.insert(there, liquid, stored);
        }
        return sent;
    }

    /** The liquid a bucket or bottle of what a tank of {@code kind} holds is filled with, for the screen's hints. */
    public static Fluid liquid(TankKind kind) {
        return switch (kind) {
            case WATER -> net.minecraft.world.level.material.Fluids.WATER;
            case EXPERIENCE -> dev.nookworks.experience.ExperienceFluids.SOURCE.get();
            case VEGETABLE_OIL -> dev.nookworks.oil.OilFluids.SOURCE.get();
            case METHANOL -> MethanolStore.bottled();
            case COAL_TAR -> TecFluids.COAL_TAR.get();
            case CREOSOTE_OIL -> TecFluids.CREOSOTE_OIL.get();
            case BENZENE -> TecFluids.BENZENE.get();
            case LAVA -> net.minecraft.world.level.material.Fluids.LAVA;
        };
    }
}
