package dev.nooktech.mixin;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nooktech.machine.GeneratorLava;
import dev.nooktech.upgrade.GeneratorFuel;
import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineBlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import dev.nookworks.machine.GeneratorBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;

/**
 * A geared Generator burns its fuel faster, by the generators' own fuel table (Upgrades.GENERATOR_FUEL): what it lights (a coal, a bottle, a gulp from
 * its tank) lasts that many times shorter, while it makes that many times its power by the speed column
 * (MachineTuningMixin's {@code generated}). It is lit only from {@code startBurning}, its burn time 0 before.
 * <p>
 * And it takes lava as a liquid (the user, 2026-12-26; machine.GeneratorLava): a tank of the add-on's beside its own
 * liquid fuel, reached by a pipe at any side through the block's fluid capability, saved with it and kept in its item,
 * and burnt a gulp at a time when nothing in its slot or its own tank burns. Its way in and its bar are there only where
 * Nookworks has room on the Generator's screen for the bar.
 */
@Mixin(GeneratorBlockEntity.class)
abstract class GeneratorMixin implements GeneratorFuel, GeneratorLava.Held {
    @Shadow
    private int burnTime;
    @Shadow
    private int burnTotal;
    /**
     * The fuel factor the fire burning now was lit under (1 for none). Saved beside the fire's ticks: unsaved, a fire lit
     * geared came back as lit plain, and its first tick "regeared" it, a twentieth of what was left kept (the 2026-10-29
     * review).
     */
    @Unique
    private double nooktech$litFuel = 1.0;
    /** The add-on's lava tank (machine.GeneratorLava): lava in by pipe from any side, none out. */
    @Unique
    private final FluidStacksResourceHandler nooktech$lava = Tanks.tank(GeneratorLava.TANK, GeneratorLava::holds, true, false,
            () -> ((GeneratorBlockEntity) (Object) this).setChanged());
    /** The Generator's own tank with ours after it, as Nookworks' handler was first asked for. */
    @Unique
    private ResourceHandler<FluidResource> nooktech$tanks;
    @Unique
    private ResourceHandler<FluidResource> nooktech$tanksOf;

    @Override
    public FluidStacksResourceHandler nooktech$lavaTank() {
        return this.nooktech$lava;
    }

    /**
     * A pipe at any side reaches the lava tank after the Generator's own (its fluid capability asks this), where the
     * Generator's screen has room for its bar.
     */
    @ModifyReturnValue(method = "fluidHandler()Lnet/neoforged/neoforge/transfer/ResourceHandler;", at = @At("RETURN"))
    private ResourceHandler<FluidResource> nooktech$withLava(ResourceHandler<FluidResource> own) {
        if (!GeneratorLava.offered()) {
            return own;
        }
        if (this.nooktech$tanksOf != own) {
            this.nooktech$tanksOf = own;
            this.nooktech$tanks = new CombinedResourceHandler<>(own, this.nooktech$lava);
        }
        return this.nooktech$tanks;
    }

    /** Saved with the Generator, under our name. */
    @Inject(method = "saveAdditional(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void nooktech$saveLava(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
        if (this.nooktech$lava.getAmountAsInt(0) > 0) {
            this.nooktech$lava.serialize(output.child("nooktech_lava"));
        }
    }

    @Inject(method = "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void nooktech$loadLava(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        input.child("nooktech_lava").ifPresentOrElse(this.nooktech$lava::deserialize, () -> Tanks.set(this.nooktech$lava, Fluids.LAVA, 0));
    }

    /** And kept in its item when it is broken, with its liquid fuel. */
    @Inject(method = "heldFluids(Ljava/util/function/Consumer;)V", at = @At("RETURN"))
    private void nooktech$heldLava(Consumer<FluidStack> out, CallbackInfo ci) {
        out.accept(Tanks.held(this.nooktech$lava));
    }

    @Inject(method = "restoreFluid(Lnet/neoforged/neoforge/fluids/FluidStack;)V", at = @At("HEAD"), cancellable = true)
    private void nooktech$restoreLava(FluidStack fluid, CallbackInfo ci) {
        if (Tanks.restore(this.nooktech$lava, fluid)) {
            ci.cancel();
        }
    }

    /** The gear changed under a burning fire: what is left of it burns at the new gear's rate, its worth kept. */
    @Override
    public void nooktech$regear(double fuel) {
        if (fuel != this.nooktech$litFuel && this.burnTime > 0) {
            this.burnTime = Math.max(1, (int) Math.round(this.burnTime * this.nooktech$litFuel / fuel));
            this.burnTotal = Math.max(this.burnTime, (int) Math.round(this.burnTotal * this.nooktech$litFuel / fuel));
        }
        this.nooktech$litFuel = fuel;
    }

    /** Each tick, before it burns: a gear fitted or taken out since its fire was lit rescales the fire. */
    @Inject(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/GeneratorBlockEntity;)V",
            at = @At("HEAD"))
    private static void nooktech$regearEachTick(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, GeneratorBlockEntity gen, CallbackInfo ci) {
        if (!level.isClientSide()) {
            ((GeneratorFuel) gen).nooktech$regear(Upgrades.generatorFuel(Upgrades.factor(gen).speed()));
        }
    }

    @Inject(method = "saveAdditional(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void nooktech$saveLitFuel(net.minecraft.world.level.storage.ValueOutput output, CallbackInfo ci) {
        if (this.nooktech$litFuel != 1.0) {
            output.putDouble("nooktech_lit_fuel", this.nooktech$litFuel);
        }
    }

    @Inject(method = "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void nooktech$loadLitFuel(net.minecraft.world.level.storage.ValueInput input, CallbackInfo ci) {
        this.nooktech$litFuel = input.getDoubleOr("nooktech_lit_fuel", 1.0);
    }

    /** A coal about to be lit, scrubbed by a Desulfurizer on top if there is one (DesulfurizerBlockEntity). */
    @Inject(method = "startBurning(Lnet/minecraft/server/level/ServerLevel;)V", at = @At("HEAD"))
    private void nooktech$scrub(ServerLevel level, CallbackInfo ci) {
        GeneratorBlockEntity generator = (GeneratorBlockEntity) (Object) this;
        dev.nooktech.steel.DesulfurizerBlockEntity.scrub(level, generator.getBlockPos(), generator.getItem(0));
    }

    @Inject(method = "startBurning(Lnet/minecraft/server/level/ServerLevel;)V", at = @At("RETURN"))
    private void nooktech$burnsFaster(ServerLevel level, CallbackInfo ci) {
        if (this.burnTime <= 0) {
            // nothing in its slot burns and its own tank is dry: a gulp of the lava in ours, lit as its oil is and
            // geared below as anything it lights
            int lava = this.nooktech$lava.getAmountAsInt(0);
            int gulp = Math.min(GeneratorLava.GULP, lava);
            if (gulp > 0) {
                Tanks.set(this.nooktech$lava, Fluids.LAVA, lava - gulp);
                this.burnTime = gulp * GeneratorLava.TICKS_PER_MB;
                this.burnTotal = this.burnTime;
                ((GeneratorBlockEntity) (Object) this).setChanged();
            }
        }
        double fuel = Upgrades.generatorFuel(MachineContext.factor().speed());
        if (fuel > 1.0 && this.burnTime > 0) {
            this.burnTime = Math.max(1, (int) Math.round(this.burnTime / fuel));
            this.burnTotal = this.burnTime;
        }
        this.nooktech$litFuel = fuel;
    }

    /**
     * What it sends out each tick is taken through its energy as the world sees it (BoostedEnergy), not its bare store:
     * the bare store gives its plain limit a call, so a velarium gear's output stopped short of a lone receiver.
     */
    @ModifyArg(method = "serverTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/nookworks/machine/GeneratorBlockEntity;)V",
            at = @At(value = "INVOKE", target = "Ldev/nookworks/machine/MachineIO;pushEnergy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/neoforged/neoforge/transfer/energy/EnergyHandler;I)I"),
            index = 2)
    private static EnergyHandler nooktech$sendGeared(EnergyHandler store) {
        return MachineContext.current() instanceof MachineBlockEntity machine ? machine.energy() : store;
    }
}
