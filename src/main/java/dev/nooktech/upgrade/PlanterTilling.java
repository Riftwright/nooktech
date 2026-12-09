package dev.nooktech.upgrade;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecStartupConfig;
import dev.nooktech.registry.TecAttachments;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.machine.PlanterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.DataMapHooks;

/**
 * Nookworks' Planter set to till (the user, 2026-11-23: 「植え付け機に耕地モードを足すっていう手もあるかな」, then 「NWだけの
 * 場合はこの機能を付けさせたくないので、tec環境でのみこの機能が追加される仕様にして」: with dirt made endless, mud is too, and
 * dirt sifts into seeds - an industry's doing, the add-on's and not Nookworks'). A button in its screen's Settings tab,
 * off as it comes (mixin.MachineMenuMixin, client.MachineScreenMixin); kept in our attachment on it
 * ({@link MachineUpgrades#till}).
 * <p>
 * Set so, a beat of the Planter first works the ground of its field as a hoe would - whatever the game's hoes do by its
 * own rules (the {@code hoe} block transformer and what other mods add to it): dirt and grass to farmland, coarse dirt
 * to dirt, rooted dirt to dirt and its roots - one spot a beat, where the space over it is empty, at the power of a
 * planting; with nothing left to till it plants as ever (mixin.PlanterTillMixin, at the head of its
 * {@code plantOne}). No hoe is asked for, as the Block Breaker asks for no pickaxe. It tills as its owner, as it plants:
 * a claim's refusal is kept a while and not asked again each beat.
 * <p>
 * It is the add-on's way to more dirt: two dirt and two gravel craft four coarse dirt, a Block Placer sets it down in
 * the field, the Planter tills it to dirt, a Block Breaker takes it up - two dirt gained a round.
 * <p>
 * Part of {@code machine_upgrades}: switched off, the Planter is as Nookworks has it.
 */
public final class PlanterTilling {
    /** A hoe's work is heard no oftener than this (ticks), as the Planter's planting (its HEARD_EVERY): geared, it tills every tick. */
    private static final int HEARD_EVERY = 5;

    /** What is kept of a Planter while it is loaded, and not saved: the spots a claim refused, and when it was last heard. */
    private static final class Kept {
        final Map<BlockPos, Long> refusedUntil = new HashMap<>();
        long heardAt = Long.MIN_VALUE / 2;
        /** The game time a claim last kept its tilling off a spot. */
        long refusedAt = Long.MIN_VALUE / 2;
        @Nullable UUID owner;
    }

    private static final Map<PlanterBlockEntity, Kept> KEPT = new WeakHashMap<>();
    /** The hoe it tills as: any hoe's transformer is the game's one {@code hoe}. */
    private static @Nullable ItemStack hoe;

    private PlanterTilling() {}

    /** Whether Planters have the setting at all: the machine upgrades' part. */
    public static boolean offered() {
        return TecStartupConfig.machineUpgrades();
    }

    /** Whether {@code planter} is set to till. */
    public static boolean set(PlanterBlockEntity planter) {
        MachineUpgrades fitted = planter.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted != null && fitted.till();
    }

    /** Sets whether {@code planter} tills. */
    public static void set(PlanterBlockEntity planter, boolean till) {
        if (till == set(planter)) {
            return;
        }
        planter.getData(TecAttachments.UPGRADES.get()).setTill(till);
        planter.setChanged();
    }

    /**
     * One beat's tilling: the first spot of {@code planter}'s field whose ground a hoe would work, worked, at a
     * planting's power. False with the setting off, the power short, or nothing to till (and it plants).
     */
    public static boolean tillOne(PlanterBlockEntity planter, ServerLevel level) {
        if (!offered() || !set(planter)) {
            return false;
        }
        int cost = MachineTuning.energy(PlanterBlockEntity.FE_PER_PLANT);
        if (planter.energy().getAmountAsLong() < cost) {
            return false;
        }
        // the hoe's rules read once a beat, not once a spot: geared, a field is 143 spots every tick (r2, Gemini M-01)
        Iterable<BlockTransformer.BlockTransformData> rules = rules();
        for (BlockPos spot : planter.spots()) {
            BlockPos soil = spot.below();
            if (!level.isLoaded(soil) || !level.getBlockState(spot).isAir() || level.getBlockState(soil).isAir()) {
                continue;
            }
            BlockTransformer.BlockTransformData work = work(level, soil, rules);
            if (work == null) {
                continue;
            }
            if (!mayTill(planter, level, soil)) {
                kept(planter).refusedAt = level.getGameTime();
                continue;
            }
            if (till(planter, level, soil, work)) {
                planter.energy().set((int) (planter.energy().getAmountAsLong() - cost));
                planter.setChanged();
                return true;
            }
        }
        return false;
    }

    /** Whether a hoe would work the block at {@code soil}, as things stand. */
    public static boolean tillable(ServerLevel level, BlockPos soil) {
        return work(level, soil, rules()) != null;
    }

    /**
     * Whether this beat's tilling was kept off a spot by a claim: the Planter then says it is protected rather than
     * that it has no space (mixin.PlanterTillMixin), as it does of its planting.
     */
    public static boolean refusedNow(PlanterBlockEntity planter, ServerLevel level) {
        Kept kept = KEPT.get(planter);
        return kept != null && kept.refusedAt == level.getGameTime();
    }

    private static ItemStack hoe() {
        ItemStack stack = hoe;
        if (stack == null) {
            hoe = stack = new ItemStack(Items.IRON_HOE);
        }
        return stack;
    }

    /** The hoe's rules: the game's own and what other mods' data maps add to them. */
    private static Iterable<BlockTransformer.BlockTransformData> rules() {
        Holder<BlockTransformer> transformer = hoe().get(DataComponents.BLOCK_TRANSFORMER);
        return transformer == null ? List.of() : DataMapHooks.appendDatamapTransformers(transformer, transformer.value().transforms());
    }

    /** The one of {@code rules} that changes the block at {@code soil}, worked from above; null for none. */
    private static BlockTransformer.@Nullable BlockTransformData work(ServerLevel level, BlockPos soil,
            Iterable<BlockTransformer.BlockTransformData> rules) {
        for (BlockTransformer.BlockTransformData data : rules) {
            if (!data.disallowedFaces().contains(Direction.UP)
                    && data.blockStateProvider().value().getOptionalState(level, level.getRandom(), soil) != null) {
                return data;
            }
        }
        return null;
    }

    /** Works the block at {@code soil} by {@code work}, as a hoe in a hand does (BlockTransformer#transformBlock), its sound kept sparse. */
    private static boolean till(PlanterBlockEntity planter, ServerLevel level, BlockPos soil, BlockTransformer.BlockTransformData work) {
        BlockState made = work.blockStateProvider().value().getOptionalState(level, level.getRandom(), soil);
        if (made == null) {
            return false;
        }
        BlockState shaped = work.updateFromNeighbors() ? Block.updateFromNeighbourShapes(made, level, soil) : made;
        BlockState old = level.getBlockState(soil);
        work.loot().ifPresent(table -> Block.dropFromBlockInteractLootTable(level, table, soil, old, level.getBlockEntity(soil), hoe(), null,
                (l, stack) -> work.dropStrategy().pop(l, soil, Direction.UP, stack)));
        level.setBlock(soil, shaped, Block.UPDATE_ALL_IMMEDIATE);
        Kept kept = kept(planter);
        if (level.getGameTime() - kept.heardAt >= HEARD_EVERY) {
            kept.heardAt = level.getGameTime();
            BlockSounds.play(level, null, soil, work.sound(), SoundSource.BLOCKS, 0.7F, 1.0F); // a work with no sound is not heard
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, old), soil.getX() + 0.5, soil.getY() + 1.05, soil.getZ() + 0.5, 4,
                0.25, 0.02, 0.25, 0.0);
        level.gameEvent(GameEvent.BLOCK_CHANGE, soil, GameEvent.Context.of(shaped));
        dev.nooktech.advancement.TecTriggers.didNear(level, planter.getBlockPos(), dev.nooktech.advancement.TecTriggers.PLANTER_TILLED);
        return true;
    }

    private static Kept kept(PlanterBlockEntity planter) {
        Kept kept = KEPT.computeIfAbsent(planter, p -> new Kept());
        if (!Objects.equals(kept.owner, planter.owner())) { // by value: the same owner read again is no new one (r2, M-01)
            kept.owner = planter.owner();
            kept.refusedUntil.clear(); // another's now: asked anew
        }
        return kept;
    }

    /** Whether its owner may change the block at {@code soil}: a refusal is kept a while, as the Planter keeps its planting's. */
    private static boolean mayTill(PlanterBlockEntity planter, ServerLevel level, BlockPos soil) {
        Kept kept = kept(planter);
        long now = level.getGameTime();
        Long until = kept.refusedUntil.get(soil);
        if (until != null && until > now) {
            return false;
        }
        kept.refusedUntil.values().removeIf(at -> at <= now);
        if (Permission.mayBreak(level, soil, Permission.actor(level, planter.owner()))) {
            return true;
        }
        kept.refusedUntil.put(soil.immutable(), now + DrawRights.ASK_EVERY - Math.floorMod(soil.hashCode(), DrawRights.ASK_EVERY / 5));
        return false;
    }

    /** Whether a Planter tills, as its screen's menu sends it from the server: read live, set only by its button. */
    public static final class Slot extends DataSlot {
        private final PlanterBlockEntity planter;

        public Slot(PlanterBlockEntity planter) {
            this.planter = planter;
        }

        @Override
        public int get() {
            return PlanterTilling.set(this.planter) ? 1 : 0;
        }

        @Override
        public void set(int value) {}
    }
}
