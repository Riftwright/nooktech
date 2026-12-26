package dev.nooktech.dye;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.steel.SinterMachineBlockEntity;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The Dye Works (染料工場; the user, 2026-11-07): the coal tar's benzene made into dyes for Nookworks' Printing Press and
 * everything else, the aniline chemistry all inside the one machine (「細かい過程は機械の中でやってる」) - the benzene
 * nitrated with the acids of gunpowder's saltpeter and sulfur, reduced with iron to aniline, and made into dyes with
 * methanol; none of the steps is an item or a liquid of its own.
 * <p>
 * Each dye takes {@link #BENZENE_PER_DYE} mB of benzene (the Tar Still's, piped in) and {@link #METHANOL_PER_DYE} mB of
 * methanol; a gunpowder serves {@link #DYES_PER_GUNPOWDER} dyes, an iron nugget one and an Iron Dust
 * {@link #DYES_PER_IRON_DUST} (either, any mod's by the common tags; Nookworks' Scrap is not taken), each kept as a reserve
 * of dyes it still serves, as the Stirring Tank keeps its catalysts' (StirringTankMixin): saved, and kept in its item
 * when it is broken. {@link #TICKS} ticks a dye at {@link #FE_PER_TICK} FE/t - the Wire Drawer's draw, one of the
 * add-on's small machines - and the power setting of the heat machines, its acids and its fusions being worked hot.
 * <p>
 * Methanol is Nookworks', a liquid since its next version (NEEDS_FROM_NOOKWORKS.md section 19), into a tank of its own
 * ({@link MethanolStore}: any liquid of {@code c:methanol}): by pipe - a Vacuum Distiller's from its Condenser, which pushes
 * it into the Copper Pipes on its sides and top (Nookworks' next, 64acc00c; the user, 2026-11-12: 「蒸留器もメタノールは
 * 上からパイプで引く形にして」 - before, a Distiller beside or over it poured it straight in) - from a bucket; or a Bottle
 * of Methanol in its bottle slot - by hand or a hopper -
 * pours its {@link MethanolStore#BOTTLE} mB in as the tank has room, its empty glass bottle handed down with the dyes
 * (into the container below, or out of it with none there); with nowhere for the bottle to go it waits. Benzene comes
 * by pipe, bucket or bottle, into its tank. Neither is drawn back out by a pipe or a click on the block: a hand at its
 * screen's Liquid tab may, as at every machine's (machine.TecTanks).
 * <p>
 * Its twelve colours ({@link Dye}) are chosen on its screen, any number at once ({@link #chosen}): it makes one of each
 * in turn and hands it out. Each colour has a result slot of its own, so a colour whose slot is full - whatever takes
 * from it, taking no more of that colour - is passed over and the others go on: one backed-up colour never stops the
 * rest (the user dislikes jams). Cyan and light blue want a Block of Copper in its catalyst slot, never used up; without
 * it they cannot be chosen, and ones chosen before it was taken out stay chosen, passed over until it is back.
 * Nothing chosen, it stands idle and says so.
 */
public class DyeWorksBlockEntity extends TecMachineBlockEntity {
    public static final int GUNPOWDER = 0;
    public static final int IRON = 1;
    public static final int METHANOL = 2;
    public static final int CATALYST = 3;
    /** The first dye's result slot; dye {@code d}'s is {@code FIRST_DYE + d.ordinal()}. */
    public static final int FIRST_DYE = 4;
    public static final int SLOTS = FIRST_DYE + Dye.ALL.length;
    public static final int FE_PER_TICK = 20;
    public static final int TICKS = 100;
    public static final int CAPACITY = 20_000;
    public static final int BENZENE_CAPACITY = 4_000;
    public static final int METHANOL_CAPACITY = 4_000;
    public static final int BENZENE_PER_DYE = 25;
    public static final int METHANOL_PER_DYE = 25;
    public static final int DYES_PER_GUNPOWDER = 4;
    public static final int DYES_PER_NUGGET = 1;
    public static final int DYES_PER_IRON_DUST = 9;
    /** Its screen's colour switches' buttons: {@code BUTTON + d.ordinal()} turns dye {@code d} on or off. */
    public static final int BUTTON = 300;
    /** No colour in work, in its screen's figure ({@link #guiExtra}). */
    public static final int NONE = 15;
    private static final int[] FROM_ABOVE_AND_SIDES = {GUNPOWDER, IRON, METHANOL};
    private static final int[] FROM_BELOW = range(FIRST_DYE, Dye.ALL.length);

    private final FluidStacksResourceHandler benzene = Tanks.tank(BENZENE_CAPACITY, fluid -> fluid == TecFluids.BENZENE.get(), true, false,
            this::setChanged);
    private final FluidStacksResourceHandler methanol = MethanolStore.tank(METHANOL_CAPACITY, this::setChanged);
    /** Its tanks as a pipe, a bucket and Jade see them: benzene and methanol poured in, nothing drawn. */
    private final ResourceHandler<FluidResource> fluids = new CombinedResourceHandler<>(this.benzene, this.methanol);
    /** Its twelve result slots, handed out below as every machine's are; each dye goes into its own (store), not any free one. */
    private final OutputBuffer output = new OutputBuffer(this.items, FIRST_DYE, Dye.ALL.length).heldWhile(this::holdsOutput);
    /** The colours chosen on its screen, a bit each ({@link Dye#bit}). Saved. */
    private int chosen;
    /** The colour whose turn is next: the one after the last made. Saved. */
    private int next;
    private int progress;
    private int power;
    /** The dyes the gunpowder and the iron already taken still serve. Saved, and kept in its item. */
    private int gunpowderLeft;
    private int ironLeft;
    /** The colour being made, or to be made next: found each tick ({@link #target}). Not saved. */
    private @Nullable Dye target;
    /** Whether a methanol bottle waits, its empty bottle with nowhere to go. Not saved. */
    private boolean bottleWaiting;
    /**
     * When it last poured a bottle in: a run of bottles, one a tick, is heard once, at its start - again only after a
     * second without one (the sound check of 2026-11-14, A7: a stack poured was sixteen sounds in sixteen ticks). Not saved.
     */
    private long lastPoured = Long.MIN_VALUE / 2;
    /** What its window last showed, and when it last worked: the colour stays a lamp's hold after. Not saved. */
    private DyeWorksBlock.Liquor shown = DyeWorksBlock.Liquor.NONE;
    private long lastWorked = Long.MIN_VALUE / 2;

    public DyeWorksBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.DYE_WORKS.get(), pos, state, SLOTS, CAPACITY, FE_PER_TICK * 32 * 2, 0);
    }

    private static int[] range(int first, int count) {
        int[] slots = new int[count];
        for (int i = 0; i < count; i++) {
            slots[i] = first + i;
        }
        return slots;
    }

    @Override
    public TecLayout layout() {
        return TecLayout.DYE_WORKS;
    }

    // ---------------------------------------------------------------- what it holds

    /**
     * Its tanks as a pipe, a bucket and Jade (from any side, or none) see them: benzene and
     * methanol poured in, nothing drawn out.
     */
    public ResourceHandler<FluidResource> fluids() {
        return this.fluids;
    }

    public int benzeneStored() {
        return this.benzene.getAmountAsInt(0);
    }

    public int methanolStored() {
        return this.methanol.getAmountAsInt(0);
    }

    /** Its methanol tank (for tests). */
    public FluidStacksResourceHandler methanol() {
        return this.methanol;
    }

    /**
     * Whether a Bottle of Methanol's {@link MethanolStore#BOTTLE} mB would go into its tank whole: the tank empty, or
     * holding Nookworks' methanol (not another mod's) with that much room. Asked, never committed.
     */
    public boolean roomForBottle() {
        try (Transaction test = Transaction.openRoot()) {
            return this.methanol.insert(0, FluidResource.of(MethanolStore.bottled()), MethanolStore.BOTTLE, test) == MethanolStore.BOTTLE;
        }
    }

    /** Sets the benzene in its tank. Public for tests. */
    public void primeBenzene(int amount) {
        Tanks.set(this.benzene, TecFluids.BENZENE.get(), amount);
    }

    /** Sets its methanol, Nookworks'. Public for tests. */
    public void primeMethanol(int amount) {
        Tanks.set(this.methanol, MethanolStore.bottled(), amount);
        this.setChanged();
    }

    /** Sets what the gunpowder and iron already taken still serve. Public for tests: a reserve part spent, without its dyes made. */
    public void primeReserves(int gunpowder, int iron) {
        this.gunpowderLeft = Math.clamp(gunpowder, 0, DYES_PER_GUNPOWDER);
        this.ironLeft = Math.clamp(iron, 0, DYES_PER_IRON_DUST);
        this.setChanged();
    }

    /** The dyes the gunpowder already taken still serves. */
    public int gunpowderLeft() {
        return this.gunpowderLeft;
    }

    /** The dyes the iron already taken still serves. */
    public int ironLeft() {
        return this.ironLeft;
    }

    /** The dyes {@code stack} reduces as iron: an Iron Dust nine, an iron nugget one, anything else none. */
    public static int ironWorth(ItemStack stack) {
        return stack.is(SinterMachineBlockEntity.IRON_DUSTS) ? DYES_PER_IRON_DUST : stack.is(Tags.Items.NUGGETS_IRON) ? DYES_PER_NUGGET : 0;
    }

    /** Whether its catalyst slot holds a Block of Copper: cyan and light blue can be made. */
    public boolean hasCopper() {
        return this.items.get(CATALYST).is(Tags.BlockItems.STORAGE_BLOCKS_COPPER.item());
    }

    // ---------------------------------------------------------------- its colours

    public boolean chosen(Dye dye) {
        return (this.chosen & dye.bit()) != 0;
    }

    /**
     * Its screen's switch for {@code dye} pressed: a chosen colour is let go; one not chosen is chosen, unless it wants the
     * Block of Copper and the catalyst slot has none (its switch greyed). Whether anything changed.
     */
    public boolean toggle(Dye dye) {
        if (this.chosen(dye)) {
            this.chosen &= ~dye.bit();
        } else if (!dye.needsCopper || this.hasCopper()) {
            this.chosen |= dye.bit();
        } else {
            return false;
        }
        this.setChanged();
        return true;
    }

    /** Chooses exactly {@code dyes} (for tests: as a player switches them on and the rest off). */
    public void choose(Dye... dyes) {
        this.chosen = 0;
        for (Dye dye : dyes) {
            this.chosen |= dye.bit();
        }
        this.setChanged();
    }

    @Override
    public boolean pressed(int id) {
        int dye = id - BUTTON;
        if (dye < 0 || dye >= Dye.ALL.length) {
            return false;
        }
        this.toggle(Dye.ALL[dye]);
        return true;
    }

    /** Whether the result slot of {@code dye} has no room for another. */
    public boolean full(Dye dye) {
        ItemStack held = this.items.get(FIRST_DYE + dye.ordinal());
        return !held.isEmpty() && (!held.is(dye.item()) || held.getCount() >= Math.min(held.getMaxStackSize(), this.getMaxStackSize(held)));
    }

    /** Whether {@code dye} can be made now as far as its copper goes: it needs none, or the catalyst slot holds it. */
    public boolean unlocked(Dye dye) {
        return !dye.needsCopper || this.hasCopper();
    }

    /**
     * The colour to make now: the first chosen from its turn on ({@link #next}) that its copper allows and whose result
     * slot has room - one backed up, or waiting for the copper, is passed over for the next. Null for none.
     */
    private @Nullable Dye findTarget() {
        for (int k = 0; k < Dye.ALL.length; k++) {
            Dye dye = Dye.ALL[(this.next + k) % Dye.ALL.length];
            if (this.chosen(dye) && this.unlocked(dye) && !this.full(dye)) {
                return dye;
            }
        }
        return null;
    }

    /** The colour being made or next to be (for its screen, Jade and tests); null for none. */
    public @Nullable Dye target() {
        return this.target;
    }

    // ---------------------------------------------------------------- its work

    /** A dye's work: {@link #TICKS} ticks at its power setting's speed, the server's machine time on them. */
    public int job() {
        return MachineTuning.time(this.jobAsMade());
    }

    /**
     * {@link #job} before the server's machine time: rounded here, once (x8 is thirteen ticks), so that the time's own
     * rounding is the one Nookworks evens the power over ({@link #energyPerTick}). Rounded after the time, half the time
     * at x8 was six ticks for twelve of power, a job for 7.7% less than at the full time.
     */
    private int jobAsMade() {
        return Math.max(1, (int) Math.round(TICKS / Upgrades.power(this.power).speed()));
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, this.jobAsMade()) * Upgrades.power(this.power).energy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DyeWorksBlockEntity works) {
        ServerLevel server = (ServerLevel) level;
        works.output.flush(server, pos);
        works.pourBottle(server, pos);
        works.work(server, pos);
        works.showLamp(level, pos);
        works.showLiquor(level, pos);
    }

    /** Ticks without a bottle poured after which the next is heard again: a second. */
    public static final int POUR_GAP = 20;

    /** Whether a bottle poured at {@code now} starts a run, heard: the last one poured more than {@link #POUR_GAP} ago. */
    public static boolean pouringStarts(long lastPoured, long now) {
        return now - lastPoured > POUR_GAP;
    }

    /** When it last poured a bottle in (for its GameTest). */
    public long lastPoured() {
        return this.lastPoured;
    }

    /**
     * A methanol bottle in its bottle slot poured in while the tank has room for it, its empty bottle handed down first:
     * with nowhere for it (a full container below, solid blocks under and over it) the bottle waits, nothing lost. Stopped
     * by redstone it hands nothing out (Nookworks' next db2bc0ab), so the bottle waits too, poured once it runs again.
     */
    private void pourBottle(ServerLevel level, BlockPos pos) {
        this.bottleWaiting = false;
        ItemStack bottle = this.items.get(METHANOL);
        if (!bottle.is(ModOil.METHANOL.get()) || !this.roomForBottle()) {
            return;
        }
        if (this.holdsOutput()) {
            this.bottleWaiting = true;
            return;
        }
        if (!OutputBuffer.handDown(level, pos, new ItemStack(Items.GLASS_BOTTLE)).isEmpty()) {
            this.bottleWaiting = true;
            return;
        }
        bottle.shrink(1);
        Move.insertExactly(this.methanol, FluidResource.of(MethanolStore.bottled()), MethanolStore.BOTTLE);
        if (pouringStarts(this.lastPoured, level.getGameTime())) {
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.4F, 1.0F);
        }
        this.lastPoured = level.getGameTime();
        this.setChanged();
    }

    private void work(ServerLevel level, BlockPos pos) {
        this.target = this.findTarget();
        if (this.chosen == 0) {
            this.progress = 0;
            this.setStatus(TecStatus.NO_COLOUR);
            return;
        }
        boolean anyAllowed = false;
        for (Dye dye : Dye.ALL) {
            anyAllowed |= this.chosen(dye) && this.unlocked(dye);
        }
        if (!anyAllowed) {
            // only cyan or light blue chosen, and the copper taken out: they wait for it
            this.setStatus(TecStatus.NO_CATALYST);
            return;
        }
        if (this.benzeneStored() < BENZENE_PER_DYE) {
            this.setStatus(TecStatus.NO_BENZENE);
            return;
        }
        if (this.methanolStored() < METHANOL_PER_DYE) {
            // a bottle in, waiting for room below for its empty one, is a full output, not a want of methanol
            this.setStatus(this.bottleWaiting ? this.tecOutputWaits() : TecStatus.NO_METHANOL);
            return;
        }
        if (this.gunpowderLeft <= 0 && !this.items.get(GUNPOWDER).is(Tags.Items.GUNPOWDERS)) {
            this.setStatus(TecStatus.NO_GUNPOWDER);
            return;
        }
        if (this.ironLeft <= 0 && ironWorth(this.items.get(IRON)) == 0) {
            this.setStatus(TecStatus.NO_IRON);
            return;
        }
        if (this.target == null) {
            // every colour it may make has its result slot full
            this.setStatus(this.tecOutputWaits());
            return;
        }
        if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
            return;
        }
        double exact = this.energyPerTick();
        if (this.energyStored() < this.tickCost(exact)) {
            this.setStatus(TecStatus.NO_POWER);
            return;
        }
        this.payTick(exact);
        this.setStatus(TecStatus.RUNNING);
        this.lastWorked = level.getGameTime();
        if (++this.progress >= this.job()) {
            this.finish(level, pos, this.target);
        }
        this.setChanged();
    }

    /**
     * A dye of {@code dye} made: its benzene and methanol used, its gunpowder's and iron's share (a new one taken when the
     * last is spent), the dye into its own slot, its turn passed to the next colour, and handed out.
     */
    private void finish(ServerLevel level, BlockPos pos, Dye dye) {
        this.progress = 0;
        Tanks.set(this.benzene, TecFluids.BENZENE.get(), this.benzeneStored() - BENZENE_PER_DYE);
        Tanks.set(this.methanol, this.methanol.getResource(0).getFluid(), this.methanolStored() - METHANOL_PER_DYE);
        if (this.gunpowderLeft <= 0) {
            this.items.get(GUNPOWDER).shrink(1);
            this.gunpowderLeft = DYES_PER_GUNPOWDER;
        }
        this.gunpowderLeft--;
        if (this.ironLeft <= 0) {
            ItemStack iron = this.items.get(IRON);
            this.ironLeft = ironWorth(iron);
            iron.shrink(1);
        }
        this.ironLeft--;
        int slot = FIRST_DYE + dye.ordinal();
        ItemStack held = this.items.get(slot);
        if (held.isEmpty()) {
            this.items.set(slot, dye.stack());
        } else {
            held.grow(1);
        }
        this.next = (dye.ordinal() + 1) % Dye.ALL.length;
        this.target = this.findTarget();
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.DYES_MADE, 1);
        this.output.flush(level, pos);
    }

    /** Its window shows the colour it is making, and keeps it a lamp's hold after, so a pause for power does not flicker it. */
    private void showLiquor(Level level, BlockPos pos) {
        if (this.tecStatus == TecStatus.RUNNING && this.target != null) {
            this.shown = DyeWorksBlock.Liquor.of(this.target);
        } else if (level.getGameTime() - this.lastWorked >= MachineBlockEntity.LAMP_HOLD) {
            this.shown = DyeWorksBlock.Liquor.NONE;
        }
        this.show(level, pos, DyeWorksBlock.LIQUOR, this.shown);
    }

    @Override
    public int powerStep() {
        return this.power;
    }

    /**
     * Sets the power step, the dye under way kept at the same share of its work, as the Auto Brewer keeps its brew: its
     * ticks counted at the old step scaled to the new one's (rounded down). Counted on as they were, 5 ticks at x1 and a
     * step to x16 made the dye on the next tick for a fifth of x16's power (r1 T1-COD-003, T1-PLY-002), and the other way
     * a dye all but made fell back.
     */
    @Override
    public void setPowerStep(int step) {
        int before = this.job();
        this.power = Math.clamp(step, 0, Upgrades.POWER_SPEED.length - 1);
        this.progress = (int) ((long) this.progress * this.job() / before);
        this.setChanged();
    }

    // ---------------------------------------------------------------- its screen and Jade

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
        return this.job();
    }

    /**
     * Its screen's extra figure: the colours chosen (bits 0-11), the one in work ({@link #NONE} for none, bits 12-15), the
     * dyes its gunpowder still serves (bits 16-18) and its iron (bits 19-22). Read back by {@link #chosenOf} and the rest.
     */
    @Override
    public int guiExtra() {
        int working = this.target == null ? NONE : this.target.ordinal();
        return this.chosen | working << 12 | Math.clamp(this.gunpowderLeft, 0, 7) << 16 | Math.clamp(this.ironLeft, 0, 15) << 19;
    }

    public static int chosenOf(int extra) {
        return extra & 0xFFF;
    }

    /** The colour in work its figure says, or null for none. */
    public static @Nullable Dye targetOf(int extra) {
        int working = extra >>> 12 & 0xF;
        return working < Dye.ALL.length ? Dye.ALL[working] : null;
    }

    public static int gunpowderOf(int extra) {
        return extra >>> 16 & 0x7;
    }

    public static int ironOf(int extra) {
        return extra >>> 19 & 0xF;
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.BENZENE, this.benzeneStored(), BENZENE_CAPACITY),
                new TecTank(TankKind.METHANOL, this.methanolStored(), METHANOL_CAPACITY));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return switch (index) {
            case 0 -> this.benzene;
            case 1 -> this.methanol;
            default -> null;
        };
    }

    /**
     * Its status, its power setting, the colours chosen - each in its own colour - and what its gunpowder and iron still
     * serve, as Jade shows them; its benzene and methanol are Jade's own bars.
     */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component power = Upgrades.powerLine(this.power);
        if (power != null) {
            lines.accept(power);
        }
        if (this.chosen != 0) {
            lines.accept(Component.translatable("gui.nooktech.dye_works.chosen", colours(this.chosen, this.hasCopper())).withColor(TecText.QUIET));
        }
        if (this.gunpowderLeft > 0 || this.ironLeft > 0) {
            lines.accept(Component.translatable("gui.nooktech.dye_works.reserves", this.gunpowderLeft, this.ironLeft).withColor(TecText.QUIET));
        }
    }

    /**
     * The colours of {@code chosen} named, each in its dye's colour - one waiting for the copper it has not
     * ({@code copper} false) greyed - joined as its language lists things.
     */
    public static Component colours(int chosen, boolean copper) {
        List<Component> names = new ArrayList<>();
        for (Dye dye : Dye.ALL) {
            if ((chosen & dye.bit()) != 0) {
                MutableComponent name = Component.translatable("color.minecraft." + dye.getSerializedName());
                names.add(dye.needsCopper && !copper ? name.withColor(TecText.QUIET) : name.withColor(dye.textRgb()));
            }
        }
        MutableComponent list = Component.empty();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                list.append(Component.translatable("gui.nooktech.dye_works.separator"));
            }
            list.append(names.get(i));
        }
        return list;
    }

    // ---------------------------------------------------------------- its slots

    /**
     * What slot {@code slot} takes, as the client knows it too (SlotRules): gunpowder; an Iron Dust or an iron nugget;
     * Nookworks' methanol bottle; a Block of Copper in the catalyst slot. Its results only come out.
     */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case GUNPOWDER -> stack.is(Tags.Items.GUNPOWDERS);
            case IRON -> ironWorth(stack) > 0;
            case METHANOL -> stack.is(ModOil.METHANOL.get());
            case CATALYST -> stack.is(Tags.BlockItems.STORAGE_BLOCKS_COPPER.item());
            default -> false;
        };
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    /** Its gunpowder, iron and bottles in at its top and sides (the copper by hand, a fitting); its dyes out below. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && this.output.isResult(slot);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    // ---------------------------------------------------------------- kept and saved

    /** Its benzene and methanol go with it into its item, as every machine's liquids do. */
    @Override
    protected void heldFluids(Consumer<FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.benzene));
        out.accept(Tanks.held(this.methanol));
    }

    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (!Tanks.restore(this.benzene, fluid) && !Tanks.restore(this.methanol, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    /** What its gunpowder and iron still serve, into its item when it is broken, and its own when set down. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.gunpowderLeft > 0) {
            components.set(TecComponents.GUNPOWDER_LEFT.get(), this.gunpowderLeft);
        }
        if (this.ironLeft > 0) {
            components.set(TecComponents.IRON_LEFT.get(), this.ironLeft);
        }
    }

    /**
     * Its liquids come back by Nookworks' held fluids (super); an item of a Dye Works broken while its methanol was a count
     * keeps that count as {@code nooktech:methanol_held}, poured into its tank as Nookworks' methanol when it holds none.
     */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Integer held = components.get(TecComponents.METHANOL_HELD.get());
        if (held != null && held > 0 && this.methanolStored() == 0) {
            Tanks.set(this.methanol, MethanolStore.bottled(), Math.min(held, METHANOL_CAPACITY));
        }
        this.gunpowderLeft = Math.clamp(components.getOrDefault(TecComponents.GUNPOWDER_LEFT.get(), 0), 0, DYES_PER_GUNPOWDER);
        this.ironLeft = Math.clamp(components.getOrDefault(TecComponents.IRON_LEFT.get(), 0), 0, DYES_PER_IRON_DUST);
    }

    /** What its item keeps as components is left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("gunpowder_left");
        output.discard("iron_left");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.benzene.serialize(output.child("benzene"));
        this.methanol.serialize(output.child("methanol"));
        output.putInt("colours", this.chosen);
        output.putInt("next_colour", this.next);
        output.putInt("progress", this.progress);
        output.putInt("power", this.power);
        output.putInt("gunpowder_left", this.gunpowderLeft);
        output.putInt("iron_left", this.ironLeft);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("benzene").ifPresent(this.benzene::deserialize);
        // a Dye Works saved while its methanol was a count, before Nookworks had the liquid, has "methanol_held" instead:
        // read once, as that much of Nookworks' methanol, and saved as a tank from then on
        input.child("methanol").ifPresentOrElse(this.methanol::deserialize, () -> input.getInt("methanol_held")
                .ifPresent(held -> Tanks.set(this.methanol, MethanolStore.bottled(), Math.clamp(held, 0, METHANOL_CAPACITY))));
        this.chosen = input.getIntOr("colours", 0) & 0xFFF;
        this.next = Math.floorMod(input.getIntOr("next_colour", 0), Dye.ALL.length);
        this.progress = Math.max(0, input.getIntOr("progress", 0));
        this.power = Math.clamp(input.getIntOr("power", 0), 0, Upgrades.POWER_SPEED.length - 1);
        this.gunpowderLeft = Math.clamp(input.getIntOr("gunpowder_left", 0), 0, DYES_PER_GUNPOWDER);
        this.ironLeft = Math.clamp(input.getIntOr("iron_left", 0), 0, DYES_PER_IRON_DUST);
        this.output.load(input);
    }
}
