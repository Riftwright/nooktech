package dev.nooktech.mixin;

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nooktech.machine.Renewables;
import dev.nooktech.machine.SoulStirring;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecFluids;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.mercury.MercuryMachineBlockEntity;
import dev.nookworks.mercury.StirringTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * Nookworks' Stirring Tank stirs the add-on's stone and sulfur (the user, 2026-10-28; {@link Renewables.Stir}): gravel
 * with magma cream into Nether Grit, Nether Grit with sulfur dust and water into End Gravel, gunpowder washed with water
 * down to its sulfur. The input in its input slot, a catalyst in its catalyst slot serving several jobs as its caustic
 * soda does (each catalyst counted apart, TecAttachments.MAGMA_LEFT and SULFUR_LEFT, so swapping one for the other loses
 * neither), the water from its water tank, piped in as for its mud; its power and pace as its mud's. Extends the tank's
 * own superclass for its protected parts (never constructed).
 * <p>
 * And sand into soul sand, dirt into soul soil, with creosote oil and liquid experience out of two tanks the add-on gives
 * it (the user, 2026-11-23; {@link SoulStirring}): the tanks themselves, saved and kept in its item, and reached by a
 * pipe at any side. And quicklime with water into calcite, only while a Lime Kiln's carbon dioxide comes to it along
 * Nookworks' Ducts (the user, 2026-12-05; steel.KilnGas).
 */
@Mixin(StirringTankBlockEntity.class)
abstract class StirringTankMixin extends MercuryMachineBlockEntity implements SoulStirring.Held {
    @Shadow
    @Final
    private FluidStacksResourceHandler water;

    /** The add-on's two tanks (machine.SoulStirring): creosote oil and liquid experience, in by pipe from any side. */
    @Unique
    private final FluidStacksResourceHandler nooktech$creosote = Tanks.tank(SoulStirring.TANK,
            fluid -> SoulStirring.holds(SoulStirring.CREOSOTE, fluid), true, false, this::setChanged);
    @Unique
    private final FluidStacksResourceHandler nooktech$experience = Tanks.tank(SoulStirring.TANK,
            fluid -> SoulStirring.holds(SoulStirring.EXPERIENCE, fluid), true, false, this::setChanged);
    /** The block's tanks with ours after them, as each of Nookworks' two handlers (the sides', the top's) was first asked for. */
    @Unique
    private ResourceHandler<FluidResource> nooktech$sides;
    @Unique
    private ResourceHandler<FluidResource> nooktech$sidesOf;
    @Unique
    private ResourceHandler<FluidResource> nooktech$top;
    @Unique
    private ResourceHandler<FluidResource> nooktech$topOf;

    @Override
    public FluidStacksResourceHandler nooktech$soulTank(int which) {
        return which == SoulStirring.CREOSOTE ? this.nooktech$creosote : this.nooktech$experience;
    }

    /**
     * A pipe at any side reaches the two tanks after Nookworks' own (its fluid capability asks this): creosote oil and
     * liquid experience in, as its water and oil. Only while they are to be had.
     */
    @ModifyReturnValue(method = "fluidHandler(Lnet/minecraft/core/Direction;)Lnet/neoforged/neoforge/transfer/ResourceHandler;", at = @At("RETURN"))
    private ResourceHandler<FluidResource> nooktech$withSoulTanks(ResourceHandler<FluidResource> own, Direction side) {
        if (side == Direction.UP) {
            if (this.nooktech$topOf != own) {
                this.nooktech$topOf = own;
                // what comes into ours from above makes the top a feed too, as Nookworks' own tanks' does (its fromAbove):
                // unnoted, biodiesel was pushed up into the creosote line once that ran empty (r2, Gemini C-03)
                ResourceHandler<FluidResource> ours = Tanks.noting(
                        new CombinedResourceHandler<>(this.nooktech$creosote, this.nooktech$experience), transaction -> {
                            if (!this.topFeeds) {
                                this.topFeedsJournal.updateSnapshots(transaction);
                                this.topFeeds = true;
                            }
                        });
                this.nooktech$top = new CombinedResourceHandler<>(own, ours);
            }
            return this.nooktech$top;
        }
        if (this.nooktech$sidesOf != own) {
            this.nooktech$sidesOf = own;
            this.nooktech$sides = new CombinedResourceHandler<>(own, this.nooktech$creosote, this.nooktech$experience);
        }
        return this.nooktech$sides;
    }

    /** Saved with the tank, under our names. */
    @Inject(method = "saveAdditional(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void nooktech$saveSoulTanks(ValueOutput output, CallbackInfo ci) {
        if (this.nooktech$creosote.getAmountAsInt(0) > 0) {
            this.nooktech$creosote.serialize(output.child("nooktech_creosote_oil"));
        }
        if (this.nooktech$experience.getAmountAsInt(0) > 0) {
            this.nooktech$experience.serialize(output.child("nooktech_experience"));
        }
    }

    @Inject(method = "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void nooktech$loadSoulTanks(ValueInput input, CallbackInfo ci) {
        input.child("nooktech_creosote_oil").ifPresentOrElse(this.nooktech$creosote::deserialize,
                () -> Tanks.set(this.nooktech$creosote, TecFluids.CREOSOTE_OIL.get(), 0));
        input.child("nooktech_experience").ifPresentOrElse(this.nooktech$experience::deserialize,
                () -> Tanks.set(this.nooktech$experience, dev.nookworks.experience.ExperienceFluids.SOURCE.get(), 0));
    }

    /** And kept in its item when it is broken, with Nookworks' own liquids. */
    @Inject(method = "heldFluids(Ljava/util/function/Consumer;)V", at = @At("RETURN"))
    private void nooktech$heldSoulTanks(Consumer<FluidStack> out, CallbackInfo ci) {
        out.accept(Tanks.held(this.nooktech$creosote));
        out.accept(Tanks.held(this.nooktech$experience));
    }

    @Inject(method = "restoreFluid(Lnet/neoforged/neoforge/fluids/FluidStack;)V", at = @At("HEAD"), cancellable = true)
    private void nooktech$restoreSoulTanks(FluidStack fluid, CallbackInfo ci) {
        if (Tanks.restore(this.nooktech$creosote, fluid) || Tanks.restore(this.nooktech$experience, fluid)) {
            ci.cancel();
        }
    }

    @Shadow
    public abstract int waterStored();

    @Shadow
    private boolean topFeeds;

    @Shadow
    @Final
    private SnapshotJournal<Boolean> topFeedsJournal;

    /** Whether the job under way is one of the soul jobs: dirt is two jobs' input, and neither takes over the other's work. */
    @Unique
    private boolean nooktech$soulWork;

    private StirringTankMixin() {
        super(null, null, null, 0, 0);
    }

    @Inject(method = "tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V", cancellable = true, at = @At(value = "INVOKE",
            target = "Ldev/nookworks/mercury/StirringTankBlockEntity;pushBiodiesel(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V",
            shift = At.Shift.AFTER))
    private void nooktech$stir(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        ItemStack input = this.items.get(INPUT);
        Renewables.Stir stir = Renewables.Stir.of(input);
        if (stir == null) {
            return;
        }
        int creosote = this.nooktech$creosote.getAmountAsInt(0);
        int experience = this.nooktech$experience.getAmountAsInt(0);
        if (stir == Renewables.Stir.SOUL_SOIL && creosote <= 0 && experience <= 0) {
            if (this.nooktech$soulWork) {
                this.nooktech$soulWork = false;
                this.progress = 0; // soul soil's work is not mud's (r2, Gemini M-02)
            }
            return; // dirt with neither of the two liquids in the tank is Nookworks' mud, as ever
        }
        if (stir.soul() != this.nooktech$soulWork) {
            this.nooktech$soulWork = stir.soul();
            this.progress = 0; // nor mud's soul soil's
        }
        ci.cancel();
        boolean dry = creosote < stir.creosote() || experience < stir.experience();
        ItemStack catalyst = this.items.get(StirringTankBlockEntity.CATALYST);
        Supplier<AttachmentType<Integer>> counter = stir == Renewables.Stir.NETHER_GRIT ? TecAttachments.MAGMA_LEFT : TecAttachments.SULFUR_LEFT;
        int left = stir.catalyst() == null ? 1 : this.getData(counter.get());
        // stopped by redstone Nookworks' flush hands nothing out (its next db2bc0ab), and what waits says so; what waits for
        // another mod's pipe set on the tank is piled, the tank working on while this job's fits with it (its flushFor,
        // as Nookworks' own stirring since its 2df6c585)
        MachineStatus blocked = !this.flushFor(level, pos, java.util.List.of(stir.result())) ? this.outputWaits()
                : input.getCount() < stir.takes() ? MachineStatus.IDLE
                : stir.catalyst() != null && left <= 0 && !catalyst.is(stir.catalyst()) ? MachineStatus.NO_REAGENT
                : dry ? MachineStatus.NO_REAGENT
                : this.waterStored() < stir.water() ? MachineStatus.LOW_WATER : null;
        if (blocked != null) {
            if (blocked == MachineStatus.IDLE || dry && blocked == MachineStatus.NO_REAGENT) {
                this.progress = 0; // short of a liquid it starts over, as Nookworks' biodiesel short of oil
            }
            this.status = blocked;
            return;
        }
        if (!this.redstoneAllows()) {
            this.status = MachineStatus.REDSTONE;
            return;
        }
        if (this.energyStored() < this.jobCost(StirringTankBlockEntity.FE_PER_TICK, StirringTankBlockEntity.TICKS)) {
            this.status = MachineStatus.NO_POWER;
            return;
        }
        // calcite only while a Lime Kiln's gas comes along the ducts (steel.KilnGas): a job's worth of it over the job, a
        // tick's share each tick - none, and it waits where it is (its screen names the gas it waits for)
        if (stir.gassed() && !dev.nooktech.steel.KilnGas.spend(this, 1.0 / dev.nookworks.machine.MachineTuning.time(StirringTankBlockEntity.TICKS))) {
            this.status = MachineStatus.NO_REAGENT;
            return;
        }
        this.status = MachineStatus.RUNNING;
        this.payJob(StirringTankBlockEntity.FE_PER_TICK, StirringTankBlockEntity.TICKS);
        if (++this.progress >= MachineTuning.time(StirringTankBlockEntity.TICKS)) {
            this.progress = 0;
            if (stir.catalyst() != null) {
                if (left <= 0) {
                    catalyst.shrink(1);
                    left = stir.perCatalyst();
                }
                this.setData(counter.get(), left - 1);
            }
            input.shrink(stir.takes());
            if (stir.water() > 0) {
                Tanks.set(this.water, Fluids.WATER, this.waterStored() - stir.water());
            }
            if (stir.soul()) {
                // of whatever each holds: the experience may be another mod's liquid, held as it came
                Tanks.set(this.nooktech$creosote, this.nooktech$creosote.getResource(0).getFluid(), creosote - stir.creosote());
                Tanks.set(this.nooktech$experience, this.nooktech$experience.getResource(0).getFluid(), experience - stir.experience());
            }
            this.addOutput(stir.result());
            this.flush(level, pos);
            if (stir.soul()) { // soul sand or soul soil stirred: the quest book's, for those near
                dev.nooktech.advancement.TecTriggers.didNear(level, pos, dev.nooktech.advancement.TecTriggers.SOUL_STIRRED);
            }
            if (stir.gassed()) { // calcite: the quest book's, for the tank's owner and those near
                dev.nooktech.advancement.TecTriggers.didOwner(level, this.owner(), dev.nooktech.advancement.TecTriggers.CALCITE_STIRRED);
                dev.nooktech.advancement.TecTriggers.didNear(level, pos, dev.nooktech.advancement.TecTriggers.CALCITE_STIRRED);
            }
        }
        this.setChanged();
    }

    /**
     * The stone makings it takes, besides Nookworks' own: on its static rule ({@code takes}), which its slots and its
     * screen's client both ask (Nookworks 1.4's MachineMenu), so a shift-click lands where the server puts it - on the
     * slots alone, the client sent gravel and magma cream across the inventory (Nookworks' check, r21).
     */
    @ModifyReturnValue(method = "takes(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private static boolean nooktech$takesStoneMakings(boolean takes, int slot, ItemStack stack) {
        if (takes) {
            return true;
        }
        if (slot == StirringTankBlockEntity.CATALYST) {
            return stack.is(Items.MAGMA_CREAM) || stack.is(dev.nookworks.registry.ModItems.SULFUR_DUST.get());
        }
        return slot == INPUT && Renewables.Stir.of(stack) != null;
    }

    /** What its magma cream and sulfur dust still serve, into its item when it is broken (its loot table copies them). */
    @Inject(method = "collectImplicitComponents(Lnet/minecraft/core/component/DataComponentMap$Builder;)V", at = @At("RETURN"))
    private void nooktech$keepCatalysts(net.minecraft.core.component.DataComponentMap.Builder components, CallbackInfo ci) {
        int magma = this.getData(TecAttachments.MAGMA_LEFT.get());
        int sulfur = this.getData(TecAttachments.SULFUR_LEFT.get());
        if (magma > 0) {
            components.set(dev.nooktech.registry.TecComponents.MAGMA_LEFT.get(), magma);
        }
        if (sulfur > 0) {
            components.set(dev.nooktech.registry.TecComponents.SULFUR_LEFT.get(), sulfur);
        }
    }

    /** And its own again when it is set down. */
    @Inject(method = "applyImplicitComponents(Lnet/minecraft/core/component/DataComponentGetter;)V", at = @At("RETURN"))
    private void nooktech$restoreCatalysts(net.minecraft.core.component.DataComponentGetter components, CallbackInfo ci) {
        Integer magma = components.get(dev.nooktech.registry.TecComponents.MAGMA_LEFT.get());
        Integer sulfur = components.get(dev.nooktech.registry.TecComponents.SULFUR_LEFT.get());
        if (magma != null && magma > 0) {
            this.setData(TecAttachments.MAGMA_LEFT.get(), Math.min(magma, Renewables.Stir.NETHER_GRIT.perCatalyst()));
        }
        if (sulfur != null && sulfur > 0) {
            this.setData(TecAttachments.SULFUR_LEFT.get(), Math.min(sulfur, Renewables.Stir.END_GRAVEL.perCatalyst()));
        }
    }
}
