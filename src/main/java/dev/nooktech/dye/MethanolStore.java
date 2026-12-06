package dev.nooktech.dye;

import dev.nookworks.fluid.Tanks;
import dev.nookworks.oil.OilFluids;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Dye Works' methanol: a tank of one methanol liquid - any mod's, by the {@code c:methanol} fluid tag; Nookworks'
 * {@code nookworks:methanol}, a liquid since its next version (NEEDS_FROM_NOOKWORKS.md section 19), which its Vacuum
 * Distiller's Condenser pushes into the Copper Pipes on its sides and top and its Bottle of Methanol holds {@link #BOTTLE}
 * mB of. Pipes and bottles fill it; nothing draws from it by pipe (the machine's methanol is for its dyes), only a hand at its
 * screen's Liquid tab, as at every machine's. Before, while Nookworks had its methanol as a bottle only, this was a plain count; a
 * Dye Works saved then reads its count into the tank as Nookworks' methanol (DyeWorksBlockEntity's loadAdditional).
 */
public final class MethanolStore {
    /** Any mod's methanol liquid: Nookworks' nookworks:methanol, and its flowing form (only a source goes into the tank). */
    public static final TagKey<Fluid> TAG = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "methanol"));
    /** What a Bottle of Methanol holds: a quarter of a bucket, Nookworks' bottle's measure. */
    public static final int BOTTLE = OilFluids.BOTTLE;

    private MethanolStore() {}

    /** A methanol tank of {@code capacity} mB: filled from outside (a pipe, a bucket), never drawn by a pipe. */
    public static FluidStacksResourceHandler tank(int capacity, Runnable changed) {
        return Tanks.tank(capacity, MethanolStore::holds, true, false, changed);
    }

    /** Whether {@code fluid} is a methanol liquid the tank holds: a source in {@link #TAG}. */
    public static boolean holds(Fluid fluid) {
        return fluid.is(TAG) && (!(fluid instanceof FlowingFluid flowing) || flowing.getSource() == fluid);
    }

    /** Whether {@code resource} is methanol, any mod's. */
    public static boolean isMethanol(FluidResource resource) {
        return !resource.isEmpty() && holds(resource.getFluid());
    }

    /** The methanol a Bottle of Methanol pours in and a glass bottle draws out: Nookworks' own. */
    public static Fluid bottled() {
        return OilFluids.METHANOL.get();
    }
}
