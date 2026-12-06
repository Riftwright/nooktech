package dev.nooktech.enchanting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nookworks.experience.ExperienceBottling;
import dev.nookworks.experience.ExperienceFluids;
import dev.nookworks.experience.Move;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

/**
 * The Enchanter: an enchanting table run on power and Nookworks' liquid experience. It needs no bookshelves (the user,
 * 2026-10-25: its recipe takes many books instead): it always works the table's third choice at the table's top level,
 * 30, as a player at a table with fifteen bookshelves would be shown it - the table's own enchantments (drawn anew after
 * every job, as a player's choices are after they enchant), a book's one fewer when it rolls more than one, three lapis,
 * and the three levels a player of that level pays - in liquid experience, 306 points at Nookworks' 20 mB a point -
 * piped in, or poured from a bucket or bottle by hand. Ten seconds on power a job (no gear: nothing in it turns); what it enchants goes into the container below.
 * Broken, it keeps its liquid experience in its item as a Copper Tank keeps its contents, and so is a keeper (any tool
 * or a bare hand, no explosion breaks it) - unlike Nookworks' own experience blocks, which pour theirs out as orbs: a
 * machine holding four jobs' worth is moved, not emptied (DECISIONS, the finishing pass). Its item keeps its seed too,
 * so the level it shows is not drawn again by breaking it and setting it down.
 * <p>With a Mob Data Bank beside it (the user, 2026-11-05: 「いつでも好きなを付けられる」), its screen gains the bank's tab:
 * the enchantments the bank has learnt, one chosen to put on at any level up to the one learnt - on a book, an item that
 * takes it, or one already enchanted with nothing it clashes with (so a tool takes several, one job each). Such a job
 * costs what the Enchantment Extractor charges to take that enchantment off - an anvil's full price in levels, at a
 * level-30 player's rate - with the three lapis and the power and time of any job. The bank must have power.
 */
public class EnchanterBlockEntity extends TecMachineBlockEntity {
    public static final int INPUT = 0;
    public static final int LAPIS = 1;
    public static final int RESULT = 2;
    /** Where a speed gear was fitted before it took none: given back from a save that has one. */
    private static final int OLD_GEAR = 3;
    public static final int FE_PER_TICK = 20;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: forty times its draw, so a store run down fills again in a few seconds. */
    public static final int MAX_INSERT = FE_PER_TICK * 40;
    public static final int WORK_TICKS = 200;
    /** The table's choice it works: the third, which takes three lapis and three levels. */
    public static final int CHOICE = 2;
    public static final int LAPIS_COST = CHOICE + 1;
    public static final int LEVELS_PAID = CHOICE + 1;
    /** The table's top level, the one it always works at: the third choice with fifteen bookshelves round a table. */
    public static final int TOP_LEVEL = 30;
    /** The enchanting power it tells NeoForge's EnchantmentLevelSetEvent: a table's with fifteen bookshelves round it. */
    public static final int TABLE_POWER = 15;
    /** Experience points a job at the top level takes: the levels from 27 to 30. */
    public static final int TOP_POINTS = points(TOP_LEVEL);
    /** The liquid experience a job at the top level takes. */
    public static final int TOP_COST = TOP_POINTS * ExperienceFluids.MB_PER_POINT;
    /**
     * Four jobs at the top level, or the dearest job a Data Bank choice can cost if that is more - the Enchantment
     * Extractor's tank, priced the same way: at four top jobs a choice dearer than twelve levels (Thorns III, Swift Sneak
     * III and more) waited on a tank that could never hold it (r21 review, T09-1).
     */
    public static final int TANK = Math.max(TOP_COST * 4, EnchantmentExtractorBlockEntity.TANK);
    /** How often it works out its next job anew, in ticks: another mod's answer to the level may change. */
    private static final int PLAN_TICKS = 20;
    private static final int[] FROM_ABOVE = {INPUT};
    private static final int[] FROM_SIDES = {LAPIS};
    private static final int[] FROM_BELOW = {RESULT};

    private final FluidStacksResourceHandler experience = Tanks.tank(TANK, fluid -> fluid.defaultFluidState().is(ExperienceFluids.EXPERIENCE), true, false,
            this::setChanged);
    private final OutputBuffer output = new OutputBuffer(this.items, RESULT, 1).heldWhile(this::holdsOutput);
    private int progress;
    /**
     * Its enchanting seed, as a player's: the same choice until it enchants, then a new one. Drawn here for one set down
     * new; kept in its item when it is broken ({@link #collectImplicitComponents}).
     */
    private int seed = RandomSource.create().nextInt();
    /** The next job, worked out for what is in it; null until it is (see {@link #plan}). */
    private @Nullable Plan plan;
    /** The enchantment chosen from the Data Bank beside it; null to work the table's choice. */
    private @Nullable Identifier choice;
    /** The level the chosen enchantment is put on at. */
    private int choiceLevel;

    /**
     * Its next job, as the table's third choice shows itself to a player: for {@code item} (one of what is in it, empty
     * for none), at {@code seed}, the {@code level} it works at and the {@code enchantments} that puts on the item (none
     * for no item, or none the table has for it at that level).
     */
    public record Plan(int seed, ItemStack item, int level, List<EnchantmentInstance> enchantments) {
        /** The liquid experience the job takes. */
        public int experience() {
            return points(this.level) * ExperienceFluids.MB_PER_POINT;
        }
    }

    public EnchanterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.ENCHANTER.get(), pos, state, RESULT + 1, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.ENCHANTER;
    }

    public ResourceHandler<FluidResource> fluids() {
        return this.experience;
    }

    public int experience() {
        return this.experience.getAmountAsInt(0);
    }

    /**
     * The liquid its tank holds, for what a job leaves of it: whichever of #c:experience came in, another mod's as
     * Nookworks' - a job turned another mod's into Nookworks' (the self-check of 2026-11-28; as the Stirring Tank's soul
     * stirring keeps what each of its tanks holds, mixin.StirringTankMixin).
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

    /** Whether {@code stack} takes an enchantment at the table: enchantable, not enchanted yet. */
    public static boolean enchantable(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.BOOK) || stack.isEnchantable());
    }

    /**
     * Experience points of the levels a player of {@code level} pays for the table's third choice: the three under it
     * (27 to 30 for 306 at level 30), as a player's bar fills them (Player#getXpNeededForNextLevel). The table offers
     * that choice from level 3.
     */
    public static int points(int level) {
        int top = Math.max(level, LEVELS_PAID);
        int points = 0;
        for (int l = top - LEVELS_PAID; l < top; l++) {
            points += l >= 30 ? 112 + (l - 30) * 9 : l >= 15 ? 37 + (l - 15) * 5 : 7 + l * 2;
        }
        return points;
    }

    /**
     * The job the table's third choice at its top level would be for {@code input} at {@code seed} at {@code pos}: level
     * 30, handed to NeoForge's EnchantmentLevelSetEvent as a table with fifteen bookshelves hands it (another mod may
     * change it, or take the choice away with 0); then the enchantments, drawn as the table draws that choice's.
     */
    public static Plan plan(ServerLevel level, BlockPos pos, int seed, ItemStack input) {
        ItemStack one = input.copyWithCount(1);
        if (!takes(INPUT, input)) {
            return new Plan(seed, one, TOP_LEVEL, List.of());
        }
        int cost = EventHooks.onEnchantmentLevelSet(level, pos, CHOICE, TABLE_POWER, one, TOP_LEVEL);
        return new Plan(seed, one, cost, cost <= 0 ? List.of() : enchantments(level.registryAccess(), seed, one, cost));
    }

    /**
     * What the table's third choice at {@code level} puts on {@code item} for {@code seed}: its own pool of enchantments,
     * and a book's one fewer when it draws more than one - the table's rule, so a book is no richer from the machine.
     */
    public static List<EnchantmentInstance> enchantments(RegistryAccess access, int seed, ItemStack item, int level) {
        Optional<HolderSet.Named<Enchantment>> pool = access.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.IN_ENCHANTING_TABLE);
        if (pool.isEmpty()) {
            return List.of();
        }
        RandomSource random = RandomSource.create(seed + CHOICE);
        List<EnchantmentInstance> list = new ArrayList<>(EnchantmentHelper.selectEnchantment(random, item, level, pool.get().stream()));
        if (item.is(Items.BOOK) && list.size() > 1) {
            list.remove(random.nextInt(list.size()));
        }
        return List.copyOf(list);
    }

    /** Its next job for what is in it now, worked out again when the item or its seed change. */
    private Plan plan(ServerLevel level) {
        ItemStack input = this.items.get(INPUT);
        Plan plan = this.plan;
        if (plan == null || plan.seed() != this.seed || !ItemStack.isSameItemSameComponents(plan.item(), input)) {
            plan = plan(level, this.worldPosition, this.seed, input);
            this.plan = plan;
        }
        return plan;
    }

    // ---------------------------------------------------------------- the Data Bank's enchantments

    /** An enchantment the bank has learnt, as the screen's list and the server's choice both order it. */
    public record Learnt(Holder<Enchantment> enchantment, int level) {}

    /** The rows of the bank's list for {@code memory} (the bank's enchantments as a book's): in id order, on either side. */
    public static List<Learnt> rows(ItemEnchantments memory) {
        List<Learnt> rows = new ArrayList<>();
        for (var entry : memory.entrySet()) {
            rows.add(new Learnt(entry.getKey(), entry.getIntValue()));
        }
        rows.sort(Comparator.comparing(row -> row.enchantment().unwrapKey().map(key -> key.identifier().toString()).orElse("")));
        return rows;
    }

    /** The Data Bank beside it; null for none. */
    public @Nullable MobDataBankBlockEntity bank() {
        return this.level == null ? null : MobDataBankBlockEntity.besideEnchanter(this.level, this.worldPosition);
    }

    /** The bank beside it as its screen shows it: 0 none, 1 there without power, 2 there with power. */
    public int bankState() {
        MobDataBankBlockEntity bank = this.bank();
        return bank == null ? 0 : bank.powered() ? 2 : 1;
    }

    /**
     * The bank's enchantments as an enchanted book's stored ones, for its screen: a plain book for a bank that has learnt
     * none, nothing for no bank.
     */
    public ItemStack memoryBook() {
        MobDataBankBlockEntity bank = this.bank();
        if (bank == null || this.level == null) {
            return ItemStack.EMPTY;
        }
        ItemEnchantments.Mutable memory = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        var lookup = this.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        bank.enchantments().forEach((id, level) -> lookup.get(ResourceKey.create(Registries.ENCHANTMENT, id))
                .ifPresent(enchantment -> memory.set(enchantment, level)));
        if (memory.keySet().isEmpty()) {
            return new ItemStack(Items.BOOK);
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, memory.toImmutable());
        return book;
    }

    /** The enchantment chosen, resolved; null for the table's choice or one the game no longer has. */
    public @Nullable Holder<Enchantment> chosen() {
        if (this.choice == null || this.level == null) {
            return null;
        }
        return this.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, this.choice))
                .map(holder -> (Holder<Enchantment>) holder).orElse(null);
    }

    public int choiceLevel() {
        return this.choiceLevel;
    }

    /** The choice as a book of it, for its screen: an enchanted book of the one enchantment at its level, or nothing. */
    public ItemStack choiceBook() {
        Holder<Enchantment> chosen = this.chosen();
        if (chosen == null) {
            return ItemStack.EMPTY;
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable one = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        one.set(chosen, this.choiceLevel);
        book.set(DataComponents.STORED_ENCHANTMENTS, one.toImmutable());
        return book;
    }

    /** Row {@code row} of the bank's list clicked: that enchantment chosen at the highest level learnt. */
    public boolean choose(int row) {
        MobDataBankBlockEntity bank = this.bank();
        List<Learnt> rows = rows(this.memoryBook().getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
        if (bank == null || !bank.powered() || row < 0 || row >= rows.size()) {
            return false;
        }
        Learnt picked = rows.get(row);
        this.choice = picked.enchantment().unwrapKey().map(key -> key.identifier()).orElse(null);
        this.choiceLevel = picked.level();
        this.chose();
        return true;
    }

    /** The table's choice again, as with no bank. */
    public boolean chooseTable() {
        this.choice = null;
        this.chose();
        return true;
    }

    /** The chosen level a step up or down, between 1 and the highest the bank has learnt. */
    public boolean stepLevel(int by) {
        MobDataBankBlockEntity bank = this.bank();
        if (this.choice == null || bank == null) {
            return false;
        }
        int top = Math.max(1, bank.learnt(this.choice));
        this.choiceLevel = Math.clamp(this.choiceLevel + by, 1, top);
        this.chose();
        return true;
    }

    private void chose() {
        this.progress = 0;
        this.setChanged();
    }

    /** Sets the choice, for tests. */
    public void chooseForTest(@Nullable Identifier enchantment, int level) {
        this.choice = enchantment;
        this.choiceLevel = level;
        this.chose();
    }

    /**
     * Whether {@code enchantment} at {@code level} goes on {@code stack}: a book; an enchanted book, or an item it may be
     * put on, without it at that level or higher and with nothing on it that it clashes with - as an anvil allows.
     */
    public static boolean takesChoice(ItemStack stack, Holder<Enchantment> enchantment, int level) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.BOOK)) {
            return true;
        }
        ItemEnchantments on = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        if (on.getLevel(enchantment) >= level || !stack.is(Items.ENCHANTED_BOOK) && !enchantment.value().canEnchant(stack)) {
            return false;
        }
        for (Holder<Enchantment> other : on.keySet()) {
            if (!other.equals(enchantment) && !Enchantment.areCompatible(other, enchantment)) {
                return false;
            }
        }
        return true;
    }

    /** The liquid experience a job of the bank's takes: the Enchantment Extractor's price for that enchantment at that level. */
    public static int choiceCost(Holder<Enchantment> enchantment, int level) {
        return EnchantmentExtractorBlockEntity.experience(EnchantmentExtractorBlockEntity.levels(enchantment, level));
    }

    /** {@code one} with {@code enchantment} put on at {@code level}: a book made an enchanted book of it, else added or raised. */
    static ItemStack applyChoice(ItemStack one, Holder<Enchantment> enchantment, int level) {
        if (one.is(Items.BOOK)) {
            return one.getItem().applyEnchantments(one, List.of(new EnchantmentInstance(enchantment, level)));
        }
        EnchantmentHelper.updateEnchantments(one, enchantments -> enchantments.set(enchantment, level));
        return one;
    }

    /** Takes {@code fe} from its store for the Data Bank beside it (one that serves no receiver): whether it held it. */
    public boolean drawForBank(long fe) {
        if (this.energyStored() < fe) {
            return false;
        }
        this.addEnergy((int) -fe);
        this.setChanged();
        return true;
    }

    /** A tick working the bank's choice, in place of the table's (see the class notes). */
    private void bankTick(ServerLevel level, BlockPos pos) {
        ItemStack input = this.items.get(INPUT);
        Holder<Enchantment> chosen = this.chosen();
        MobDataBankBlockEntity bank = this.bank();
        if (input.isEmpty()) {
            this.progress = 0;
            this.setStatus(this.tecIdleOrHeld(this.output));
        } else if (chosen == null || bank == null || bank.learnt(this.choice) < this.choiceLevel) {
            this.progress = 0;
            this.setStatus(TecStatus.NO_BANK);
        } else if (!bank.powered()) {
            // the bank short of its power for a while: the job held, as for want of the Enchanter's own - zeroed, a supply
            // under the bank's draw wiped it every period it missed, and none ever finished (U9-1)
            this.setStatus(TecStatus.NO_BANK);
        } else if (!takesChoice(input, chosen, this.choiceLevel)) {
            this.progress = 0;
            this.setStatus(TecStatus.CANNOT_TAKE);
        } else if (this.items.get(LAPIS).getCount() < LAPIS_COST) {
            this.progress = 0;
            this.setStatus(TecStatus.NO_LAPIS);
        } else if (this.experience() < choiceCost(chosen, this.choiceLevel)) {
            this.setStatus(TecStatus.NO_EXPERIENCE);
        } else if (!this.redstoneAllows()) {
            this.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = this.energyPerTick();
            if (this.energyStored() < this.tickCost(exact)) {
                this.setStatus(TecStatus.NO_POWER);
            } else {
                this.payTick(exact);
                this.setStatus(TecStatus.RUNNING);
                if (++this.progress >= this.ticksPerJob()) {
                    this.progress = 0;
                    ItemStack done = applyChoice(this.items.get(INPUT).split(1), chosen, this.choiceLevel);
                    this.items.get(LAPIS).shrink(LAPIS_COST);
                    Tanks.set(this.experience, this.heldExperience(), this.experience() - choiceCost(chosen, this.choiceLevel));
                    this.output.store(done);
                    // an enchantment of its Data Bank's put on: its owner's enchanting; the quest book's judge and the day's
                    // work the bank's owner's, as for the other machines the bank lends to
                    dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.ITEMS_ENCHANTED, 1);
                    bank.lent(level, dev.nooktech.advancement.TecTriggers.BANK_ENCHANTED);
                    level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
                    this.output.flush(level, pos);
                }
                this.setChanged();
            }
        }
    }

    @Override
    public void openScreen(Player player) {
        EnchanterMenu.open(player, this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EnchanterBlockEntity machine) {
        ServerLevel server = (ServerLevel) level;
        machine.giveBackRetired(level, pos);
        machine.output.flush(server, pos);
        if (server.getGameTime() % PLAN_TICKS == 0) {
            // the choice asked again: another mod's answer to the level may have changed
            machine.plan = null;
        }
        Plan plan = machine.plan(server);
        ItemStack input = machine.items.get(INPUT);
        if (machine.output.blocked()) {
            machine.setStatus(machine.tecOutputWaits());
        } else if (!machine.items.get(RESULT).isEmpty()) {
            // its one result waits for room in the full container below (with none there it is dropped out, as Nookworks')
            machine.setStatus(machine.tecOutputWaits());
        } else if (machine.choice != null) {
            machine.bankTick(server, pos);
        } else if (!enchantable(input)) {
            machine.progress = 0;
            machine.setStatus(machine.tecIdleOrHeld(machine.output));
        } else if (machine.items.get(LAPIS).getCount() < LAPIS_COST) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_LAPIS);
        } else if (plan.enchantments().isEmpty()) {
            machine.progress = 0;
            machine.setStatus(TecStatus.NO_ENCHANTMENT);
        } else if (machine.experience() < plan.experience()) {
            machine.setStatus(TecStatus.NO_EXPERIENCE);
        } else if (!machine.redstoneAllows()) {
            machine.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = machine.energyPerTick();
            if (machine.energyStored() < machine.tickCost(exact)) {
                machine.setStatus(TecStatus.NO_POWER);
            } else {
                machine.payTick(exact);
                machine.setStatus(TecStatus.RUNNING);
                if (++machine.progress >= machine.ticksPerJob()) {
                    machine.progress = 0;
                    machine.enchant(server, plan);
                    // the enchanting table's chime, as when a player's enchanting is done
                    server.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F,
                            server.getRandom().nextFloat() * 0.1F + 0.9F);
                    machine.output.flush(server, pos);
                }
                machine.setChanged();
            }
        }
        machine.showLamp(level, pos);
    }

    /**
     * The job done: the item enchanted as the table enchants it (NeoForge's applyEnchantments, so an item that becomes
     * another when enchanted does, as a book becomes an enchanted book), the lapis and experience paid, and a new seed:
     * the next job is drawn anew, as a player's choices are after they enchant.
     */
    private void enchant(ServerLevel level, Plan plan) {
        ItemStack one = this.items.get(INPUT).split(1);
        ItemStack done = one.getItem().applyEnchantments(one, plan.enchantments());
        this.items.get(LAPIS).shrink(LAPIS_COST);
        Tanks.set(this.experience, this.heldExperience(), this.experience() - plan.experience());
        this.output.store(done);
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.ITEMS_ENCHANTED, 1);
        this.seed = level.getRandom().nextInt();
        this.plan = null;
    }

    /** Its seed, as its item keeps it. */
    public int enchantmentSeed() {
        return this.seed;
    }

    /** Another item clicked in over the one being enchanted starts the job over. */
    @Override
    protected void swapped(int slot) {
        if (slot == INPUT) {
            this.progress = 0;
        }
    }

    /**
     * Pours the bucket or bottle of liquid experience {@code player} holds in {@code hand} into it, giving back the empty,
     * as Nookworks' Repair Box takes one: whether it all went in (a bottle's 250 mB or a bucket's 1,000, or nothing).
     * Only ever in: an empty bucket takes nothing out.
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

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.EXPERIENCE, this.experience(), TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.experience : null;
    }

    /** Its own power a tick working, and the Data Bank's beside it while it draws on this one's store (no receiver beside it). */
    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick()) + this.bankDraw();
    }

    /** What the Data Bank beside it takes from its store a tick, or 0: none, or one a Spawner Link Receiver pays for. */
    public int bankDraw() {
        MobDataBankBlockEntity bank = this.bank();
        return bank == null || bank.receiver() != null ? 0 : MobDataBankBlockEntity.standingCost() * Math.max(1, bank.uses());
    }

    /** The liquid experience its next job takes, for its screen to say when there is too little. */
    @Override
    public int guiExtra() {
        Holder<Enchantment> chosen = this.chosen();
        if (chosen != null) {
            return choiceCost(chosen, this.choiceLevel);
        }
        return this.plan == null ? 0 : this.plan.experience();
    }

    @Override
    public int guiLevel() {
        return this.plan == null ? 0 : this.plan.level();
    }

    /** Its status, and the level it works at, as its screen shows them. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Holder<Enchantment> chosen = this.chosen();
        if (chosen != null) {
            lines.accept(Component.translatable("gui.nooktech.enchanter.bank.job", Enchantment.getFullname(chosen, this.choiceLevel))
                    .withColor(TecText.QUIET));
        } else if (this.plan != null) {
            lines.accept(Component.translatable("gui.nooktech.enchanter.level", this.plan.level()).withColor(TecText.QUIET));
        }
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return this.ticksPerJob();
    }

    /** What slot {@code slot} takes, on either side (SlotRules): a thing not yet enchanted, lapis. */
    public static boolean takes(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> enchantable(stack) && !stack.isEnchanted();
            case LAPIS -> stack.is(Items.LAPIS_LAZULI);
            default -> false;
        };
    }

    /** Its slots' rules ({@link #takes}); with the bank's choice set, its item's place takes too what that goes on. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == INPUT && this.choice != null) {
            Holder<Enchantment> chosen = this.chosen();
            if (chosen != null && takesChoice(stack, chosen, this.choiceLevel)) {
                return true;
            }
        }
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.UP ? FROM_ABOVE : side == Direction.DOWN ? FROM_BELOW : FROM_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && slot == RESULT;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null) {
            this.output.drop(this.level, pos);
        }
    }

    /** Its liquid experience, kept in its item when it is broken (its loot table copies it) and poured back when set down. */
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

    /**
     * Its seed into its item, always - an empty one too, whose next job is as drawn as a full one's - so breaking it and
     * setting it down shows the same level, as a player's choices stay until they enchant. Enchanters set down once no
     * longer stack with one another (each its own seed), the price of that.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(TecComponents.ENCHANTMENT_SEED.get(), this.seed);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Integer seed = components.get(TecComponents.ENCHANTMENT_SEED.get());
        if (seed != null) {
            this.seed = seed;
            this.plan = null;
        }
    }

    /** The seed its item keeps as a component is left out of the block's data copied with it (a creative pick). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("enchantment_seed");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("enchantment_seed", this.seed);
        output.storeNullable("bank_choice", Identifier.CODEC, this.choice);
        output.putInt("bank_level", this.choiceLevel);
        this.experience.serialize(output.child("experience"));
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.seed = input.getIntOr("enchantment_seed", this.seed);
        this.choice = input.read("bank_choice", Identifier.CODEC).orElse(null);
        this.choiceLevel = input.getIntOr("bank_level", 1);
        input.child("experience").ifPresent(this.experience::deserialize);
        this.output.load(input);
        this.retireSlot(input, OLD_GEAR);
        this.plan = null;
    }
}
