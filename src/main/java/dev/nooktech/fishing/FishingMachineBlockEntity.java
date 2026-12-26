package dev.nooktech.fishing;

import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.experience.ExperienceBuffer;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The Fishing Machine: set at the water's edge, a fishing rod in it, it casts, waits and reels in, on power, as a player
 * fishes - vanilla's own tables (fish, junk, and treasure only in open water, judged as a bobber judges it), the rod's Luck
 * of the Sea and Lure counted, a point of the rod's wear a catch (Unbreaking spares it as it would a player's), and the
 * experience a catch gives kept as Nookworks' Liquid Experience, as its Electric Furnace keeps a furnace's.
 * <p>
 * It faces whoever set it down, as every machine does, and fishes behind it: its rod stands at the back and leans out over
 * the water there, so one set down from the shore, its front to the player, casts into the water the player looked at.
 * Its line goes in two blocks behind it, at its own level or one below, and needs a pool there three by three; the water
 * counts as open, as a bobber's does, judged from the line's row outward ({@link #openWaterBehind}). Its pace is
 * a player's: vanilla's mean wait for a bite, shortened by Lure as vanilla shortens it - no gear: a fish bites no sooner
 * for one (DECISIONS: gears only where gears make sense). What it catches goes into the container below, or waits in its
 * nine slots.
 * <p>
 * It rolls vanilla's three fishing tables itself, weighed as {@code gameplay/fishing} weighs them: that table's open-water
 * condition reads a hook entity, which a machine has none of. So a data pack or loot modifier aimed at the three tables
 * (fish, junk, treasure) changes its catch, and one aimed at {@code gameplay/fishing} itself does not.
 * <p>
 * Water on land its owner may not change - inside another's claim, or spawn protection - it does not fish, as a block of
 * Nookworks' asks before it takes from one beside it (DrawRights): asked as its owner breaking the water where the line
 * goes in, the answer kept a while.
 */
public class FishingMachineBlockEntity extends TecMachineBlockEntity {
    public static final int ROD = 0;
    public static final int FIRST_RESULT = 1;
    public static final int RESULTS = 9;
    /** Where a speed gear was fitted before it took none: given back from a save that has one. */
    private static final int OLD_GEAR = FIRST_RESULT + RESULTS;
    public static final int FE_PER_TICK = 10;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: forty times its draw, so a store run down fills again in a few seconds. */
    public static final int MAX_INSERT = FE_PER_TICK * 40;
    /** Vanilla's bobber: the wait for a fish rolled from 100 to 600 ticks, less Lure's 100 a level... */
    private static final int LURED_MIN = 100;
    private static final int LURED_MAX = 600;
    /** ...then the fish swimming in, 20 to 80 ticks: its mean. */
    private static final int HOOKED_MEAN = 50;
    /** The experience it keeps, up to a bucket (50 points), as Nookworks' Electric Furnace keeps a furnace's. */
    public static final int EXPERIENCE_CAPACITY = 1_000;
    /** How far behind it the line goes in. */
    public static final int REACH = 2;
    /**
     * Where the line meets the water, in blocks from the machine's middle toward its back: from the rod's tip, leaning out
     * over its back edge (tools/gen_models.py), a little into the pool's near row.
     */
    private static final double LINE_OUT = 0.9;
    /** How high over its foot the rod's tip stands, where a reel is heard and a rod seen to break. */
    private static final double ROD_TIP = 1.4;
    /**
     * How far out past where the line goes in the open water is judged round: two, so the bobber's five by five runs from
     * the line's row outward and never takes in the machine's own row (see {@link #openWaterBehind}).
     */
    private static final int OPEN_WATER_OUT = 2;
    private static final int[] FROM_ABOVE_AND_SIDES = {ROD};
    private static final int[] FROM_BELOW;

    static {
        FROM_BELOW = new int[RESULTS];
        for (int i = 0; i < RESULTS; i++) {
            FROM_BELOW[i] = FIRST_RESULT + i;
        }
    }

    private int progress;
    private final OutputBuffer output = new OutputBuffer(this.items, FIRST_RESULT, RESULTS).heldWhile(this::holdsOutput);
    /** The experience its catches gave: drawn off by pipes beside it, never filled from outside. */
    private final ExperienceBuffer experience = new ExperienceBuffer(EXPERIENCE_CAPACITY, this::setChanged);
    /**
     * The game tick {@link #inOpenWater} was last judged on, and what it found: its screen asks several times on every
     * sync and Jade on every look, each asking a scan of up to a hundred blocks, so it is judged once a tick however often
     * it is asked. Not saved.
     */
    private long openWaterJudgedAt = Long.MIN_VALUE;
    private boolean openWaterJudged;

    public FishingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.FISHING_MACHINE.get(), pos, state, FIRST_RESULT + RESULTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.FISHING_MACHINE;
    }

    /** Where the line goes in: two blocks behind it, at the machine's level or one below; null without water. */
    public @Nullable BlockPos bobber() {
        return this.level == null ? null : bobberFor(this.level, this.worldPosition, this.getBlockState().getValue(TecMachineBlock.FACING));
    }

    /**
     * Where the line of a machine at {@code machine} facing {@code front} goes in: two blocks behind it, at its level or
     * one below, a water source with air over it in still water three by three; null where there is none.
     */
    public static @Nullable BlockPos bobberFor(Level level, BlockPos machine, Direction front) {
        BlockPos at = machine.relative(front.getOpposite(), REACH);
        for (BlockPos p : new BlockPos[] {at, at.below()}) {
            if (isWaterSource(level, p) && level.getBlockState(p.above()).isAir() && pool(level, p)) {
                return p;
            }
        }
        return null;
    }

    private static boolean isWaterSource(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    /** Water three by three round {@code at}. */
    private static boolean pool(Level level, BlockPos at) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!isWaterSource(level, at.offset(dx, 0, dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Open water as vanilla's bobber judges it, round {@code at}: five by five, one layer down to two up, each layer all
     * water or all air (lily pads count as air), water below the air.
     */
    public static boolean openWater(Level level, BlockPos at) {
        int previous = -1; // -1 none yet, 0 water, 1 air
        for (int y = -1; y <= 2; y++) {
            int layer = -2;
            for (int dx = -2; dx <= 2 && layer != -1; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = at.offset(dx, y, dz);
                    BlockState state = level.getBlockState(p);
                    int kind;
                    if (state.isAir() || state.is(Blocks.LILY_PAD)) {
                        kind = 1;
                    } else if (isWaterSource(level, p) && state.getCollisionShape(level, p).isEmpty()) {
                        kind = 0;
                    } else {
                        return false;
                    }
                    if (layer == -2) {
                        layer = kind;
                    } else if (layer != kind) {
                        return false;
                    }
                }
            }
            if (layer == 1 && previous == -1 || layer == 0 && previous == 1) {
                return false;
            }
            previous = layer;
        }
        return true;
    }

    /**
     * Whether the water its line goes in at {@code bobber} is open, for a machine with its back to {@code back}: judged as
     * a bobber judges it ({@link #openWater}), round a point {@link #OPEN_WATER_OUT} further out, so the five by five runs
     * from the line's row out over the water. Judged round the line itself, the box took in the machine's own row - the
     * machine, the bank beside it, the ground under it - and no water was ever open: no treasure, however wide the lake.
     * A player's bobber, cast from further back, has none of the shore in its box either.
     */
    public static boolean openWaterBehind(Level level, BlockPos bobber, Direction back) {
        return openWater(level, bobber.relative(back, OPEN_WATER_OUT));
    }

    /**
     * Whether it fishes open water now, so treasure is in its catch ({@link #openWaterBehind}); false with no water behind
     * it. Judged once a tick ({@link #openWaterJudgedAt}): water changed is seen from the next.
     */
    public boolean inOpenWater() {
        if (this.level == null) {
            return false;
        }
        long now = this.level.getGameTime();
        if (now != this.openWaterJudgedAt) {
            BlockPos bobber = this.bobber();
            Direction back = this.getBlockState().getValue(TecMachineBlock.FACING).getOpposite();
            this.openWaterJudged = bobber != null && openWaterBehind(this.level, bobber, back);
            this.openWaterJudgedAt = now;
        }
        return this.openWaterJudged;
    }

    /** Whether {@code stack} is a fishing rod: vanilla's, or any other mod's that casts as one (or is tagged one). */
    public static boolean isRod(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Tags.Items.TOOLS_FISHING_ROD) || stack.canPerformAction(ItemAbilities.FISHING_ROD_CAST));
    }

    /** Ticks a catch takes now, with the rod in it: a player's mean wait for a bite, Lure counted ({@link #meanWait}). */
    public int ticksPerCatch() {
        return MachineTuning.time(this.waitAsMade());
    }

    /** {@link #ticksPerCatch} before the server's machine time. */
    private int waitAsMade() {
        int lure = this.level instanceof ServerLevel server && !this.items.get(ROD).isEmpty()
                ? (int) (EnchantmentHelper.getFishingTimeReduction(server, this.items.get(ROD), fisher(server)) * 20.0F) : 0;
        return meanWait(lure);
    }

    /**
     * The mean ticks from a cast to a fish on the hook, as vanilla's bobber has them with {@code lure} ticks taken off:
     * the wait rolled from 100 to 600 ticks less the Lure, rolled again while that leaves none, then 20 to 80 ticks for
     * the fish to swim in. 400 with no Lure, 300 with Lure I, 250 with II, 200 with III - not Lure's five seconds a level
     * off the mean, which would have Lure III bite twice as fast as it does for a player.
     */
    public static int meanWait(int lure) {
        int fewest = Math.max(1, LURED_MIN - lure);
        int most = Math.max(1, LURED_MAX - lure);
        return (fewest + most) / 2 + HOOKED_MEAN;
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, this.waitAsMade());
    }

    private static FakePlayer fisher(ServerLevel level) {
        return FakePlayerFactory.getMinecraft(level);
    }

    /**
     * Whether its owner may fish the water at {@code bobber}: asked as them breaking it, as Nookworks' blocks ask before
     * taking from one beside them, and the answer kept a while (DrawRights: each asking is a break event every listener -
     * a logging mod - hears). One with no owner (set down by no player) is not asked.
     */
    private boolean mayFish(ServerLevel level, BlockPos bobber) {
        return this.drawRights().couldBreak(level, this.worldPosition, bobber, this.owner());
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FishingMachineBlockEntity machine) {
        ServerLevel server = (ServerLevel) level;
        machine.giveBackRetired(level, pos);
        machine.output.flush(server, pos);
        machine.experience.push(server, pos, machine);
        ItemStack rod = machine.items.get(ROD);
        BlockPos bobber = rod.isEmpty() ? null : machine.bobber();
        if (machine.output.blocked()) {
            machine.setStatus(machine.tecOutputWaits());
        } else if (rod.isEmpty()) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_ROD);
        } else if (bobber == null) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_WATER);
        } else if (!machine.redstoneAllows()) {
            machine.setStatus(TecStatus.REDSTONE);
        } else if (!machine.mayFish(server, bobber)) {
            machine.progress = 0;
            machine.setStatus(TecStatus.WATER_PROTECTED);
        } else {
            double exact = machine.energyPerTick();
            if (machine.energyStored() < machine.tickCost(exact)) {
                machine.setStatus(TecStatus.NO_POWER);
            } else {
                machine.payTick(exact);
                machine.setStatus(TecStatus.RUNNING);
                if (++machine.progress >= machine.ticksPerCatch()) {
                    machine.progress = 0;
                    machine.reelIn(server, pos, rod, bobber);
                }
                machine.setChanged();
            }
        }
        machine.showLamp(level, pos);
        showRig(level, pos, !rod.isEmpty(), bobber);
    }

    /**
     * A fish on: a splash and bubbles where the line goes in, as at a bobber when a fish takes it, and the line reeled in;
     * the catch into its slots; the experience a player would have had from it (1 to 6 points, as vanilla gives) mending
     * a Mending rod first, as orbs mend what a player holds, the rest kept; the rod worn a point, and heard and seen to
     * break at its tip when that was its last.
     */
    private void reelIn(ServerLevel level, BlockPos pos, ItemStack rod, BlockPos bobber) {
        RandomSource random = level.getRandom();
        Direction back = this.getBlockState().getValue(TecMachineBlock.FACING).getOpposite();
        double x = pos.getX() + 0.5 + back.getStepX() * LINE_OUT;
        double y = bobber.getY() + 0.9;
        double z = pos.getZ() + 0.5 + back.getStepZ() * LINE_OUT;
        level.playSound(null, x, y, z, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.25F,
                1.0F + (random.nextFloat() - random.nextFloat()) * 0.4F);
        level.sendParticles(ParticleTypes.BUBBLE, x, y, z, 6, 0.1, 0.0, 0.1, 0.2);
        level.sendParticles(ParticleTypes.FISHING, x, y, z, 6, 0.1, 0.0, 0.1, 0.2);
        double tipY = pos.getY() + ROD_TIP;
        level.playSound(null, x, tipY, z, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.BLOCKS, 0.5F, 0.4F / (random.nextFloat() * 0.4F + 0.8F));
        Catch got = roll(level, bobber, rod, openWaterBehind(level, bobber, back), level.getRandom());
        if (got.treasure()) { // a catch of the treasure table: the quest book's, its owner's
            dev.nooktech.advancement.TecTriggers.didOwner(level, this.owner(), dev.nooktech.advancement.TecTriggers.FISHING_TREASURE);
        }
        for (ItemStack caught : got.items()) {
            this.output.store(caught);
        }
        this.keepExperience(mend(level, rod, random.nextInt(6) + 1));
        rod.hurtAndBreak(1, level, (ServerPlayer) null, broken -> {
            level.playSound(null, x, tipY, z, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F + random.nextFloat() * 0.2F);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, broken.getItem()), x, tipY, z, 8, 0.1, 0.1, 0.1, 0.05);
        });
        this.output.flush(level, pos);
    }

    /**
     * {@code points} of experience spent first on mending {@code rod}, as an orb a player picks up mends what they hold
     * (vanilla's ExperienceOrb: only a worn item with an enchantment that repairs with experience, as Mending does; its
     * repair for the points, and the points it used taken off). What is left of them: all of them for any other rod.
     * Public for tests.
     */
    public static int mend(ServerLevel level, ItemStack rod, int points) {
        if (!rod.isDamaged() || !EnchantmentHelper.has(rod, EnchantmentEffectComponents.REPAIR_WITH_XP)) {
            return points;
        }
        int repair = EnchantmentHelper.modifyDurabilityToRepairFromXp(level, rod, (int) (points * rod.getXpRepairRatio()));
        int fixed = Math.min(repair, rod.getDamageValue());
        if (fixed <= 0) {
            return points;
        }
        rod.setDamageValue(rod.getDamageValue() - fixed);
        return points - fixed * points / repair;
    }

    /**
     * Its rod shown standing in its socket while one is in it; its line down to the water's top where it goes in, or
     * hanging short with no water there.
     */
    static void showRig(Level level, BlockPos pos, boolean rod, @Nullable BlockPos bobber) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(FishingMachineBlock.LINE)) {
            return;
        }
        int line = bobber == null ? FishingMachineBlock.LINE_SHORT
                : bobber.getY() == pos.getY() ? FishingMachineBlock.LINE_LEVEL : FishingMachineBlock.LINE_BELOW;
        BlockState shown = state.setValue(FishingMachineBlock.LINE, line).setValue(FishingMachineBlock.ROD, rod);
        if (shown != state) {
            level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * One catch at {@code at}: vanilla's fishing table, its three parts weighed as it weighs them - junk 10, treasure 5
     * (in open water only), fish 85, each moved by its quality times the rod's luck - and the part chosen rolled.
     */
    public static List<ItemStack> catchAt(ServerLevel level, BlockPos at, ItemStack rod, boolean open) {
        return catchAt(level, at, rod, open, level.getRandom());
    }

    /** {@link #catchAt(ServerLevel, BlockPos, ItemStack, boolean)}, the part chosen by {@code random} (a test's seeded one). */
    public static List<ItemStack> catchAt(ServerLevel level, BlockPos at, ItemStack rod, boolean open, RandomSource random) {
        return roll(level, at, rod, open, random).items();
    }

    /** A catch, and whether it came of the treasure table. */
    record Catch(List<ItemStack> items, boolean treasure) {}

    private static Catch roll(ServerLevel level, BlockPos at, ItemStack rod, boolean open, RandomSource random) {
        int luck = EnchantmentHelper.getFishingLuckBonus(level, rod, fisher(level));
        int junk = Math.max(0, 10 - 2 * luck);
        int treasure = open ? Math.max(0, 5 + 2 * luck) : 0;
        int fish = Math.max(0, 85 - luck);
        int roll = random.nextInt(Math.max(1, junk + treasure + fish));
        var key = roll < junk ? BuiltInLootTables.FISHING_JUNK : roll < junk + treasure ? BuiltInLootTables.FISHING_TREASURE
                : BuiltInLootTables.FISHING_FISH;
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                .withParameter(LootContextParams.TOOL, rod).withLuck(luck).create(LootContextParamSets.FISHING);
        return new Catch(table.getRandomItems(params), key == BuiltInLootTables.FISHING_TREASURE);
    }

    /** Its kept experience, to pipes beside it (taken from, never filled: ExperienceBuffer). */
    public ResourceHandler<FluidResource> experienceHandler() {
        return this.experience;
    }

    public int experienceStored() {
        return this.experience.stored();
    }

    /** Keeps {@code points} of experience as liquid; what no longer fits comes out on top as orbs. Public for tests. */
    public void keepExperience(float points) {
        this.experience.keep(this.level, this.worldPosition, points);
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.EXPERIENCE, this.experienceStored(), EXPERIENCE_CAPACITY));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.experience : null;
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return this.ticksPerCatch();
    }

    /** For its screen: 1 while it fishes open water, so treasure is in its catch ({@link #inOpenWater}); 0 while it does not. */
    @Override
    public int guiExtra() {
        return this.inOpenWater() ? 1 : 0;
    }

    /**
     * Its status; with a rod in it over water, whether that water counts as open, so treasure is in its catch - nothing
     * said so before, and a pool a block too small fished on with no treasure, without a word; and its rod's wear. Water
     * that is not open says so in one short line: Jade does not wrap a line, and what open water needs is its screen's
     * arrow's hover (the user, 2026-11-25: Jade's lines short and few).
     */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        ItemStack rod = this.items.get(ROD);
        if (rod.isEmpty()) {
            return;
        }
        if (this.bobber() != null) {
            lines.accept(Component.translatable(this.inOpenWater() ? "gui.nooktech.fishing.open_water" : "gui.nooktech.fishing.not_open_water.jade")
                    .withColor(TecText.QUIET));
        }
        if (rod.isDamageableItem()) {
            lines.accept(Component.translatable("gui.nooktech.fishing.rod", TecText.number(rod.getMaxDamage() - rod.getDamageValue()),
                    TecText.number(rod.getMaxDamage())).withColor(TecText.QUIET));
        }
    }

    /** What slot {@code slot} takes, on either side (SlotRules): a fishing rod. */
    public static boolean takes(int slot, ItemStack stack) {
        return slot == ROD && isRod(stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot >= FIRST_RESULT && slot < FIRST_RESULT + RESULTS;
    }

    /**
     * Broken, it drops what it kept back for want of room, with its slots, and pours out its experience as orbs - never
     * kept in its item (Nookworks' rule for experience).
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
            this.experience.spill(this.level, pos);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        this.output.save(output);
        this.experience.serialize(output.child("experience"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.output.load(input);
        input.child("experience").ifPresent(this.experience::deserialize);
        this.retireSlot(input, OLD_GEAR);
    }
}
