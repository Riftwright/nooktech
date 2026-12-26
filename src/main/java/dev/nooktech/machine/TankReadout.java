package dev.nooktech.machine;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecFluids;
import dev.nooktech.tank.LargeExperienceTankBlockEntity;
import dev.nooktech.transport.CoordinateTransporterBlockEntity;
import dev.nooktech.transport.TransporterExitBlockEntity;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.machine.GeneratorBlockEntity;
import dev.nookworks.mercury.StirringTankBlockEntity;
import dev.nookworks.oil.OilFluids;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A block's tanks as Jade is told of them (compat.jade.TecJadePlugin; kept apart from it, which loads only with Jade, so
 * a test reads it). Left to itself Jade reads a block's liquid handler and draws every tank with nothing in it as one
 * nameless bar, "Empty 1,000mB" on a Fishing Machine that has caught nothing, "Empty 21,000mB" on a Stirring Tank (the
 * play-through of 2026-12-14; the user, 2026-12-22). A tank that takes one liquid is told by that liquid's name with
 * nothing in it too; a tank that takes any liquid is not told of while it is empty, nor one whose block says in its own
 * line that it is empty.
 */
public final class TankReadout {
    /** A tank told of: the liquid in it, or the one it takes; how much, of how much (mB). */
    public record Tank(Fluid fluid, long amount, long capacity) {}

    /**
     * The tanks of {@code entity} to tell of: null where it is not for the add-on to say (Jade reads the block's own
     * handler, as it did), an empty list where there is nothing to show.
     */
    public static @Nullable List<Tank> of(@Nullable BlockEntity entity) {
        if (entity instanceof TecMachineInfo info && !info.guiTanks().isEmpty()) {
            // a machine's tanks as its screen has them, each of one kind
            List<TecMachineInfo.TecTank> tanks = info.guiTanks();
            List<Tank> shown = new ArrayList<>();
            for (int i = 0; i < tanks.size(); i++) {
                TecMachineInfo.TecTank tank = tanks.get(i);
                shown.add(new Tank(held(info.gaugeTank(i), TecTanks.liquid(tank.kind())), tank.amount(), tank.capacity()));
            }
            return shown;
        }
        // a Large Experience Tank says "Empty (holds 256,000 mB)" in a line of its own: no bar beside that
        if (entity instanceof LargeExperienceTankBlockEntity tank) {
            return empty(tank.columnHandler()) ? List.of() : null;
        }
        // and a Lava Tank the same
        if (entity instanceof dev.nooktech.lava.LavaTankBlockEntity tank) {
            return empty(tank.columnHandler()) ? List.of() : null;
        }
        if (entity instanceof GeneratorBlockEntity generator && entity instanceof GeneratorLava.Held held && GeneratorLava.offered()) {
            // the Generator's own tank takes oil or biodiesel - told of while it holds either - then the add-on's lava tank
            // (mixin.GeneratorMixin): one handler holds both, so Jade is told of both here or of neither
            List<Tank> shown = new ArrayList<>();
            if (generator.fuelStored() > 0) {
                shown.add(new Tank(held(generator.gaugeTank(0), OilFluids.SOURCE.get()), generator.fuelStored(), GeneratorBlockEntity.FUEL_TANK));
            }
            shown.add(new Tank(Fluids.LAVA, held.nooktech$lavaStored(), GeneratorLava.TANK));
            return shown;
        }
        if (entity instanceof StirringTankBlockEntity stirring && entity instanceof SoulStirring.Held held) {
            // Nookworks' four in its screen's order, then the add-on's two (mixin.StirringTankMixin): one handler holds
            // all six, so Jade is told of all of them here or of none
            return List.of(new Tank(Fluids.WATER, stirring.waterStored(), StirringTankBlockEntity.WATER_TANK),
                    new Tank(OilFluids.BIODIESEL.get(), stirring.biodieselStored(), StirringTankBlockEntity.BIODIESEL_TANK),
                    new Tank(OilFluids.SOURCE.get(), stirring.oilStored(), StirringTankBlockEntity.OIL_TANK),
                    new Tank(OilFluids.METHANOL.get(), stirring.methanolStored(), StirringTankBlockEntity.METHANOL_TANK),
                    new Tank(TecFluids.CREOSOTE_OIL.get(), held.nooktech$soulStored(SoulStirring.CREOSOTE), SoulStirring.TANK),
                    new Tank(ExperienceFluids.SOURCE.get(), held.nooktech$soulStored(SoulStirring.EXPERIENCE), SoulStirring.TANK));
        }
        // the Coordinate Transporter's tank takes whatever liquid comes: nothing to name while it is empty
        if (entity instanceof CoordinateTransporterBlockEntity transporter) {
            return empty(transporter.intakeTank()) ? List.of() : null;
        }
        if (entity instanceof TransporterExitBlockEntity exit) {
            return empty(exit.exitTank()) ? List.of() : null;
        }
        return null;
    }

    /** The liquid in {@code tank}, or {@code kind}'s own with nothing in it (the Dye Works' methanol may be any mod's). */
    private static Fluid held(@Nullable ResourceHandler<FluidResource> tank, Fluid kind) {
        if (tank != null) {
            for (int i = 0; i < tank.size(); i++) {
                if (tank.getAmountAsLong(i) > 0 && !tank.getResource(i).isEmpty()) {
                    return tank.getResource(i).getFluid();
                }
            }
        }
        return kind;
    }

    private static boolean empty(ResourceHandler<FluidResource> tank) {
        for (int i = 0; i < tank.size(); i++) {
            if (tank.getAmountAsLong(i) > 0) {
                return false;
            }
        }
        return true;
    }

    private TankReadout() {}
}
