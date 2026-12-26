package dev.nooktech.pump;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineInfo;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.mixin.JobProgressAccess;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.UpgradeContainer;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.RedstoneMode;
import net.minecraft.world.Container;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Nookworks' Water Pump as the add-on's machine screen reads it ({@link WaterPumpMenu}; the user, 2026-12-06: 「揚水ポンプは
 * NWはそのままで、Tec入れた時だけＧＵＩつく形でいいよ」): Nookworks gives it no screen, so it says nothing of itself to one -
 * this says it for it, live from the pump each time the menu syncs. Its one slot the speed gear's fitting (the add-on's
 * attachment, as on every geared machine of Nookworks'); its power and what a working tick draws, its gear's pace and
 * power through Nookworks' own figures as its tick asks them; how far its bucket is along; its water tank, the pump's
 * own, drawn from by hand in the Liquid tab (nothing poured in: only the pump fills it); its status in Nookworks' words;
 * its redstone mode, Nookworks' own setting.
 */
public final class PumpInfo implements TecMachineInfo {
    private final WaterPumpBlockEntity pump;
    private final UpgradeContainer fitting;

    public PumpInfo(WaterPumpBlockEntity pump) {
        this.pump = pump;
        this.fitting = new UpgradeContainer(pump);
    }

    public WaterPumpBlockEntity pump() {
        return this.pump;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.WATER_PUMP;
    }

    @Override
    public Container slots() {
        return this.fitting;
    }

    @Override
    public int guiEnergy() {
        return this.pump.guiEnergy();
    }

    @Override
    public int guiEnergyCapacity() {
        return this.pump.guiEnergyCapacity();
    }

    /**
     * What a working tick draws: Nookworks' 10 FE/t, times its gear's power (a Velarium one's x32: 320), as the pump pays
     * it - a bucket's power shared among the whole ticks the workTime setting makes of its twenty.
     */
    @Override
    public int guiEnergyRate() {
        int[] rate = {0};
        MachineContext.run(this.pump, () -> rate[0] = MachineTuning.workEnergy(WaterPumpBlockEntity.FE_PER_TICK, WaterPumpBlockEntity.TICKS));
        return rate[0];
    }

    @Override
    public int guiProgress() {
        return ((JobProgressAccess) this.pump).nooktech$progress();
    }

    /** A bucket's ticks, as its tick has chosen them with its gear (upgrade.GearPace): 20, down to one or two at x16. */
    @Override
    public int guiProgressMax() {
        int[] ticks = {0};
        MachineContext.run(this.pump, () -> ticks[0] = MachineTuning.time(WaterPumpBlockEntity.TICKS));
        return ticks[0];
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.WATER, this.pump.stored(), WaterPumpBlockEntity.TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.pump.fluidHandler() : null;
    }

    @Override
    public TecStatus machineStatus() {
        return TecStatus.of(this.pump.guiStatus());
    }

    @Override
    public RedstoneMode redstoneMode() {
        return this.pump.redstoneMode();
    }

    @Override
    public void setRedstoneMode(RedstoneMode mode) {
        this.pump.setRedstoneMode(mode);
    }
}
