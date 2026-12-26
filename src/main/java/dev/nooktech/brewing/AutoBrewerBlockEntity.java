package dev.nooktech.brewing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.OutputBuffer;
import dev.nooktech.machine.TankKind;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.upgrade.SpeedGear;
import dev.nooktech.upgrade.Upgrades;
import dev.nookworks.fluid.Tanks;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * The Auto Brewer: a brewing stand on power instead of blaze powder, that brews a whole recipe chain (the user,
 * 2026-10-26): three bottles beside a column of four ingredient places, used from the bottom up as droppers stacked
 * over a stand would be (the user, 2026-10-28) - nether wart in the bottom place (1), then a golden carrot (2), then
 * redstone (3) make Night Vision 8:00 of water bottles in one go. Each brewing uses one of the next ingredient up the
 * column, in the stand's twenty seconds (one that does nothing to the bottles is passed over).
 * <p>
 * A place not wanted is closed by a click on its screen, as vanilla's Crafter disables a slot ({@link #toggleClosed}: an
 * empty place only): closed, it takes nothing and the chain ends under it. So the brewer knows when a potion is done:
 * when the next place up is closed, or the top is passed, the batch is finished and only then handed down (DECISIONS,
 * round 2: as Nookworks' machines hand down what they make) - into the container below, or with none there dropped out
 * (OutputBuffer.handDown: below when that is open, else on top if that is) - and the next bottles are taken. An open place left
 * empty is waited for, never passed over, so a chain fed by hoppers or a Long Hopper is never brewed short. A full
 * container below, or a block both under the brewer and on it, keeps them in it, to be drawn out below as room comes,
 * and no new batch starts until they have gone.
 * Bottles go in from hoppers only before a batch's first brewing is done, so a hopper feeding them one at a time fills a
 * set.
 * <p>
 * Each place remembers the kind it last held ({@link #kinds}; shown faded there when it is empty): what comes from
 * outside goes only into a place holding or remembering its kind, or into an open place that knows none and whose kind
 * no other place holds - so wart and redstone from one hopper refill their own places. An ingredient clicked on it, or
 * shift-clicked into its screen, goes by the same rule ({@link #placeFor(ItemStack)}), so a chain refilled by hand is
 * not rewritten either; only one carried onto a place in its screen goes into any open place (which then remembers
 * it). Closing a place forgets its kind.
 * <p>
 * A heat machine, so no gear: its screen's power setting heats it harder, five steps from the stand's pace to sixteen
 * times it, at the power Nookworks' heat machines draw for them with the add-on (DECISIONS: gears only where gears
 * make sense). Ingredients go in from above, bottles from the sides. What a used ingredient leaves (dragon's breath's
 * glass bottle) goes down too, or waits in that ingredient's place. It brews as a stand does for other mods too: it
 * takes the bottles the brewing recipes take, fires NeoForge's brewing events (with the stand's slots: the three
 * bottles and the ingredient of that brewing), and a potion taken out of it counts as brewed by whoever takes it.
 * <p>
 * Its water tank (the user, 2026-10-26) fills empty glass bottles in its bottle places before a batch, a bottle's worth
 * ({@link #BOTTLE_WATER}) each, so bottles need not be filled by hand: water piped in by Nookworks' pumps and Copper Pipes
 * or poured from a bucket. Water bottles or any potion put in brew as they are, no tank needed.
 */
public class AutoBrewerBlockEntity extends TecMachineBlockEntity {
    public static final int BOTTLES = 3;
    /** The first ingredient place, the bottom of the column (numbered 1 on its screen): used first. */
    public static final int INGREDIENT = 3;
    /** The ingredient places, bottom to top. */
    public static final int INGREDIENTS = 4;
    public static final int SLOTS = INGREDIENT + INGREDIENTS;
    /**
     * Where a speed gear was fitted before it took none (a save of the one-ingredient brewer): the column's second place
     * now, where a gear read back is given back, being no ingredient.
     */
    private static final int OLD_GEAR = 4;
    public static final int FE_PER_TICK = 20;
    public static final int CAPACITY = 20_000;
    /** What it takes in a tick: twice its draw at the top power step (x32), with room to fill its store. */
    public static final int MAX_INSERT = FE_PER_TICK * 32 * 2;
    /** The brewing stand's time. */
    public static final int BREW_TICKS = 400;
    /** Its water tank: four buckets. */
    public static final int TANK = 4_000;
    /** The water a glass bottle is filled with: a quarter bucket, as Nookworks bottles its liquids (Liquid Experience's 250 mB). */
    public static final int BOTTLE_WATER = 250;
    /** No ingredient place's brewing is next: the batch is done, or there is none to start. */
    private static final int NONE = -1;
    /** Vanilla's water bottle's colour: a bottle's brew drawn when it has no colour of its own (another mod's bottle). */
    public static final int WATER_COLOUR = 0xFF385DC6;
    /** An empty glass bottle's, waiting to be filled from the tank: the glass, nothing in it. */
    public static final int GLASS_COLOUR = 0xFFC8DCE2;
    private static final int[] FROM_ABOVE = {3, 4, 5, 6};
    private static final int[] FROM_SIDES = {0, 1, 2};
    /** Below, the ingredient places too: what a used one leaves in it is drawn out there, as from a stand. */
    private static final int[] FROM_BELOW = {0, 1, 2, 3, 4, 5, 6};

    /** The brewing recipes, asked as the stand asks them: the last one found tried first. */
    private final RecipeManager.CachedCheck<BrewingInput, BrewingRecipe> quickCheck = RecipeManager.createCheck(RecipeType.BREWING);
    /** The kind each ingredient place last held, one of it; empty for none known. Shown faded by its screen. */
    private final SimpleContainer kinds = new SimpleContainer(INGREDIENTS) {
        @Override
        public void setChanged() {
            AutoBrewerBlockEntity.this.setChanged();
        }
    };
    /** Its water, for empty glass bottles: filled from outside, never drawn out. */
    private final FluidStacksResourceHandler water = Tanks.tank(TANK, fluid -> fluid.isSame(Fluids.WATER), true, false, this::setChanged);
    private int progress;
    /** The power setting's step, 0 for the stand's pace. */
    private int power;
    /** The batch's next place down the column: the next brewing's is looked for from here (0 before its first brewing). */
    private int stage;
    private static final int THREE_STEPS = 3;
    /** Each bottle's brewings in this batch so far: one brewed three times over is the quest book's three-step brew. */
    private final int[] steps = new int[BOTTLES];
    /** The bottles brewed in this batch, by place (bit {@code i} for bottle {@code i}): finished when the batch is. */
    private int batch;
    /**
     * The bottles that are finished, by place: brewed in a batch that is done. Handed down; cleared when its bottle goes
     * or is changed by anything but its brewing.
     */
    private int finished;
    /** The places closed, by place (bit {@code p} for place {@code p}, 0 the bottom): they take nothing and end the chain. */
    private int closed;
    /** The place the brewing under way uses, or waits for (open and empty); {@link #NONE} for none. Not saved. */
    private int step = NONE;
    /** With no room below for a finished bottle, it is tried again a hopper's beat later (as OutputBuffer); not saved. */
    private long retryAt;
    /** What a finished bottle waits for when it could not go down, or null when none waits. */
    private @Nullable TecStatus handOut;
    /**
     * The colour of the brew in each bottle place, opaque ARGB, as its bottles are tinted on its lid (AutoBrewerTint):
     * worked out on the server from what is in each and told to clients when one changes. Not saved: it follows the
     * bottles.
     */
    private final int[] colours = {WATER_COLOUR, WATER_COLOUR, WATER_COLOUR};

    public AutoBrewerBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.AUTO_BREWER.get(), pos, state, SLOTS, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.AUTO_BREWER;
    }

    @Override
    public void openScreen(Player player) {
        AutoBrewerMenu.open(player, this);
    }

    public ResourceHandler<FluidResource> fluids() {
        return this.water;
    }

    public int water() {
        return this.water.getAmountAsInt(0);
    }

    /**
     * Pours the water bucket (or another mod's container of water) {@code player} holds in {@code hand} into its tank,
     * giving back the empty: whether any went in. Only ever in: an empty bucket takes nothing out.
     */
    public boolean pourFrom(Player player, InteractionHand hand) {
        return FluidUtil.interactWithFluidHandler(player, hand, this.worldPosition, Tanks.fillOnly(this.water), null);
    }

    @Override
    public List<TecTank> guiTanks() {
        return List.of(new TecTank(TankKind.WATER, this.water(), TANK));
    }

    @Override
    public @Nullable ResourceHandler<FluidResource> gaugeTank(int index) {
        return index == 0 ? this.water : null;
    }

    /**
     * Fills the empty glass bottles in its bottle places from its tank, a bottle's worth each, while no batch is under way:
     * they are water bottles then, brewed as any. Returns whether one was filled.
     */
    private boolean fillBottles(Level level, BlockPos pos) {
        boolean filled = false;
        for (int i = 0; i < BOTTLES; i++) {
            if (this.items.get(i).is(Items.GLASS_BOTTLE) && this.water() >= BOTTLE_WATER) {
                Tanks.set(this.water, Fluids.WATER, this.water() - BOTTLE_WATER);
                this.items.set(i, PotionContents.createItemStack(Items.POTION, Potions.WATER));
                filled = true;
            }
        }
        if (filled) {
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6F, 1.0F);
            this.setChanged();
        }
        return filled;
    }

    /** The kinds its ingredient places last held, as its screen shows them. */
    public Container kinds() {
        return this.kinds;
    }

    /** The kind ingredient place {@code place} (0 the bottom) last held; empty for none known. */
    public ItemStack rememberedKind(int place) {
        return this.kinds.getItem(place);
    }

    /** Whether ingredient place {@code place} (0 the bottom) is closed. */
    public boolean closed(int place) {
        return (this.closed & 1 << place) != 0;
    }

    /** The places closed, bit {@code p} for place {@code p} (its screen is sent this). */
    public int closedPlaces() {
        return this.closed;
    }

    /**
     * Closes ingredient place {@code place}, or opens it, as a click on a Crafter's slot does: only an empty place (one
     * holding something is left as it is). Closed, it forgets the kind it held. Returns whether it is closed now.
     */
    public boolean toggleClosed(int place) {
        if (place < 0 || place >= INGREDIENTS) {
            return false;
        }
        if (!this.closed(place) && !this.items.get(INGREDIENT + place).isEmpty()) {
            return false;
        }
        this.closed ^= 1 << place;
        if (this.closed(place)) {
            this.kinds.setItem(place, ItemStack.EMPTY);
        }
        this.setChanged();
        return this.closed(place);
    }

    /** Notes the kind each place holds now, so an emptied place is refilled with it from outside. */
    private void remember() {
        for (int place = 0; place < INGREDIENTS; place++) {
            ItemStack held = this.items.get(INGREDIENT + place);
            if (!held.isEmpty() && this.isReagent(held) && !ItemStack.isSameItemSameComponents(held, this.kinds.getItem(place))) {
                this.kinds.setItem(place, held.copyWithCount(1));
            }
        }
    }

    @Override
    public int powerStep() {
        return this.power;
    }

    /**
     * Sets the power step, the brewing under way kept at the same share of its way: its ticks counted at the old step are
     * scaled to the new one's (rounded down). Counted on as they were, 24 ticks at x1 then a step to x16 brewed on the
     * next tick - a brew for a seventh of its power at x1 - and the other way a brew all but done at x16 fell back to its
     * start.
     */
    @Override
    public void setPowerStep(int step) {
        int before = this.ticksPerBrew();
        this.power = Math.clamp(step, 0, Upgrades.POWER_SPEED.length - 1);
        this.progress = (int) ((long) this.progress * this.ticksPerBrew() / before);
        this.setChanged();
    }

    public int ticksPerBrew() {
        return MachineTuning.time(this.brewAsMade());
    }

    /**
     * A brew's ticks at its power setting, before the server's machine time: rounded here, once, so that the time's own
     * rounding is the one Nookworks evens the power over ({@link #energyPerTick}).
     */
    private int brewAsMade() {
        return Math.max(1, (int) Math.round(BREW_TICKS / Upgrades.power(this.power).speed()));
    }

    public double energyPerTick() {
        return MachineTuning.workEnergyExact(FE_PER_TICK, this.brewAsMade()) * Upgrades.power(this.power).energy();
    }

    private Optional<RecipeHolder<BrewingRecipe>> recipe(ServerLevel level, ItemStack bottle, ItemStack ingredient) {
        if (bottle.isEmpty() || ingredient.isEmpty()) {
            return Optional.empty();
        }
        return this.quickCheck.getRecipeFor(new BrewingInput(bottle, ingredient), level);
    }

    private boolean isReagent(ItemStack stack) {
        return this.level != null && this.level.recipeAccess().propertySet(RecipePropertySet.BREWING_REAGENTS).test(stack);
    }

    /**
     * Whether {@code stack} is an ingredient to put in its places, by {@code recipes} (the side's own; the client's are
     * synced): a brewing ingredient that is no bottle brewing starts from - another mod's item that is both goes to the
     * bottles, as it always has.
     */
    public static boolean isIngredient(ItemStack stack, RecipeAccess recipes) {
        return recipes.propertySet(RecipePropertySet.BREWING_REAGENTS).test(stack) && !isBottle(stack, recipes);
    }

    /** Whether {@code ingredient} does something to one of the bottles. */
    private boolean brewsAny(ServerLevel level, ItemStack ingredient) {
        if (ingredient.isEmpty() || !this.isReagent(ingredient)) {
            return false;
        }
        for (int i = 0; i < BOTTLES; i++) {
            if (this.recipe(level, this.items.get(i), ingredient).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The place whose ingredient the batch's next brewing uses: from {@link #stage} up the column, the first open place
     * that is empty (to wait for: its ingredient is put in, or it is closed) or whose ingredient - or, empty, the kind it
     * remembers - does something to the bottles; {@link #NONE} at a closed place or past the top (the batch is done), or
     * with no bottles.
     */
    private int nextStep(ServerLevel level) {
        boolean bottles = false;
        for (int i = 0; i < BOTTLES; i++) {
            bottles |= !this.items.get(i).isEmpty();
        }
        if (!bottles) {
            return NONE;
        }
        for (int place = this.stage; place < INGREDIENTS; place++) {
            if (this.closed(place)) {
                return NONE;
            }
            ItemStack held = this.items.get(INGREDIENT + place);
            ItemStack kind = held.isEmpty() ? this.kinds.getItem(place) : held;
            if (kind.isEmpty() || this.brewsAny(level, kind)) {
                return place;
            }
        }
        return NONE;
    }

    /**
     * What a used ingredient left in its place (dragon's breath's glass bottle) waits there to be drawn out below - until
     * bottles are in for the next batch: then it goes into the container below, or out of the machine, so its place can be filled
     * again. Left there, the next batch passed the place by (a glass bottle brews nothing) and a hopper could not refill
     * it: lingering potions came out splash (the 2026-10-29 review). Stopped by redstone it waits there (Nookworks' next
     * db2bc0ab: a stopped machine hands nothing out).
     */
    private void clearLeftovers(ServerLevel level, BlockPos pos) {
        if (this.holdsOutput()) {
            return;
        }
        boolean bottles = false;
        for (int i = 0; i < BOTTLES; i++) {
            bottles |= !this.items.get(i).isEmpty();
        }
        if (!bottles) {
            return;
        }
        for (int place = 0; place < INGREDIENTS; place++) {
            ItemStack held = this.items.get(INGREDIENT + place);
            if (!held.isEmpty() && !this.isReagent(held)) {
                ItemStack left = MachineIO.intoBelow(level, pos, held);
                if (!left.isEmpty()) {
                    MachineIO.popOut(level, pos, left);
                }
                this.items.set(INGREDIENT + place, ItemStack.EMPTY);
                this.setChanged();
            }
        }
    }

    /** Whether a batch is under way: brewed once at least, and not finished. */
    public boolean brewing() {
        return this.stage > 0;
    }

    /**
     * What it waits for when nothing can be brewed: water for an empty bottle, the ingredient of the open place the chain
     * is at, bottles, an ingredient, or another ingredient (none set does anything to the bottles in it); nothing in it at
     * all, it is idle.
     */
    private TecStatus waitingFor() {
        boolean bottles = false;
        for (int i = 0; i < BOTTLES; i++) {
            bottles |= !this.items.get(i).isEmpty();
            if (this.items.get(i).is(Items.GLASS_BOTTLE) && this.water() < BOTTLE_WATER) {
                return TecStatus.LOW_WATER; // an empty bottle and too little water to fill it
            }
        }
        if (this.step != NONE) {
            return TecStatus.NO_INGREDIENT;
        }
        boolean ingredient = false;
        for (int place = 0; place < INGREDIENTS; place++) {
            ingredient |= !this.items.get(INGREDIENT + place).isEmpty();
        }
        return bottles && ingredient ? TecStatus.NOTHING_TO_BREW : bottles ? TecStatus.NO_INGREDIENT
                : ingredient ? TecStatus.NO_BOTTLES : TecStatus.IDLE;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutoBrewerBlockEntity brewer) {
        ServerLevel server = (ServerLevel) level;
        brewer.giveBackRetired(level, pos);
        brewer.remember();
        brewer.handDown(server, pos);
        if (!brewer.brewing() && brewer.finished == 0) {
            brewer.fillBottles(level, pos);
        }
        if (brewer.finished == 0 && !brewer.brewing()) {
            brewer.clearLeftovers(server, pos);
        }
        int next = brewer.finished != 0 ? NONE : brewer.nextStep(server);
        if (next == NONE && brewer.stage > 0) {
            brewer.finish();
            brewer.handDown(server, pos);
        }
        if (next == NONE || next != brewer.step && brewer.step != NONE) {
            // another place's brewing: started over, as on another ingredient at a stand. Its place is not saved: loaded,
            // it has none, and the brewing saved with it went on - it was thrown away at every load (r21 review, T09-2)
            brewer.progress = 0;
        }
        brewer.step = next;
        if (next == NONE || brewer.items.get(INGREDIENT + next).isEmpty()) {
            brewer.progress = 0;
            brewer.setStatus(brewer.handOut != null ? brewer.handOut : brewer.waitingFor());
        } else if (!brewer.redstoneAllows()) {
            brewer.setStatus(TecStatus.REDSTONE);
        } else {
            double exact = brewer.energyPerTick();
            if (brewer.energyStored() < brewer.tickCost(exact)) {
                brewer.setStatus(TecStatus.NO_POWER);
            } else {
                brewer.payTick(exact);
                brewer.setStatus(TecStatus.RUNNING);
                if (++brewer.progress >= brewer.ticksPerBrew()) {
                    brewer.progress = 0;
                    brewer.brew(server, pos, next);
                }
                brewer.setChanged();
            }
        }
        brewer.showLamp(level, pos);
        for (int i = 0; i < BOTTLES; i++) {
            brewer.show(level, pos, AutoBrewerBlock.HAS_BOTTLE[i], !brewer.items.get(i).isEmpty());
        }
        brewer.showColours(level, pos);
    }

    /**
     * The colour of the brew in bottle place {@code place} as its bottle is drawn: its potion's own colour (water's
     * blue for a water bottle, as a potion's icon is tinted), the glass for an empty glass bottle.
     */
    public int bottleColour(int place) {
        return this.colours[place];
    }

    /** The colour {@code bottle}'s brew is drawn in: see {@link #bottleColour}. */
    public static int colourOf(ItemStack bottle) {
        if (bottle.is(Items.GLASS_BOTTLE)) {
            return GLASS_COLOUR;
        }
        PotionContents contents = bottle.get(DataComponents.POTION_CONTENTS);
        return contents == null ? WATER_COLOUR : contents.getColor() | 0xFF000000;
    }

    /**
     * Its bottles' colours worked out again, and clients told when one has changed (a place emptied keeps its last: no
     * bottle is drawn there).
     */
    private void showColours(Level level, BlockPos pos) {
        boolean changed = false;
        for (int i = 0; i < BOTTLES; i++) {
            ItemStack bottle = this.items.get(i);
            int colour = bottle.isEmpty() ? this.colours[i] : colourOf(bottle);
            if (colour != this.colours[i]) {
                this.colours[i] = colour;
                changed = true;
            }
        }
        if (changed) {
            level.sendBlockUpdated(pos, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The batch is done: its bottles brewed in it are finished, to be handed down, and the next batch starts at the bottom. */
    private void finish() {
        for (int i = 0; i < BOTTLES; i++) {
            if ((this.batch & 1 << i) != 0 && !this.items.get(i).isEmpty()) {
                this.finished |= 1 << i;
            }
        }
        this.batch = 0;
        this.stage = 0;
        java.util.Arrays.fill(this.steps, 0);
        this.retryAt = 0;
        this.setChanged();
    }

    /**
     * Its finished bottles down (see the class), each into the container below, or - with none there - dropped out as
     * Nookworks' machines drop theirs (OutputBuffer.handDownMade: below if that is open, else on top if that is); what a full
     * container below cannot take, what has nowhere open to drop, or what another mod's pipe set on the brewer draws, waits
     * in its place ({@link #handOut}), tried again a
     * beat later. Stopped by redstone they wait in their places, said so (Nookworks' next db2bc0ab: a stopped machine
     * hands nothing out; a pipe may still draw them).
     */
    private void handDown(ServerLevel level, BlockPos pos) {
        if (this.finished == 0) {
            this.handOut = null;
            return;
        }
        if (this.holdsOutput()) {
            // tried again the moment it runs, so it does not say Redstone for a beat after (the 2026-11-26 review)
            this.handOut = TecStatus.REDSTONE;
            this.retryAt = 0;
            return;
        }
        if (level.getGameTime() < this.retryAt) {
            return;
        }
        boolean waiting = false;
        boolean moved = false;
        for (int i = 0; i < BOTTLES; i++) {
            if ((this.finished & 1 << i) == 0) {
                continue;
            }
            ItemStack bottle = this.items.get(i);
            if (bottle.isEmpty()) {
                this.finished &= ~(1 << i);
                continue;
            }
            ItemStack left = OutputBuffer.handDownMade(level, pos, bottle);
            if (left.isEmpty()) {
                this.items.set(i, ItemStack.EMPTY);
                this.finished &= ~(1 << i);
                moved = true;
            } else {
                waiting = true;
            }
        }
        this.handOut = waiting ? TecStatus.OUTPUT_BLOCKED : null;
        this.retryAt = waiting && !moved ? level.getGameTime() + OutputBuffer.BEAT : 0;
        if (moved) {
            this.setChanged();
        }
    }

    /**
     * One brewing, as the stand's, with the ingredient in place {@code place}: each bottle it changes, changed; one of it
     * used; the batch on up past that place, and the players near it have brewed with it (its advancement: no one need take
     * the potion out by hand now). What it leaves (dragon's breath's glass bottle) goes into the container below; with
     * none there taking it, it stays in that place once the ingredient is used up, to be drawn out below, and while more
     * is left it is put out of the machine as Nookworks' machines put out what they cannot keep (below if that is open,
     * else on top). Another mod may brew it its own way, or stop it, through NeoForge's brewing events, which are given
     * the stand's slots: the three bottles and this ingredient.
     */
    private void brew(ServerLevel level, BlockPos pos, int place) {
        int slot = INGREDIENT + place;
        NonNullList<ItemStack> stand = NonNullList.withSize(INGREDIENT + 1, ItemStack.EMPTY);
        for (int i = 0; i < BOTTLES; i++) {
            stand.set(i, this.items.get(i));
        }
        stand.set(INGREDIENT, this.items.get(slot));
        if (EventHooks.onPotionAttemptBrew(stand)) {
            this.fromStand(stand, slot);
            this.setChanged();
            return;
        }
        ItemStack ingredient = stand.get(INGREDIENT);
        for (int i = 0; i < BOTTLES; i++) {
            ItemStack bottle = stand.get(i);
            BrewingInput input = new BrewingInput(bottle, ingredient);
            Optional<RecipeHolder<BrewingRecipe>> recipe = this.recipe(level, bottle, ingredient);
            if (recipe.isPresent()) {
                stand.set(i, recipe.get().value().assemble(input));
                this.batch |= 1 << i;
                this.steps[i]++;
            }
        }
        EventHooks.onPotionBrewed(stand);
        ItemStackTemplate remainder = ingredient.getCraftingRemainder();
        ingredient.shrink(1);
        if (remainder != null) {
            ItemStack left = MachineIO.intoBelow(level, pos, remainder.create());
            if (!left.isEmpty() && ingredient.isEmpty()) {
                ingredient = left;
            } else if (!left.isEmpty()) {
                MachineIO.popOut(level, pos, left);
            }
        }
        stand.set(INGREDIENT, ingredient);
        this.fromStand(stand, slot);
        this.stage = place + 1;
        this.retryAt = 0;
        level.levelEvent(1035, pos, 0);
        TecTriggers.didNear(level, pos, TecTriggers.POTION_BREWED);
        if (java.util.Arrays.stream(this.steps).anyMatch(brewed -> brewed >= THREE_STEPS)) {
            TecTriggers.didNear(level, pos, TecTriggers.BREWED_THREE);
        }
    }

    /** Takes back what a brewing left in the stand's slots: the bottles, and the ingredient into place {@code slot}. */
    private void fromStand(NonNullList<ItemStack> stand, int slot) {
        for (int i = 0; i < BOTTLES; i++) {
            this.items.set(i, stand.get(i));
        }
        this.items.set(slot, stand.get(INGREDIENT));
    }

    /** A bottle put in, taken out or swapped by anything but its brewing is no longer one it finished. */
    @Override
    public void setItem(int slot, ItemStack stack) {
        this.unfinish(slot);
        super.setItem(slot, stack);
        this.putBack(slot);
    }

    /** The bottle each place last held that its brewing had finished or had under way, taken out this tick, and its marks. */
    private final ItemStack[] takenOut = new ItemStack[BOTTLES];
    private final int[] takenMarks = new int[BOTTLES];
    private final long[] takenAt = new long[BOTTLES];

    /**
     * A bottle back in its place the very tick it went is one whose taking was called off: a hopper or a pipe with no room
     * for it takes it out on trial and sets it back, through {@link #setItem} both times. It is finished as it was - it
     * was forgotten, and the brewer held it for good, "nothing to brew" (the review of 2026-12-14).
     */
    private void putBack(int slot) {
        if (slot < BOTTLES && this.takenOut[slot] != null && this.level != null && this.level.getGameTime() == this.takenAt[slot]
                && ItemStack.matches(this.items.get(slot), this.takenOut[slot])) {
            this.finished |= (this.takenMarks[slot] & 1) << slot;
            this.batch |= (this.takenMarks[slot] >> 1 & 1) << slot;
        }
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        this.unfinish(slot);
        return super.removeItem(slot, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        this.unfinish(slot);
        return super.removeItemNoUpdate(slot);
    }

    /**
     * A bottle place changed by anything but its brewing (which writes its bottles straight into the slots): its bottle is
     * no longer one finished, nor one brewed in the batch under way - a water bottle swapped in mid-batch is not handed
     * down as done.
     */
    private void unfinish(int slot) {
        if (slot < BOTTLES) {
            int marks = (this.finished >> slot & 1) | (this.batch >> slot & 1) << 1;
            // the trial sets the bottle's copy in its place first, then shrinks that one where it lies and sets it, empty by then
            if (marks != 0 && this.level != null && !this.items.get(slot).isEmpty()) {
                this.takenOut[slot] = this.items.get(slot).copy();
                this.takenMarks[slot] = marks;
                this.takenAt[slot] = this.level.getGameTime();
            }
            this.finished &= ~(1 << slot);
            this.batch &= ~(1 << slot);
        }
    }

    /** Another ingredient clicked in over the one brewing starts the brewing over, as at a stand. */
    @Override
    protected void swapped(int slot) {
        if (this.step != NONE && slot == INGREDIENT + this.step) {
            this.progress = 0;
        }
    }

    /**
     * {@code player} took {@code stack} out of its screen: a potion counts as brewed by them, as one taken from a stand
     * (vanilla's advancement, NeoForge's event), and earns the Auto Brewer's own.
     */
    public static void taken(Player player, ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents != null && player instanceof ServerPlayer server) {
            EventHooks.onPlayerBrewedPotion(player, stack);
            CriteriaTriggers.BREWED_POTION.trigger(server, contents);
            TecTriggers.did(player, TecTriggers.POTION_BREWED);
        }
    }

    @Override
    public int guiEnergyRate() {
        return (int) Math.round(this.energyPerTick());
    }

    /** Its status, and its power setting when above x1, as Nookworks' heat machines read in Jade with the add-on. */
    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        Component power = Upgrades.powerLine(this.power);
        if (power != null) {
            lines.accept(power);
        }
    }

    @Override
    public int guiProgress() {
        return this.progress;
    }

    @Override
    public int guiProgressMax() {
        return this.ticksPerBrew();
    }

    /** Which place the brewing under way uses or waits for, counted from 1 at the bottom; 0 for none (its screen names it). */
    @Override
    public int guiExtra() {
        return this.step + 1;
    }

    /**
     * Whether {@code stack} is a bottle brewing starts from, as the stand takes one: what the brewing recipes take in, or
     * #minecraft:brewing_potion_inputs (the potions, a glass bottle) - another mod's or a datapack's too. {@code recipes}
     * the side's own (the client's are synced); with none to ask, the tag alone.
     */
    public static boolean isBottle(ItemStack stack, @Nullable RecipeAccess recipes) {
        return recipes != null ? PotionIngredient.isPotionInput(stack, recipes) : stack.is(ItemTags.BREWING_POTION_INPUTS);
    }

    /**
     * What slot {@code slot} takes with {@code held} in it, on either side (its screen): a bottle into an empty bottle
     * place, a brewing ingredient by the side's own recipes (the client's are synced; with none to ask, any) into an open
     * place ({@code closed}: bit {@code p} for place {@code p}, as the screen is told).
     */
    public static boolean takes(int slot, ItemStack stack, ItemStack held, @Nullable RecipeAccess recipes, int closed) {
        if (slot < BOTTLES) {
            return isBottle(stack, recipes) && held.isEmpty();
        }
        if (slot >= SLOTS || (closed & 1 << slot - INGREDIENT) != 0) {
            return false;
        }
        return recipes == null || recipes.propertySet(RecipePropertySet.BREWING_REAGENTS).test(stack);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack, slot < this.items.size() ? this.items.get(slot) : ItemStack.EMPTY,
                this.level == null ? null : this.level.recipeAccess(), this.closed);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return isBottle(stack, this.level == null ? null : this.level.recipeAccess()) ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.UP ? FROM_ABOVE : side == Direction.DOWN ? FROM_BELOW : FROM_SIDES;
    }

    /**
     * Ingredients go in from above (below, their places only give out what a used one leaves), each into a place holding
     * or remembering its kind, or an open place that knows none and whose kind no other place holds or remembers - never
     * into another kind's place, so one hopper feeds a whole chain; bottles only before a batch's first brewing is done
     * and while none finished waits to go down, so a chain brews whole sets.
     */
    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot < BOTTLES) {
            return !this.brewing() && this.finished == 0 && this.canPlaceItem(slot, stack);
        }
        if (side == Direction.DOWN || !this.canPlaceItem(slot, stack)) {
            return false;
        }
        return fits(slot - INGREDIENT, stack, this::heldAt, this.kinds::getItem, this::closed);
    }

    /** What ingredient place {@code place} (0 the bottom) holds. */
    private ItemStack heldAt(int place) {
        return this.items.get(INGREDIENT + place);
    }

    /**
     * Whether {@code stack} may go into ingredient place {@code place} by its memory, as from a hopper: the place is open
     * and holds or remembers that kind, or knows none while no other open place holds or remembers it. {@code held},
     * {@code kind} and {@code closed} tell, for a place, what is in it, the kind it remembers and whether it is closed:
     * the block entity's own, or its screen's as the server last sent them.
     */
    private static boolean fits(int place, ItemStack stack, IntFunction<ItemStack> held, IntFunction<ItemStack> kind, IntPredicate closed) {
        if (closed.test(place)) {
            return false;
        }
        ItemStack own = kindAt(place, held, kind);
        if (!own.isEmpty()) {
            return ItemStack.isSameItemSameComponents(own, stack);
        }
        for (int other = 0; other < INGREDIENTS; other++) {
            if (other != place && !closed.test(other) && ItemStack.isSameItemSameComponents(kindAt(other, held, kind), stack)) {
                return false;
            }
        }
        return true;
    }

    /** What place {@code place} holds, or with nothing in it the kind it remembers; empty for neither. */
    private static ItemStack kindAt(int place, IntFunction<ItemStack> held, IntFunction<ItemStack> kind) {
        ItemStack in = held.apply(place);
        return in.isEmpty() ? kind.apply(place) : in;
    }

    /**
     * The ingredient place (0 the bottom) a click or a shift-click puts {@code stack} into, by the rule hoppers follow
     * ({@link #fits}): the first place holding that kind with room left, else the first empty place it fits; -1 for none
     * (the place holding it is full, or every open place holds or remembers another kind). Topped up first, more wart
     * clicked in fills its own place to a stack and stops there rather than spilling into the next one. {@code held},
     * {@code kind} and {@code closed} as for {@link #fits}.
     */
    public static int placeFor(ItemStack stack, IntFunction<ItemStack> held, IntFunction<ItemStack> kind, IntPredicate closed) {
        for (int place = 0; place < INGREDIENTS; place++) {
            ItemStack in = held.apply(place);
            if (!closed.test(place) && ItemStack.isSameItemSameComponents(in, stack) && in.getCount() < in.getMaxStackSize()) {
                return place;
            }
        }
        for (int place = 0; place < INGREDIENTS; place++) {
            if (held.apply(place).isEmpty() && fits(place, stack, held, kind, closed)) {
                return place;
            }
        }
        return -1;
    }

    /** {@link #placeFor(ItemStack, IntFunction, IntFunction, IntPredicate)} by what is in it now; -1 for none. */
    public int placeFor(ItemStack stack) {
        return placeFor(stack, this::heldAt, this.kinds::getItem, this::closed);
    }

    /**
     * Out from below: a bottle finished, or one no batch is brewing nor would brew - but never an empty glass bottle in a
     * bottle place, which waits there for its water as its status says (no recipe brews the glass itself, so a hopper
     * below drew one out before the tank had filled it: the trial Wither line of 2026-12-10 threw four to twelve of them
     * a Wither); from an ingredient place, what a used one left there (no ingredient itself: dragon's breath's
     * glass bottle), as from a stand.
     */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (side != Direction.DOWN) {
            return false;
        }
        if (slot >= INGREDIENT) {
            return this.level != null && !this.isReagent(stack);
        }
        if ((this.finished & 1 << slot) != 0) {
            return true;
        }
        return !stack.is(Items.GLASS_BOTTLE)
                && !this.brewing() && !(this.level instanceof ServerLevel server && this.nextStep(server) != NONE);
    }

    /**
     * Broken, its water goes with its item, one to a stack while it holds some, as its siblings with a tank keep theirs
     * (Nookworks' rule for a machine's liquids) - it was poured away (the self-check of 2026-11-28).
     */
    @Override
    protected void heldFluids(Consumer<net.neoforged.neoforge.fluids.FluidStack> out) {
        super.heldFluids(out);
        out.accept(Tanks.held(this.water));
    }

    @Override
    protected void restoreFluid(net.neoforged.neoforge.fluids.FluidStack fluid) {
        if (!Tanks.restore(this.water, fluid)) {
            super.restoreFluid(fluid);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("progress", this.progress);
        output.putInt("power", this.power);
        output.putInt("finished", this.finished);
        output.putInt("stage", this.stage);
        output.putIntArray("bottle_steps", this.steps.clone());
        output.putInt("batch", this.batch);
        output.putInt("closed_places", this.closed);
        this.water.serialize(output.child("water"));
        List<ItemStack> kinds = new ArrayList<>(); // read by 1.3 and before
        // each with its place: from the bare list one whose item had left the game was passed over, the rest moving up
        ValueOutput.TypedOutputList<ItemStackWithSlot> placed = output.list("kinds_by_place", ItemStackWithSlot.CODEC);
        for (int place = 0; place < INGREDIENTS; place++) {
            ItemStack kind = this.kinds.getItem(place);
            kinds.add(kind);
            if (!kind.isEmpty()) {
                placed.add(new ItemStackWithSlot(place, kind));
            }
        }
        output.store("place_kinds", ItemStack.OPTIONAL_CODEC.listOf(), kinds);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.progress = input.getIntOr("progress", 0);
        this.power = Math.clamp(input.getIntOr("power", 0), 0, Upgrades.POWER_SPEED.length - 1);
        this.finished = input.getIntOr("finished", 0) & (1 << BOTTLES) - 1;
        this.stage = Math.clamp(input.getIntOr("stage", 0), 0, INGREDIENTS);
        int[] steps = input.getIntArray("bottle_steps").orElse(new int[0]);
        for (int i = 0; i < BOTTLES; i++) {
            this.steps[i] = i < steps.length ? Math.clamp(steps[i], 0, INGREDIENTS) : 0;
        }
        input.child("water").ifPresent(this.water::deserialize);
        this.batch = input.getIntOr("batch", 0) & (1 << BOTTLES) - 1;
        this.closed = input.getIntOr("closed_places", 0) & (1 << INGREDIENTS) - 1;
        var placed = input.list("kinds_by_place", ItemStackWithSlot.CODEC);
        List<ItemStack> kinds = placed.isPresent() ? List.of() : input.read("place_kinds", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int place = 0; place < INGREDIENTS; place++) {
            this.kinds.setItem(place, place < kinds.size() ? kinds.get(place) : ItemStack.EMPTY);
        }
        if (placed.isPresent()) {
            for (ItemStackWithSlot kind : placed.get()) {
                if (kind.isValidInContainer(INGREDIENTS)) {
                    this.kinds.setItem(kind.slot(), kind.stack());
                }
            }
        }
        if (SpeedGear.of(this.items.get(OLD_GEAR)) != null) {
            this.retireSlot(input, OLD_GEAR);
            this.items.set(OLD_GEAR, ItemStack.EMPTY);
        }
    }

    /** A client is told only its bottles' colours, for their tint on its lid (its slots go to a screen through its menu). */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("bottle_colours", this.colours.clone());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        this.readColours(input);
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        this.readColours(input);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The colours a client is told; its bottles drawn again in them, whichever of this and its block state came first. */
    private void readColours(ValueInput input) {
        input.getIntArray("bottle_colours").ifPresent(told -> System.arraycopy(told, 0, this.colours, 0, Math.min(told.length, BOTTLES)));
        if (this.level != null && this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }
}
