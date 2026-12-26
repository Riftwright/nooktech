package dev.nooktech.loom;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.databank.BankUser;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BannerPatternTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Powered Loom (電動機織り機; the user, 2026-11-22: an automatic loom, one of the machines that use what a Data Bank
 * has collected): it weaves one banner over and over - the design set on its screen ({@link BannerDesign}: a plain
 * banner's colour and up to six layers) - from plain banners and dyes, a dye a layer, as a loom spends them. Each
 * layer's dye has its own stock slot, which takes that colour alone, as the Powered Crafter's cells do; banners and dyes
 * go in from above or the sides, the woven banner out of the bottom.
 * <p>
 * The patterns that want a banner pattern item at a loom want one here: in its pattern slot, kept as a loom keeps it -
 * or learnt by a Data Bank with power beside it, any number of them at once. A layer whose pattern it has neither way
 * stops it, and it says so.
 * <p>
 * Twenty ticks a layer at 10 FE/t; its shuttle flies, so a speed gear makes it faster at the gears' power. A design
 * changed over stock the new one does not use hands that stock down. It counts as one of its bank's uses.
 * <p>
 * A hidden layer ({@link BannerDesign.Layer#hidden}) is not woven: its pattern is not wanted, nor its dye, nor its
 * time. Its slot still takes its dye and keeps what it has, so a layer hidden for a look and shown again sends nothing
 * down.
 */
public class PoweredLoomBlockEntity extends TecMachineBlockEntity implements BankUser {
    public static final int BANNER = 0;
    public static final int FIRST_DYE = 1;
    public static final int DYES = BannerDesign.MAX;
    public static final int PATTERN = FIRST_DYE + DYES;
    public static final int OUTPUT = PATTERN + 1;
    public static final int GEAR = OUTPUT + 1;
    public static final int FE_PER_TICK = 10;
    public static final int TICKS_PER_LAYER = 20;
    public static final int CAPACITY = 10_000;
    /**
     * What it takes in a tick: enough for its top gear's draw (velarium's x32) and the whole of what a Data Bank beside
     * it may draw on it (a hundred a use, six at most), with room to fill its store - as the Powered Smithing Table's
     * (r2, Gemini I-06: at 640 a geared loom paying for a bank of six fell short).
     */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 4;
    private static final int[] FROM_ABOVE_AND_SIDES = {BANNER, FIRST_DYE, FIRST_DYE + 1, FIRST_DYE + 2, FIRST_DYE + 3, FIRST_DYE + 4, FIRST_DYE + 5};
    private static final int[] FROM_BELOW = {OUTPUT};

    private BannerDesign design = BannerDesign.EMPTY;
    /** How far through the banner being woven, in ungeared ticks (a banner is done at {@link #job}). */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, OUTPUT, 1).heldWhile(this::holdsOutput);

    public PoweredLoomBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.POWERED_LOOM.get(), pos, state, GEAR + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.POWERED_LOOM;
    }

    @Override
    public void openScreen(Player player) {
        PoweredLoomMenu.open(player, this);
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    public @Nullable MobDataBankBlockEntity bank() {
        return this.level == null ? null : MobDataBankBlockEntity.besideUser(this.level, this.worldPosition);
    }

    @Override
    public boolean drawForBank(long cost) {
        return this.payBank(cost);
    }

    public BannerDesign design() {
        return this.design;
    }

    /** Sets the banner it weaves. The one in work starts over. */
    public void setDesign(BannerDesign design) {
        if (design.equals(this.design)) {
            return;
        }
        this.design = design;
        this.progress = 0;
        this.strayNow = true; // what the design before took goes down at its next tick, not at the next beat
        this.setChanged();
    }

    /** Set by a change of design: stock the new one does not take is handed down at the next tick. Not saved. */
    private boolean strayNow;

    /** Whether slot {@code slot} holds stock its design takes: never a banner or a dye of the design before. */
    private boolean stocked(int slot) {
        ItemStack held = this.items.get(slot);
        return !held.isEmpty() && this.canPlaceItem(slot, held);
    }

    /**
     * Whether a stock slot still holds what its design does not take: a banner of another colour, a dye that is no
     * layer's, on its way down - or with no room below. While one does it weaves nothing: counted as stock, three white
     * banners left over a full chest were woven black, and red dye into a blue stripe (r2, Gemini C-01).
     */
    private boolean stray() {
        for (int slot = BANNER; slot < PATTERN; slot++) {
            ItemStack held = this.items.get(slot);
            if (!held.isEmpty() && !this.canPlaceItem(slot, held)) {
                return true;
            }
        }
        return false;
    }

    /** The pattern of id {@code id}, as the world knows it; null for one that is gone. */
    private Holder.@Nullable Reference<BannerPattern> pattern(Identifier id) {
        return this.level == null ? null
                : this.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, id)).orElse(null);
    }

    /**
     * Whether its design has a layer whose pattern only the bank beside it gives: not one of the plain ones, nor its own
     * slot's.
     */
    private boolean fromBank() {
        var patterns = this.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        for (BannerDesign.Layer layer : this.design.woven()) {
            Holder<BannerPattern> pattern = this.pattern(layer.pattern());
            if (pattern != null && !plain(patterns, pattern) && !gives(this.items.get(PATTERN), pattern)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether it can lay the pattern of id {@code id} now: one a loom lays with no item; one of the item in its pattern
     * slot; or one of an item a Data Bank with power beside it has learnt.
     */
    public boolean has(Identifier id) {
        return this.has(id, false);
    }

    /** {@link #has(Identifier)}, with {@code anyway} a bank short of power counted too. */
    private boolean has(Identifier id, boolean anyway) {
        Holder<BannerPattern> pattern = this.pattern(id);
        if (pattern == null) {
            return false;
        }
        if (plain(this.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN), pattern) || gives(this.items.get(PATTERN), pattern)) {
            return true;
        }
        MobDataBankBlockEntity bank = this.bank();
        if (bank != null && (anyway || bank.powered())) {
            for (Identifier item : bank.collected(Collected.Kind.PATTERNS)) {
                if (gives(new ItemStack(BuiltInRegistries.ITEM.getOptional(item).orElse(net.minecraft.world.item.Items.AIR)), pattern)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether a loom lays {@code pattern} with no item: asked of the registry's tag, as the game's own loom asks (a
     * client's holders do not answer for their tags themselves: asked so, every pattern read as wanting an item there).
     */
    public static boolean plain(HolderGetter<BannerPattern> patterns, Holder<BannerPattern> pattern) {
        return patterns.get(BannerPatternTags.NO_ITEM_REQUIRED).map(set -> set.contains(pattern)).orElse(false);
    }

    /** Whether the banner pattern item {@code stack} gives a loom {@code pattern}. */
    public static boolean gives(ItemStack stack, Holder<BannerPattern> pattern) {
        HolderSet<BannerPattern> given = stack.get(DataComponents.PROVIDES_BANNER_PATTERNS);
        return given != null && given.contains(pattern);
    }

    /** Whether only power keeps a pattern from it: every layer woven could be laid, the bank beside it short of power. */
    private boolean bankShortOfPower() {
        return this.design.layers().stream().allMatch(layer -> layer.hidden() || this.has(layer.pattern(), true));
    }

    /** The first layer woven whose pattern it cannot lay now, or -1. */
    public int missingPattern() {
        for (int i = 0; i < this.design.layers().size(); i++) {
            if (!this.design.layers().get(i).hidden() && !this.has(this.design.layers().get(i).pattern())) {
                return i;
            }
        }
        return -1;
    }

    /** A banner's work: twenty ticks a layer woven, the server's machine time on it. */
    public int job() {
        return Math.max(1, MachineTuning.time(this.ticksAsMade()));
    }

    /** {@link #job} as made, before the server's machine time. */
    private int ticksAsMade() {
        return TICKS_PER_LAYER * Math.max(1, this.design.woven().size());
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, this.ticksAsMade()) * this.gear().energy();
    }

    /** Whether every layer woven has its dye in stock. */
    private boolean dyed() {
        for (int i = 0; i < this.design.layers().size(); i++) {
            if (!this.design.layers().get(i).hidden() && !this.stocked(FIRST_DYE + i)) {
                return false;
            }
        }
        return true;
    }

    /**
     * What it weaves: the banner of its design, on the plain banner it has in, its name and whatever else it carries kept
     * as vanilla's loom keeps them; empty with no layer set or every one hidden.
     */
    public ItemStack made() {
        if (this.design.woven().isEmpty() || this.level == null) {
            return ItemStack.EMPTY;
        }
        ItemStack woven = this.design.banner(this.level.registryAccess());
        ItemStack plain = this.items.get(BANNER);
        if (plain.isEmpty() || !takes(BANNER, plain, this.design)) {
            return woven;
        }
        ItemStack made = plain.copyWithCount(1);
        made.set(DataComponents.BANNER_PATTERNS, woven.get(DataComponents.BANNER_PATTERNS));
        return made;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PoweredLoomBlockEntity loom) {
        ServerLevel server = (ServerLevel) level;
        loom.output.flush(server, pos);
        if (loom.strayNow || level.getGameTime() % OutputBuffer.BEAT == 0) {
            loom.strayNow = false;
            loom.handDownStray(server, pos);
        }
        ItemStack made = loom.made();
        if (made.isEmpty()) {
            loom.progress = 0;
            loom.setStatus(TecStatus.NO_DESIGN);
        } else if (loom.missingPattern() >= 0) {
            if (!loom.bankShortOfPower()) {
                loom.progress = 0;
            } // else held, as the Enchanter holds its job: zeroed, a supply under the bank's draw never finished a banner
            loom.setStatus(TecStatus.NO_BANNER_PATTERN);
        } else if (loom.stray()) {
            // stock of the design before with nowhere to go down to: it waits on that, as on a full result slot
            loom.progress = 0;
            loom.setStatus(loom.tecOutputWaits());
        } else if (!loom.stocked(BANNER)) {
            loom.progress = 0;
            loom.setStatus(loom.tecIdleOrHeld(loom.output));
        } else if (!loom.dyed()) {
            loom.progress = 0;
            loom.setStatus(TecStatus.NO_DYE);
        } else if (!loom.output.fits(made)) {
            loom.setStatus(loom.tecOutputWaits());
        } else if (!loom.redstoneAllows()) {
            loom.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = loom.energyPerTick();
            if (loom.energyStored() < loom.tickCost(exact)) {
                loom.setStatus(TecStatus.NO_POWER);
            } else {
                loom.payTick(exact);
                loom.setStatus(TecStatus.RUNNING);
                loom.work(server, pos, made);
                loom.setChanged();
            }
        }
        loom.showLamp(level, pos);
    }

    /**
     * Stock its design no longer uses - a banner of another colour, a dye that is no layer's - goes down, uncut; stopped
     * by redstone, it waits, as what it wove does.
     */
    private void handDownStray(ServerLevel level, BlockPos pos) {
        if (this.holdsOutput()) {
            return;
        }
        for (int slot = BANNER; slot < PATTERN; slot++) {
            ItemStack held = this.items.get(slot);
            if (!held.isEmpty() && !this.canPlaceItem(slot, held)) {
                this.items.set(slot, OutputBuffer.handDown(level, pos, held));
                this.setChanged();
            }
        }
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and every banner's worth done woven - a plain banner and a dye a
     * layer used up - while it has them and room for the banner.
     */
    private void work(ServerLevel level, BlockPos pos, ItemStack made) {
        int job = this.job();
        this.progress += this.gear().speed();
        while (this.progress >= job) {
            if (!this.stocked(BANNER) || !this.dyed() || !this.output.fits(made)) {
                break;
            }
            this.progress -= job;
            this.items.get(BANNER).shrink(1);
            for (int i = 0; i < this.design.layers().size(); i++) {
                if (!this.design.layers().get(i).hidden()) {
                    this.items.get(FIRST_DYE + i).shrink(1);
                }
            }
            this.output.store(made.copy());
            if (this.fromBank() && this.bank() instanceof MobDataBankBlockEntity bank) { // a pattern of the bank's lent
                bank.lent(level, dev.nooktech.advancement.TecTriggers.LOOM_FROM_BANK);
            }
        }
        this.progress = Math.min(this.progress, job);
        this.output.flush(level, pos);
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, this.job());
    }

    @Override
    public int guiProgressMax() {
        return this.job();
    }

    /** Its status, how many layers it weaves, and the gear fitted in it. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        if (!this.design.woven().isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.powered_loom.design", this.design.woven().size()).withColor(TecText.QUIET));
        }
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    /**
     * What slot {@code slot} takes with {@code design} set, on either side: a plain banner of its colour; each layer's
     * dye in that layer's slot (a hidden layer's too, kept for when it is shown); a banner pattern item; a speed gear.
     */
    public static boolean takes(int slot, ItemStack stack, BannerDesign design) {
        if (stack.isEmpty()) {
            return false;
        }
        if (slot == BANNER) {
            return stack.getItem() instanceof BannerItem banner && banner.getColor() == design.base()
                    && stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty();
        }
        if (slot >= FIRST_DYE && slot < FIRST_DYE + DYES) {
            int layer = slot - FIRST_DYE;
            DyeColor dye = stack.get(DataComponents.DYE);
            return layer < design.layers().size() && dye == design.layers().get(layer).colour();
        }
        return slot == PATTERN ? stack.has(DataComponents.PROVIDES_BANNER_PATTERNS) : slot == GEAR && SpeedGear.of(stack) != null;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack, this.design);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot == OUTPUT;
    }

    /** Broken, it drops what it kept back for want of room, with its slots. */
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
        output.putDouble("progress", this.progress);
        output.store("design", BannerDesign.CODEC, this.design);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        this.design = input.read("design", BannerDesign.CODEC).orElse(BannerDesign.EMPTY);
        this.output.load(input);
    }
}
