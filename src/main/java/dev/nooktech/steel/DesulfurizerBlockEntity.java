package dev.nooktech.steel;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.block.GeneratorBlock;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Desulfurizer (脱硫装置): a scrubber stack set on Nookworks' Generator, washing the sulfur out of its smoke (the user,
 * 2026-10-28: 「発電機で石炭を燃やしたときに、脱硫装置が付いていると、確率で硫黄の粉が出る」). Each coal the generator lights
 * gives a Sulfur Dust one time in {@link #COAL_PER_DUST} - a coal block nine such chances - and nothing for charcoal or
 * the liquid fuels, which carry next to no sulfur (mixin.GeneratorMixin calls {@link #scrub}). The dust puffs out of its
 * flue and falls into it, to be picked up there - by hand, or by a Short-Range Magnet Chest beside it (the user,
 * 2026-10-31: drawn as a closed stack, its dust handed into a hopper beside it, or drawn out by one, was plainly wrong).
 * What lies in the flue never despawns; with a stack of it lying there, the rest waits inside until that is taken. It
 * burns no power of its own. A geared generator burns its coal faster, and so is scrubbed faster. It runs - its lamp lit,
 * steam off its stack - for as long as the Generator under it burns coal, the dust or not: it stood dark and said it was
 * waiting for coal smoke while the coal burned under it, lit only for the moment a dust came. Stopped by its redstone
 * mode, it neither scrubs nor puffs out what it holds, and says so (the self-check of 2026-11-28).
 */
public class DesulfurizerBlockEntity extends TecMachineBlockEntity {
    public static final int RESULT = 0;
    public static final int COAL_PER_DUST = 8;
    private static final int[] NONE = {};
    private final OutputBuffer output = new OutputBuffer(this.items, RESULT, 1);
    /** Whether the fuel the Generator under it lit last is coal (or a coal block), whose smoke it scrubs. Saved. */
    private boolean onCoal;

    public DesulfurizerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.DESULFURIZER.get(), pos, state, 1, 0, 0, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.DESULFURIZER;
    }

    /**
     * The fuel the generator under {@code generator} is lighting, {@code fuel}: if a stack is on it, whether it is coal to
     * scrub while it burns, and of coal a dust now and then.
     */
    public static void scrub(ServerLevel level, BlockPos generator, ItemStack fuel) {
        if (!(level.getBlockEntity(generator.above()) instanceof DesulfurizerBlockEntity stack)) {
            return;
        }
        int chances = fuel.is(Items.COAL) ? 1 : fuel.is(Items.COAL_BLOCK) ? 9 : 0;
        if (stack.onCoal != chances > 0) {
            stack.onCoal = chances > 0;
            stack.setChanged();
        }
        // stopped by redstone, it scrubs nothing, as any machine stopped works no more (the self-check of 2026-11-28: its
        // screen offered the redstone mode, which it never asked)
        if (chances == 0 || !stack.redstoneAllows()) {
            return;
        }
        int dust = 0;
        for (int i = 0; i < chances; i++) {
            if (level.getRandom().nextInt(COAL_PER_DUST) == 0) {
                dust++;
            }
        }
        ItemStack held = stack.items.get(RESULT);
        dust = Math.min(dust, held.isEmpty() ? 64 : held.getMaxStackSize() - held.getCount()); // a full stack scrubs no more
        if (dust > 0) {
            if (held.isEmpty()) {
                stack.items.set(RESULT, new ItemStack(ModItems.SULFUR_DUST.get(), dust));
            } else {
                held.grow(dust);
            }
            stack.setChanged();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DesulfurizerBlockEntity stack) {
        ServerLevel server = (ServerLevel) level;
        stack.output.settle();
        // stopped by redstone, what it holds waits inside, none puffed out, as a stopped machine hands nothing out
        // (Nookworks' holdsOutput)
        if (level.getGameTime() % OutputBuffer.BEAT == 0 && !stack.holdsOutput()) {
            stack.puff(server, pos);
        }
        // stopped, it says so; a full stack with nowhere to go scrubs no more: said so, not left as waiting for smoke; else
        // it runs while the Generator under it burns coal, and waits for coal smoke while it burns anything else, or nothing
        ItemStack held = stack.items.get(RESULT);
        boolean full = !held.isEmpty() && held.getCount() >= held.getMaxStackSize();
        BlockState below = level.getBlockState(pos.below());
        boolean burning = stack.onCoal && below.is(ModBlocks.GENERATOR.get()) && below.getValue(GeneratorBlock.LIT);
        stack.setStatus(!stack.redstoneAllows() ? TecStatus.REDSTONE : full ? TecStatus.OUTPUT_BLOCKED : burning ? TecStatus.RUNNING : TecStatus.IDLE);
        stack.showLamp(level, pos);
    }

    /** The flue's inside, where the dust it puffs out comes to lie, and the air over it the dust falls through. */
    public static AABB flue(BlockPos pos) {
        return new AABB(pos.getX() + 4 / 16.0, pos.getY() + 12 / 16.0, pos.getZ() + 4 / 16.0, pos.getX() + 12 / 16.0, pos.getY() + 1.6,
                pos.getZ() + 12 / 16.0);
    }

    /**
     * Puffs the dust waiting in it out of its flue, as much as with what already lies there makes a stack: up out of its
     * mouth, to fall back in onto the flue's floor. It lies there for good, a magnet waiting the pickup delay out as for
     * anything dropped.
     */
    private void puff(ServerLevel level, BlockPos pos) {
        ItemStack held = this.items.get(RESULT);
        if (held.isEmpty()) {
            return;
        }
        int lying = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, flue(pos), ItemEntity::isAlive)) {
            if (ItemStack.isSameItemSameComponents(item.getItem(), held)) {
                lying += item.getItem().getCount();
            }
        }
        int room = held.getMaxStackSize() - lying;
        if (room <= 0) {
            return;
        }
        ItemEntity dust = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 15.5 / 16, pos.getZ() + 0.5, held.split(room), 0.0, 0.14, 0.0);
        dust.setDefaultPickUpDelay();
        dust.setUnlimitedLifetime();
        level.addFreshEntity(dust);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.08, 0.02, 0.08, 0.01);
        level.playSound(null, pos, BlockSounds.event(SoundEvents.SAND.fallSound()), SoundSource.BLOCKS, 0.3F, 1.4F);
        this.setChanged();
    }

    /** Jade's line: with no Generator under it, the words its screen says in place of idle (TecLayout#missingLine), in amber. */
    @Override
    public Component status() {
        String missing = this.level == null ? null
                : this.layout().missingLine(this.tecStatus, this.level.getBlockState(this.worldPosition.below()).is(ModBlocks.GENERATOR.get()));
        return missing != null ? Component.translatable(missing).withColor(TecText.colour(MachineStatus.Tone.WARN)) : super.status();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return false;
    }

    /** Nothing is drawn out of it at any side: the dust leaves by its flue. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return NONE;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.onCoal) {
            output.putBoolean("on_coal", true);
        }
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.onCoal = input.getBooleanOr("on_coal", false);
        this.output.load(input);
    }
}
