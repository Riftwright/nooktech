package dev.nooktech.upgrade;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.machine.PlanterBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.jspecify.annotations.Nullable;

/**
 * Nookworks' Planter with a speed gear (the user, 2026-11-14: 「tec環境では 加速ギアを入れると植え付け範囲と速度が拡張される、
 * みたいな挙動を入れたいな」, then 「あなたの考え通りでいいです」): it plants as much faster as any geared machine works
 * (x2 / x4 / x8 / x16: MachineTuningMixin, through its tick in MachineContext), at its gear's power over its speed a
 * plant, and its field grows a column each side and two rows ahead each step up: 5 by 7, 7 by 9, 9 by 11, 11 by 13
 * (Nookworks' registered reach, PlanterBlockEntity#addReachProvider: planted and outlined alike, its clients told).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class PlanterGears {
    private PlanterGears() {}

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        PlanterBlockEntity.addReachProvider(PlanterGears::reach);
    }

    /** What the gear fitted in {@code planter} adds to its field: a column each side and two rows ahead a step; none for none. */
    static PlanterBlockEntity.@Nullable Reach reach(PlanterBlockEntity planter) {
        if (Upgrades.kindOf(planter) != Upgrades.Kind.GEAR) {
            return null;
        }
        MachineUpgrades fitted = planter.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        SpeedGear gear = fitted == null ? null : SpeedGear.of(fitted.part());
        if (gear == null) {
            return null;
        }
        int step = steps(gear.speed());
        return new PlanterBlockEntity.Reach(step, 2 * step);
    }

    /** A gear's step by its speed: x2 the first, x16 the fourth. */
    public static int steps(double speed) {
        int step = 0;
        for (double at = 2; at <= speed + 1e-9; at *= 2) {
            step++;
        }
        return step;
    }
}
