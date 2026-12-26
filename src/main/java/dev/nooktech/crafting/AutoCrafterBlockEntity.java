package dev.nooktech.crafting;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.Clamp;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Auto Crafter (電動作業台): a crafting table that works by itself, on power. Its pattern is nine ghost items, 3x3,
 * set in its screen (an item clicked onto a cell is copied there, nothing taken; an empty hand clears it; JEI's + fills
 * it from a recipe); the game's own crafting recipes say what the pattern makes ({@code RecipeType.CRAFTING}, so another
 * mod's recipes work too). Each cell has a stock slot of its own that takes only the cell's item, as many as a stack;
 * pipes and hoppers on any side but the bottom fill the stock, spread evenly over the cells that take the same item
 * (however it comes in: {@link #evenOut}). With a full set in stock it crafts one every second at 10 FE/t, as Nookworks'
 * machines reckon both (workTime, energyUse); its arm strokes, so a speed gear makes it faster at the gears' power. What
 * it makes, and what a recipe leaves (a cake's buckets), goes into the container below or waits side by side in its
 * four result slots; it crafts only while both have room there, so nothing it makes waits out of sight. A comparator
 * reads how full its stock is. Stock a changed pattern no longer takes goes below with what it makes.
 */
public class AutoCrafterBlockEntity extends TecMachineBlockEntity {
    /** The stock: slot {@code i} for the pattern's cell {@code i}, read left to right, top to bottom. */
    public static final int STOCK = 9;
    /** Its first result slot, where what the pattern makes is shown faded while it is empty. */
    public static final int OUTPUT = 9;
    public static final int GEAR = 10;
    /**
     * Its result slots, filled in this order: what a craft makes and what its recipe leaves (a cake and its buckets, a
     * honey block and its bottles) wait side by side, in sight and in a hopper's reach below. The first before the gear's
     * fitting, the rest after it, where they were added, so a save's gear stays in its fitting.
     */
    public static final List<Integer> RESULTS = List.of(OUTPUT, 11, 12, 13);
    public static final int SLOTS = 14;
    public static final int FE_PER_TICK = 10;
    public static final int TICKS_PER_CRAFT = 20;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: enough for its top gear's draw (velarium's x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    /** The block event that sends its arm down, told to the players near (AutoCrafterBlock#triggerEvent). */
    public static final int STROKE_EVENT = 1;
    /** Ticks from a stroke begun to its ram on the plate (AutoCrafterRenderer's 2.5 down), when its clank is heard. */
    private static final int STROKE_LANDS = 2;
    /** An arm's stroke, down and back, in ticks: a faster gear crafts more than one a stroke, the arm going without a rest. */
    public static final int STROKE_TICKS = 8;
    private static final int[] FROM_ABOVE_AND_SIDES = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] FROM_BELOW = {OUTPUT, 11, 12, 13, 0, 1, 2, 3, 4, 5, 6, 7, 8};
    /**
     * The patterns asked of the recipes last, as vanilla's Crafter keeps its own (RecipeCache): the same few patterns, in
     * many crafters, are looked up once - and again after a reload, which hands it new recipes.
     */
    private static final RecipeCache RECIPES = new RecipeCache(16);

    /** The pattern: what each cell takes, a copy of one, never moved in or out. Saved; synced to its screen as ghost slots. */
    private final Pattern pattern = new Pattern();
    /** What the pattern makes, for its screen and Jade; worked out on the server, never saved. */
    private final SimpleContainer made = new SimpleContainer(1);
    private @Nullable RecipeHolder<CraftingRecipe> recipe;
    /** The recipes it was worked out from: a reload brings new ones, and the pattern is looked up again. */
    private WeakReference<@Nullable RecipeManager> recipesFrom = new WeakReference<>(null);
    private boolean resolved;
    /** How far through the next craft, in ungeared ticks (a craft is done at {@link #job}); a part of one, as a gear may go at any speed. */
    private double progress;
    private final OutputBuffer output = new OutputBuffer(this.items, RESULTS.stream().mapToInt(Integer::intValue).toArray()).heldWhile(this::holdsOutput);
    /** How many each stock cell held when its last tick ended, to tell where something came in since ({@link #evenOut}); not saved. */
    private final int[] seen = new int[STOCK];
    /**
     * When stock the pattern no longer takes is next tried below, if none went last time; and when the arm last went down,
     * on the server (told to clients as a block event no more than a stroke's length apart) and on a client (drawn from).
     * Not saved.
     */
    private long straysAt;
    private long strokeAt = Long.MIN_VALUE / 2;
    /** On a client: whether the stroke last begun has yet to be heard landing on the plate ({@link #clankHeard}). */
    private boolean clankDue;

    public AutoCrafterBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.AUTO_CRAFTER.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.AUTO_CRAFTER;
    }

    @Override
    public void openScreen(Player player) {
        AutoCrafterMenu.open(player, this);
    }

    /** The pattern's nine cells, as its screen shows and sets them. */
    public Container pattern() {
        return this.pattern;
    }

    /** What the pattern makes, one slot; empty for none. */
    public Container made() {
        return this.made;
    }

    /** What the pattern makes: empty while it makes nothing, or before the server has looked it up. */
    public ItemStack result() {
        return this.made.getItem(0);
    }

    public SpeedGear gear() {
        return SpeedGear.orNone(this.items.get(GEAR));
    }

    /** A craft's work: twenty ticks, the server's machine time on it. */
    public static int job() {
        return Math.max(1, MachineTuning.time(TICKS_PER_CRAFT));
    }

    /** Crafts it makes a tick, working: a twentieth of one with no gear, four fifths with velarium. */
    public double craftsPerTick() {
        return this.gear().speed() / job();
    }

    /** Power a working tick draws now. */
    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, TICKS_PER_CRAFT) * this.gear().energy();
    }

    /** Sets the whole pattern at once ({@code cells} read left to right, top to bottom; missing ones empty), as JEI's + does. */
    public void setPattern(List<ItemStack> cells) {
        this.pattern.quiet = true;
        for (int i = 0; i < STOCK; i++) {
            ItemStack cell = i < cells.size() ? cells.get(i) : ItemStack.EMPTY;
            this.pattern.setItem(i, this.level == null ? cell.copyWithCount(1) : dev.nooktech.GhostSlots.of(cell, this.level.registryAccess()));
        }
        this.pattern.quiet = false;
        this.patternChanged();
    }

    /** The pattern was set: what it makes is looked up again at once (its screen shows it), the job begun over. */
    private void patternChanged() {
        this.resolved = false;
        this.progress = 0;
        this.setChanged();
        if (this.level instanceof ServerLevel server) {
            this.resolve(server);
        }
    }

    /** Looks up what the pattern makes, unless it has been since it was set and the recipes have not been reloaded. */
    private void resolve(ServerLevel level) {
        RecipeManager recipes = level.recipeAccess();
        if (this.resolved && this.recipesFrom.get() == recipes) {
            return;
        }
        this.resolved = true;
        this.recipesFrom = new WeakReference<>(recipes);
        CraftingInput input = this.patternInput();
        Optional<RecipeHolder<CraftingRecipe>> found = input.isEmpty() ? Optional.empty() : RECIPES.get(level, input);
        this.recipe = found.orElse(null);
        ItemStack product = this.recipe == null ? ItemStack.EMPTY : this.recipe.value().assemble(input);
        if (product.isEmpty()) {
            this.recipe = null;
        }
        this.made.setItem(0, product);
    }

    /** The pattern as a crafting grid's input: one of each cell's item, laid out as the cells are. */
    private CraftingInput patternInput() {
        List<ItemStack> cells = new ArrayList<>(STOCK);
        for (int i = 0; i < STOCK; i++) {
            cells.add(this.pattern.getItem(i));
        }
        return CraftingInput.of(3, 3, cells);
    }

    /** Whether the pattern has anything in it. */
    public boolean hasPattern() {
        return !this.pattern.isEmpty();
    }

    /** Whether stock slot {@code slot} holds what its cell takes now. */
    private boolean matches(int slot) {
        ItemStack ghost = this.pattern.getItem(slot);
        ItemStack held = this.items.get(slot);
        return !ghost.isEmpty() && !held.isEmpty() && ItemStack.isSameItemSameComponents(ghost, held);
    }

    /** Whether stock slot {@code slot} holds what its cell does not take (the pattern changed under it). */
    public boolean stray(int slot) {
        return !this.items.get(slot).isEmpty() && !this.matches(slot);
    }

    /** The crafting input its stock makes, one from each cell the pattern uses; null while a cell lacks its item. */
    private @Nullable CraftingInput stockInput() {
        List<ItemStack> cells = new ArrayList<>(STOCK);
        for (int i = 0; i < STOCK; i++) {
            if (this.pattern.getItem(i).isEmpty()) {
                cells.add(ItemStack.EMPTY);
            } else if (this.matches(i)) {
                cells.add(this.items.get(i).copyWithCount(1));
            } else {
                return null;
            }
        }
        return CraftingInput.of(3, 3, cells);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoCrafterBlockEntity crafter) {
        ServerLevel server = (ServerLevel) level;
        crafter.resolve(server);
        crafter.evenOut();
        crafter.handDownStrays(server, pos);
        crafter.output.flush(server, pos);
        crafter.setStatus(crafter.check(server, pos));
        if (crafter.tecStatus == TecStatus.RUNNING) {
            crafter.payTick(crafter.energyPerTick());
            MachineBlockEntity.savePower(crafter); // the chunk saved, no neighbour told: its stock changes only with a craft
            crafter.work(server, pos);
        }
        for (int i = 0; i < STOCK; i++) {
            crafter.seen[i] = crafter.items.get(i).getCount();
        }
        crafter.showLamp(level, pos);
    }

    /**
     * Evens out the stock where something came in since its last tick, over each set of cells taking the same item, the
     * first cells one ahead where it does not share out whole. A hopper's drip, a pipe's pour ({@link #share}) and a
     * click ({@link #stockUp}) spread what they bring as they bring it; what comes in through the container's own way
     * lands whole in one cell - vanilla's Crafter hands in its batch so (an ingot's nine nuggets in one cell, and the next
     * nine on top of them), as another mod's may - and is spread here, before a craft is looked for, so a set fills
     * before any one cell does however it is fed. Only where something came in: a cell a player emptied by hand is not
     * filled again from the others, so a stock can be taken out cell by cell.
     */
    private void evenOut() {
        boolean[] done = new boolean[STOCK];
        boolean changed = false;
        for (int i = 0; i < STOCK; i++) {
            if (done[i] || !this.sameCell(i, i)) {
                continue;
            }
            List<Integer> cells = new ArrayList<>();
            ItemStack like = ItemStack.EMPTY;
            int total = 0;
            boolean came = false;
            for (int j = i; j < STOCK; j++) {
                if (!done[j] && this.sameCell(j, i)) {
                    done[j] = true;
                    cells.add(j);
                    ItemStack held = this.items.get(j);
                    total += held.getCount();
                    came |= held.getCount() > this.seen[j];
                    if (like.isEmpty() && !held.isEmpty()) {
                        like = held.copyWithCount(1);
                    }
                }
            }
            if (!came || cells.size() < 2) {
                continue;
            }
            for (int k = 0; k < cells.size(); k++) {
                int slot = cells.get(k);
                int count = total / cells.size() + (k < total % cells.size() ? 1 : 0);
                if (this.items.get(slot).getCount() != count) {
                    this.items.set(slot, count == 0 ? ItemStack.EMPTY : like.copyWithCount(count));
                    changed = true;
                }
            }
        }
        if (changed) {
            this.setChanged();
        }
    }

    /** What keeps it from crafting now, or RUNNING. */
    private TecStatus check(ServerLevel level, BlockPos pos) {
        if (this.recipe == null) {
            this.progress = 0;
            return this.hasPattern() ? TecStatus.NO_RECIPE : TecStatus.NO_PATTERN;
        }
        CraftingInput input = this.stockInput();
        if (input == null) {
            for (int i = 0; i < STOCK; i++) {
                if (!this.pattern.getItem(i).isEmpty() && this.stray(i)) {
                    return TecStatus.WRONG_STOCK; // a cell it uses is held by what it does not take, and nothing below takes that
                }
            }
            boolean any = false;
            for (int i = 0; i < STOCK; i++) {
                any |= this.matches(i);
            }
            return any ? TecStatus.MISSING_INGREDIENTS : this.tecIdleOrHeld(this.output);
        }
        List<ItemStack> made = yields(this.recipe.value(), input);
        if (!made.isEmpty() && !this.output.fits(made)) {
            // what it makes, or what its recipe leaves, waits for room in the full container below (with none there its
            // results are dropped out, as Nookworks')
            return this.tecOutputWaits();
        }
        if (!this.redstoneAllows()) {
            return TecStatus.REDSTONE;
        }
        return this.energyStored() < this.tickCost(this.energyPerTick()) ? TecStatus.NO_POWER : TecStatus.RUNNING;
    }

    /**
     * A tick's work: its gear's speed in ungeared ticks, and a craft for every craft's worth done - so a gear that does a
     * craft and a half a tick makes three in two ticks - while a full set is in stock and what it makes has room. What it
     * could not use waits at a craft's worth. The arm goes down for what it made (no more often than its stroke).
     */
    private void work(ServerLevel level, BlockPos pos) {
        int job = job();
        this.progress += this.gear().speed();
        boolean crafted = false;
        while (this.progress >= job && this.craftOnce(level)) {
            this.progress -= job;
            crafted = true;
        }
        this.progress = Math.min(this.progress, job);
        if (crafted) {
            this.setChanged(); // its stock: a comparator reading it is told
            if (level.getGameTime() - this.strokeAt >= STROKE_TICKS) {
                this.strokeAt = level.getGameTime();
                level.blockEvent(pos, this.getBlockState().getBlock(), STROKE_EVENT, 0);
            }
        }
        this.output.flush(level, pos);
    }

    /**
     * One craft: one from each cell the pattern uses, crafted by its recipe into what it makes, and what the recipe leaves
     * (a cake's buckets) after it, into the result slots. False, and nothing taken, without a full set or room there for
     * all of it.
     */
    private boolean craftOnce(ServerLevel level) {
        CraftingInput input = this.stockInput();
        RecipeHolder<CraftingRecipe> recipe = this.recipe;
        if (input == null || recipe == null) {
            return false;
        }
        if (!recipe.value().matches(input, level)) {
            this.resolved = false; // the recipes were changed under it: looked up again next tick
            return false;
        }
        List<ItemStack> made = yields(recipe.value(), input);
        if (made.isEmpty() || !this.output.fits(made)) {
            return false;
        }
        for (int i = 0; i < STOCK; i++) {
            if (!this.pattern.getItem(i).isEmpty()) {
                this.items.get(i).shrink(1);
            }
        }
        made.getFirst().onCraftedBySystem(level);
        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.AUTO_CRAFTED, made.getFirst().getCount());
        made.forEach(this.output::store);
        return true;
    }

    /**
     * What a craft of {@code input} gives: what it makes, then each thing the recipe leaves (a cake's buckets); nothing
     * when it makes nothing. Its room is asked before a craft and for its status alike, so it crafts only while all of
     * it has room in sight.
     */
    private static List<ItemStack> yields(CraftingRecipe recipe, CraftingInput input) {
        ItemStack product = recipe.assemble(input);
        if (product.isEmpty()) {
            return List.of();
        }
        List<ItemStack> made = new ArrayList<>();
        made.add(product);
        for (ItemStack left : recipe.getRemainingItems(input)) {
            if (!left.isEmpty()) {
                made.add(left);
            }
        }
        return made;
    }

    /**
     * Stock the pattern no longer takes (it was changed while the stock was full) goes into the container below with what
     * it makes, so a crafter set to another recipe clears itself out - with no container there dropped out as its results
     * are (below if open, else on top if that is: OutputBuffer.handDown); with a full container below, or nowhere open to
     * drop it, it waits in its slot, tried again a hopper's beat later. Stopped by redstone it waits there too, as its
     * results do (the 2026-11-26 review: a stopped crafter still dropped it).
     */
    private void handDownStrays(ServerLevel level, BlockPos pos) {
        if (level.getGameTime() < this.straysAt || this.holdsOutput()) {
            return;
        }
        boolean any = false;
        boolean moved = false;
        for (int i = 0; i < STOCK; i++) {
            if (this.stray(i)) {
                any = true;
                ItemStack held = this.items.get(i);
                ItemStack left = OutputBuffer.handDown(level, pos, held);
                moved |= left.getCount() != held.getCount();
                this.items.set(i, left);
            }
        }
        if (moved) {
            this.setChanged();
        }
        this.straysAt = any && !moved ? level.getGameTime() + OutputBuffer.BEAT : 0;
    }

    /** What slot {@code slot} takes, as the client knows it too, from {@code pattern}: the cell's item in stock, a gear in its fitting. */
    public static boolean takes(int slot, ItemStack stack, Container pattern) {
        if (slot == GEAR) {
            return SpeedGear.of(stack) != null;
        }
        if (slot < STOCK) {
            ItemStack ghost = pattern.getItem(slot);
            return !ghost.isEmpty() && ItemStack.isSameItemSameComponents(ghost, stack);
        }
        return false;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack, this.pattern);
    }

    /**
     * From a hopper or a pipe, a cell's item goes only where the cells taking it are least stocked, as vanilla's Crafter
     * fills its grid, so a set fills before any one cell does (a stack poured in whole is shared out: {@link #share}).
     */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot >= STOCK || side == Direction.DOWN || !this.canPlaceItem(slot, stack)) {
            return false;
        }
        ItemStack held = this.items.get(slot);
        if (!held.isEmpty() && !ItemStack.isSameItemSameComponents(held, stack)) {
            return false;
        }
        for (int i = 0; i < STOCK; i++) {
            if (i != slot && this.sameCell(i, slot) && this.items.get(i).getCount() < held.getCount()) {
                return false;
            }
        }
        return held.getCount() < this.limit(stack);
    }

    /** Whether cell {@code i} takes what cell {@code of} does, with nothing else held in it. */
    private boolean sameCell(int i, int of) {
        ItemStack ghost = this.pattern.getItem(i);
        ItemStack held = this.items.get(i);
        return !ghost.isEmpty() && ItemStack.isSameItemSameComponents(ghost, this.pattern.getItem(of))
                && (held.isEmpty() || ItemStack.isSameItemSameComponents(held, ghost));
    }

    private int limit(ItemStack stack) {
        return Math.min(stack.getMaxStackSize(), this.getMaxStackSize(stack));
    }

    /**
     * How many of {@code amount} of {@code stack}, poured in by a pipe, stock slot {@code slot} takes: its share, as water
     * finds its level over the cells taking that item, so a stack poured in is spread over them, not piled in the first.
     */
    public int share(int slot, ItemStack stack, int amount) {
        if (slot >= STOCK || amount <= 0) {
            return amount;
        }
        int limit = this.limit(stack);
        List<Integer> counts = new ArrayList<>();
        for (int i = 0; i < STOCK; i++) {
            if (i == slot || this.sameCell(i, slot)) {
                counts.add(this.items.get(i).getCount());
            }
        }
        int water = limit;
        for (int l = 1; l <= limit; l++) {
            int room = 0;
            for (int c : counts) {
                room += Clamp.clamp(l - c, 0, limit - c);
            }
            if (room >= amount) {
                water = l;
                break;
            }
        }
        int own = this.items.get(slot).getCount();
        return Clamp.clamp(water - own, 0, Math.min(amount, limit - own));
    }

    /**
     * Puts what it can of {@code stack} into its stock, one at a time into the least stocked cell that takes it, as a
     * click with it in hand loads it; returns how many went in.
     */
    public int stockUp(ItemStack stack) {
        int taken = 0;
        while (taken < stack.getCount()) {
            int best = -1;
            for (int i = 0; i < STOCK; i++) {
                ItemStack held = this.items.get(i);
                if (this.canPlaceItem(i, stack) && (held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack))
                        && held.getCount() < this.limit(stack) && (best < 0 || held.getCount() < this.items.get(best).getCount())) {
                    best = i;
                }
            }
            if (best < 0) {
                break;
            }
            ItemStack held = this.items.get(best);
            if (held.isEmpty()) {
                this.items.set(best, stack.copyWithCount(1));
            } else {
                held.grow(1);
            }
            taken++;
        }
        if (taken > 0) {
            this.setChanged();
        }
        return taken;
    }

    /** Pipes and hoppers fill its stock from above and the sides; below, what it makes comes out, and stock it no longer takes. */
    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? FROM_BELOW : FROM_ABOVE_AND_SIDES;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side == Direction.DOWN && (this.output.isResult(slot) || slot < STOCK && this.stray(slot));
    }

    /**
     * How full its stock is, for a comparator: over the cells the pattern uses (and any holding what it no longer takes),
     * as a chest's fill is read - full when each holds a stack.
     */
    public int stockSignal() {
        float fill = 0;
        int cells = 0;
        for (int i = 0; i < STOCK; i++) {
            ItemStack held = this.items.get(i);
            if (this.pattern.getItem(i).isEmpty() && held.isEmpty()) {
                continue;
            }
            cells++;
            if (!held.isEmpty()) {
                fill += (float) held.getCount() / this.limit(held);
            }
        }
        return cells == 0 ? 0 : Mth.lerpDiscrete(fill / cells, 0, 15);
    }

    /** A comparator reads how full its stock is, not its results or its gear ({@link #stockSignal}). */
    @Override
    public int comparatorSignal() {
        return this.stockSignal();
    }

    /**
     * The arm going down, on a client near it: when, for its renderer (AutoCrafterRenderer) and for its clank, heard as
     * the ram lands on the plate ({@link #clientTick}).
     */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == STROKE_EVENT) {
            if (this.level != null && this.level.isClientSide()) {
                this.strokeBegun(this.level.getGameTime());
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** On a client: a stroke begun at {@code now} (its own clock), to be drawn and heard landing. */
    public void strokeBegun(long now) {
        this.strokeAt = now;
        this.clankDue = true;
    }

    /**
     * On a client, each tick: whether the stroke's clank is heard at {@code now} - once, as its ram lands on the plate,
     * {@link #STROKE_LANDS} ticks after it began (late by a tick if the client's clock skipped one), and not at all once
     * the arm is back up, as a clank with nothing seen to make it would ring out of nowhere.
     */
    public boolean clankHeard(long now) {
        long into = now - this.strokeAt;
        if (!this.clankDue || into < STROKE_LANDS) {
            return false;
        }
        this.clankDue = false;
        return into < STROKE_TICKS;
    }

    /** A client's tick: the clank of its ram on the plate, in time with its renderer's stroke (a block entity has no sound of its own). */
    public static void clientTick(Level level, BlockPos pos, BlockState state, AutoCrafterBlockEntity crafter) {
        if (crafter.clankHeard(level.getGameTime())) {
            playCue(level, pos, TecSounds.AUTO_CRAFTER_RUN.get());
        }
    }

    /** When its arm last went down (a client's own clock), for its renderer. */
    public long strokeAt() {
        return this.strokeAt;
    }

    /** Another item clicked in over one in stock starts the craft over. */
    @Override
    protected void swapped(int slot) {
        if (slot < STOCK) {
            this.progress = 0;
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    @Override
    public int guiProgress() {
        return (int) Math.min(this.progress, job());
    }

    @Override
    public int guiProgressMax() {
        return job();
    }

    /** Its status; what its pattern makes; the gear fitted in it, as Nookworks' geared machines read in Jade with the add-on. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        ItemStack product = this.result();
        if (!product.isEmpty()) {
            lines.accept(makes(product).withColor(TecText.QUIET));
        }
        ItemStack gear = this.items.get(GEAR);
        if (!gear.isEmpty()) {
            lines.accept(Component.translatable("gui.nooktech.jade.fitted", gear.getHoverName()).withColor(TecText.QUIET));
        }
    }

    /** "Makes" what the pattern makes, as its screen and Jade say it: how many, if more than one. */
    public static MutableComponent makes(ItemStack product) {
        return product.getCount() > 1 ? Component.translatable("gui.nooktech.auto_crafter.makes_many", product.getHoverName(), product.getCount())
                : Component.translatable("gui.nooktech.auto_crafter.makes", product.getHoverName());
    }

    /** Broken, it drops what it kept back for want of room, with its slots (its pattern is ghosts: nothing of it drops). */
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
        ContainerHelper.saveAllItems(output.child("pattern"), this.pattern.getItems());
        // as it is, a part of a tick and all: cut to whole ticks, a gear between speeds lost a part at every save
        output.putDouble("progress", this.progress);
        this.output.save(output);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.pattern.quiet = true;
        this.pattern.clearContent();
        input.child("pattern").ifPresent(saved -> ContainerHelper.loadAllItems(saved, this.pattern.getItems()));
        this.pattern.quiet = false;
        this.resolved = false;
        this.progress = Math.max(0, input.getDoubleOr("progress", 0));
        this.output.load(input);
    }

    /** The pattern's cells: one item each, setting any has what it makes looked up again (unless set all at once). */
    private final class Pattern extends SimpleContainer {
        boolean quiet;

        Pattern() {
            super(STOCK);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!this.quiet) {
                AutoCrafterBlockEntity.this.patternChanged();
            }
        }
    }
}
