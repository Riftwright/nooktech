package dev.nooktech.enchanting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.experience.ExperienceBottling;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * The Enchantment Extractor (the user, 2026-10-27): takes one enchantment off an enchanted item onto a plain book, the
 * item keeping everything else - its other enchantments, its damage, its repair cost - exactly as it was; an enchanted
 * book with several enchantments is split so, one per book (a book of one has nothing to split and is not taken).
 * Which enchantment is the player's choice on its screen, kept as a kind: a line fed by hopper goes on taking that kind
 * off whatever comes in, and what comes in without it is handed on below unchanged. Curses never come off
 * ({@link #NOT_EXTRACTABLE}, the curses by default).
 * <p>
 * A job costs what an anvil would charge to put that enchantment back on from a book, in full - its anvil cost times
 * its level, in levels (at most {@link #MOST_LEVELS}, under the anvil's "too expensive") - paid in Nookworks' liquid
 * experience at a level-30 player's rate, as the Enchanter prices its levels ({@link #POINTS_PER_LEVEL} points a level,
 * 20 mB a point: Unbreaking III's 6 levels are 12,240 mB, the user's "about 12,000"); and 20 FE a
 * tick for ten seconds. The new book starts with no repair cost, as one from a table. Results go into the container below
 * as the other machines' (MachineIO.deliverBelow), the job waiting for room for both. A keeper with its liquid
 * experience, as the Enchanter.
 */
public class EnchantmentExtractorBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int BOOKS = 1;
    public static final int BOOK_OUT = 2;
    public static final int ITEM_OUT = 3;
    public static final int SLOTS = ITEM_OUT + 1;
    public static final int FE_PER_TICK = 20;
    public static final int CAPACITY = 20_000;
    public static final int MAX_INSERT = FE_PER_TICK * 40;
    public static final int WORK_TICKS = 200;
    /** The most levels a job costs: one under the anvil's "too expensive" (40), so another mod's dear enchantment comes off too. */
    public static final int MOST_LEVELS = 39;
    /**
     * The points a level costs: what a level-30 player pays a level, as the Enchanter's top job prices its three
     * (EnchanterBlockEntity.TOP_POINTS / 3 = 102). A low player would pay far less for the same levels at an anvil; the
     * machine charges the rate of a player who enchants at the top, so taking an enchantment off is never the cheap way
     * to experience-priced books (the user, 2026-10-27: "about 12,000 mB for Unbreaking III").
     */
    public static final int POINTS_PER_LEVEL = EnchanterBlockEntity.TOP_POINTS / EnchanterBlockEntity.LEVELS_PAID;
    /** Its tank: the dearest job and a little (39 levels are 79,560 mB). */
    public static final int TANK = 80_000;
    /** What never comes off: the curses, and whatever a data pack adds. */
    public static final TagKey<Enchantment> NOT_EXTRACTABLE = TagKey.create(Registries.ENCHANTMENT, NookTech.id("not_extractable"));
    private static final int[] IN = {INPUT, BOOKS};
    private static final int[] OUT = {BOOK_OUT, ITEM_OUT};

    private final FluidStacksResourceHandler experience = Tanks.tank(TANK, fluid -> fluid.defaultFluidState().is(ExperienceFluids.EXPERIENCE), true, false,
            this::setChanged);
    private final OutputBuffer output = new OutputBuffer(this.items, BOOK_OUT, 2).heldWhile(this::holdsOutput);
    private int progress;
    /** The kind it takes off, as chosen on its screen; null for none chosen. */
    private @Nullable ResourceKey<Enchantment> chosen;
    /** The chosen kind as its screen is sent it: an enchanted book of it (EnchantmentExtractorMenu), empty for none. */
    private final SimpleContainer shownKind = new SimpleContainer(1);
    /** On a client, the item it holds as the server last said (drawn in its clamp); on the server, what it last said. */
    private ItemStack shown = ItemStack.EMPTY;

    /** One enchantment on the item in it, as its screen lists it. */
    public record Entry(Holder<Enchantment> enchantment, int level) {
        public boolean extractable() {
            return EnchantmentExtractorBlockEntity.extractable(this.enchantment);
        }

        public int levels() {
            return EnchantmentExtractorBlockEntity.levels(this.enchantment, this.level);
        }

        public int experience() {
            return EnchantmentExtractorBlockEntity.experience(this.levels());
        }
    }

    public EnchantmentExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ENCHANTMENT_EXTRACTOR;
    }

    @Override
    public void openScreen(Player player) {
        this.syncShownKind();
        EnchantmentExtractorMenu.open(player, this);
    }

    public ResourceHandler<FluidResource> fluids() {
        return this.experience;
    }

    public int experience() {
        return this.experience.getAmountAsInt(0);
    }

    /**
     * The liquid its tank holds, for what a job leaves of it: whichever of #c:experience came in, as the Enchanter keeps
     * its own (the self-check of 2026-11-28: a job turned another mod's into Nookworks').
     */
    private net.minecraft.world.level.material.Fluid heldExperience() {
        return this.experience.getResource(0).getFluid();
    }

    public int ticksPerJob() {
        return MachineTuning.time(WORK_TICKS);
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK);
    }

    // ---------------------------------------------------------------- the rules

    /** Whether {@code enchantment} ever comes off (not a curse, nor else in {@link #NOT_EXTRACTABLE}). */
    public static boolean extractable(Holder<Enchantment> enchantment) {
        return !enchantment.is(NOT_EXTRACTABLE);
    }

    /** The levels an anvil charges for {@code enchantment} at {@code level} from a book, in full: its anvil cost times its level. */
    public static int levels(Holder<Enchantment> enchantment, int level) {
        return Math.clamp((long) Math.max(1, enchantment.value().getAnvilCost()) * Math.max(1, level), 1, MOST_LEVELS);
    }

    /** The liquid experience {@code levels} levels are: {@link #POINTS_PER_LEVEL} points each, 20 mB a point. */
    public static int experience(int levels) {
        return levels * POINTS_PER_LEVEL * ExperienceFluids.MB_PER_POINT;
    }

    /**
     * The enchantments on {@code stack} (an item's own, a book's stored), in the order its tooltip lists them - the
     * game's tooltip order, then the rest by name - so the screen's rows and the server's choice agree on both sides.
     */
    public static List<Entry> entries(ItemStack stack, HolderLookup.@Nullable Provider registries) {
        ItemEnchantments on = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        if (on.isEmpty()) {
            return List.of();
        }
        List<Entry> list = new ArrayList<>();
        HolderSet<Enchantment> order = HolderSet.empty();
        if (registries != null) {
            Optional<HolderSet.Named<Enchantment>> named = registries.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.TOOLTIP_ORDER);
            if (named.isPresent()) {
                order = named.get();
            }
        }
        for (Holder<Enchantment> enchantment : order) {
            int level = on.getLevel(enchantment);
            if (level > 0) {
                list.add(new Entry(enchantment, level));
            }
        }
        HolderSet<Enchantment> listed = order;
        on.entrySet().stream().filter(e -> !listed.contains(e.getKey()))
                .sorted(Comparator.comparing(e -> e.getKey().getRegisteredName()))
                .forEach(e -> list.add(new Entry(e.getKey(), e.getIntValue())));
        return List.copyOf(list);
    }

    /** Whether {@code stack} goes in its item's place: anything enchanted, but a book of only one enchantment. */
    public static boolean takesInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ItemEnchantments on = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        return stack.is(Items.ENCHANTED_BOOK) ? on.size() > 1 : !on.isEmpty();
    }

    /** What slot {@code slot} takes, on either side (SlotRules): an enchanted thing, plain books. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> takesInput(stack);
            case BOOKS -> stack.is(Items.BOOK);
            default -> false;
        };
    }

    // ---------------------------------------------------------------- the choice

    public @Nullable ResourceKey<Enchantment> chosen() {
        return this.chosen;
    }

    /** Chooses the kind it takes off ({@code null} for none), its job started over. */
    public void choose(@Nullable ResourceKey<Enchantment> kind) {
        if (kind == null ? this.chosen == null : kind.equals(this.chosen)) {
            return;
        }
        this.chosen = kind;
        this.progress = 0;
        this.syncShownKind();
        this.setChanged();
    }

    /**
     * Its screen's row {@code row} clicked: that enchantment of the item in it becomes the kind it takes off, or, already
     * the kind, is chosen no more. A curse's row does nothing. Whether anything changed.
     */
    public boolean clickRow(int row) {
        if (this.level == null) {
            return false;
        }
        List<Entry> rows = entries(this.items.get(INPUT), this.level.registryAccess());
        if (row < 0 || row >= rows.size() || !rows.get(row).extractable()) {
            return false;
        }
        Optional<ResourceKey<Enchantment>> key = rows.get(row).enchantment().unwrapKey();
        if (key.isEmpty()) {
            return false;
        }
        this.choose(key.get().equals(this.chosen) ? null : key.get());
        return true;
    }

    /** The chosen kind, sent to its screen as a slot is (an enchanted book of it): see EnchantmentExtractorMenu. */
    public Container shownKind() {
        return this.shownKind;
    }

    private void syncShownKind() {
        ItemStack book = ItemStack.EMPTY;
        if (this.chosen != null && this.level != null) {
            book = this.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(this.chosen)
                    .map(holder -> EnchantmentHelper.createBook(new EnchantmentInstance(holder, 1))).orElse(ItemStack.EMPTY);
        }
        if (!ItemStack.matches(book, this.shownKind.getItem(0))) {
            this.shownKind.setItem(0, book);
        }
    }

    /** The chosen kind's enchantment on {@code stack}, as one it may take off; null when it has none such. */
    private @Nullable Entry target(ItemStack stack) {
        if (this.chosen == null || this.level == null) {
            return null;
        }
        for (Entry entry : entries(stack, this.level.registryAccess())) {
            if (entry.enchantment().is(this.chosen)) {
                return entry.extractable() ? entry : null;
            }
        }
        return null;
    }

    /** The job for what is in it now: the enchantment to take off, or null for none (nothing in it, nothing chosen, or not on it). */
    public @Nullable Entry job() {
        ItemStack input = this.items.get(INPUT);
        return input.isEmpty() || !takesInput(input) ? null : this.target(input);
    }

    // ---------------------------------------------------------------- work

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnchantmentExtractorBlockEntity machine) {
        ServerLevel server = (ServerLevel) level;
        machine.output.flush(server, pos);
        machine.syncShownKind();
        machine.showItem(level, pos);
        ItemStack input = machine.items.get(INPUT);
        Entry job = machine.job();
        if (machine.output.blocked()) {
            machine.setStatus(machine.tecOutputWaits());
        } else if (input.isEmpty()) {
            machine.progress = 0;
            machine.setStatus(machine.tecIdleOrHeld(machine.output));
        } else if (machine.chosen == null) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_CHOICE);
        } else if (job == null) {
            // not the chosen kind on it (or a curse, or a book of one): handed on below as it came
            machine.progress = 0;
            if (!machine.redstoneAllows()) {
                machine.setStatus(TecStatus.REDSTONE);
            } else if (!machine.output.fits(input)) {
                machine.setStatus(machine.tecOutputWaits());
            } else {
                machine.output.store(machine.items.get(INPUT).split(input.getCount()));
                machine.setStatus(machine.tecIdleOrHeld(machine.output));
                machine.output.flush(server, pos);
                machine.setChanged();
            }
        } else if (machine.items.get(BOOKS).isEmpty()) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_BOOK);
        } else if (machine.experience() < job.experience()) {
            machine.setStatus(TecStatus.NO_EXPERIENCE);
        } else if (!machine.redstoneAllows()) {
            machine.setStatus(TecStatus.REDSTONE);
        } else if (!machine.output.fits(List.of(machine.stripped(input, job), new ItemStack(Items.ENCHANTED_BOOK)))) {
            machine.setStatus(machine.tecOutputWaits());
        } else {
            double exact = machine.energyPerTick();
            if (machine.energyStored() < machine.tickCost(exact)) {
                machine.setStatus(TecStatus.NO_POWER);
            } else {
                machine.payTick(exact);
                machine.setStatus(TecStatus.RUNNING);
                if (++machine.progress >= machine.ticksPerJob()) {
                    machine.progress = 0;
                    machine.extract(job);
                    // the grindstone's rasp as the enchantment comes away, the table's chime as it takes to the page
                    server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
                    server.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8F,
                            server.getRandom().nextFloat() * 0.1F + 0.9F);
                    machine.output.flush(server, pos);
                }
                machine.setChanged();
            }
        }
        machine.showLamp(level, pos);
    }

    /** One of {@code input} with {@code job}'s enchantment taken off, all else as it was (damage, repair cost, name...). */
    private ItemStack stripped(ItemStack input, Entry job) {
        ItemStack one = input.copyWithCount(1);
        EnchantmentHelper.updateEnchantments(one, enchantments -> enchantments.removeIf(e -> e.equals(job.enchantment())));
        return one;
    }

    /** The job done: the enchantment onto a book, the item without it, a book and the experience paid. */
    private void extract(Entry job) {
        ItemStack input = this.items.get(INPUT);
        ItemStack rest = this.stripped(input, job);
        input.shrink(1);
        this.items.get(BOOKS).shrink(1);
        Tanks.set(this.experience, this.heldExperience(), this.experience() - job.experience());
        this.output.store(EnchantmentHelper.createBook(new EnchantmentInstance(job.enchantment(), job.level())));
        this.output.store(rest);
        dev.nooktech.advancement.TecStats.credit(this.level, this.owner(), dev.nooktech.advancement.TecStats.ENCHANTMENTS_EXTRACTED, 1);
    }

    /** Another item clicked in over the one being worked starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == INPUT) {
            this.progress = 0;
        }
    }

    /** Tells clients near it the item in it when it changes, for its clamp to hold (EnchantmentExtractorRenderer). */
    private void showItem(Level level, BlockPos pos) {
        ItemStack input = this.items.get(INPUT);
        if (!ItemStack.isSameItemSameComponents(input, this.shown)) {
            this.shown = input.copyWithCount(Math.min(1, input.getCount()));
            level.sendBlockUpdated(pos, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The item in its clamp, as a client was told; empty for none. */
    public ItemStack shownItem() {
        return this.shown;
    }

    /**
     * Pours the bucket or bottle of liquid experience {@code player} holds in {@code hand} into it, giving back the empty,
     * as the Enchanter takes one: whether it all went in.
     */
    public boolean pourFrom(Player player, InteractionHand hand, ItemStack stack) {
        if (stack.is(ModItems.LIQUID_EXPERIENCE_BOTTLE.get())) {
            if (!Move.insertExactly(this.experience, FluidResource.of(ExperienceFluids.SOURCE.get()), ExperienceBottling.BOTTLE)) {
                return false;
            }
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
            player.level().playSound(null, this.worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.2F);
            return true;
        }
        return FluidUtil.interactWithFluidHandler(player, hand, this.worldPosition, Tanks.fillOnly(this.experience), null);
    }

    // ---------------------------------------------------------------- its screen and Jade

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.EXPERIENCE, this.experience(), TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.experience : null;
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    /** The liquid experience its job takes, for its screen to say when there is too little. */
    @Override
    public int guiExtra() {
        Entry job = this.job();
        return job == null ? 0 : job.experience();
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return this.ticksPerJob();
    }

    /** Its status, and the kind it takes off, as Jade shows them. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        ItemStack kind = this.shownKind.getItem(0);
        for (Entry entry : entries(kind, this.level == null ? null : this.level.registryAccess())) {
            lines.accept(Component.translatable("gui.nooktech.enchantment_extractor.chosen", entry.enchantment().value().description())
                    .withColor(TecText.QUIET));
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? OUT : IN;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && (slot == BOOK_OUT || slot == ITEM_OUT);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    // ---------------------------------------------------------------- keeping and saving

    /** Its liquid experience, kept in its item when it is broken and poured back when set down, as the Enchanter's. */
    @Override
    protected void heldFluids(Consumer<FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.experience));
    }

    @Override
    protected void restoreFluid(FluidStack fluid) {
        if (!Tanks.restore(this.experience, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.storeNullable("chosen_enchantment", ResourceKey.codec(Registries.ENCHANTMENT), this.chosen);
        this.experience.serialize(output.child("experience"));
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.chosen = input.read("chosen_enchantment", ResourceKey.codec(Registries.ENCHANTMENT)).orElse(null);
        input.child("experience").ifPresent(this.experience::deserialize);
        this.output.load(input);
        this.shown = input.read("shown_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    /** A client is told only the item in it, for its clamp. */
    @Override
    public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.store("shown_item", ItemStack.OPTIONAL_CODEC, this.items.get(INPUT).copyWithCount(Math.min(1, this.items.get(INPUT).getCount())));
        return output.buildResult();
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        this.shown = input.read("shown_item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
