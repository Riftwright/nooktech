package dev.nooktech.farm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.feature.Permission;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The Animal Feeder: a trough with a feed hopper over it. Every few seconds it feeds the grown animals round it, two of
 * a kind at a time - as a player feeds a pair to breed them - while there are fewer than {@link #CROWD} of that kind in
 * its reach; then it waits. It takes no power, and draws no animal to it: they must be within its reach,
 * {@link #REACH} blocks out and two up, as far as a pen round it.
 * <p>
 * It feeds as a player does, by hand: as its owner (Nookworks' Permission.actor), one of the food in hand, a click on
 * the animal - so the game's own rules for each animal hold, not a list of the add-on's: a horse breeds only tame and on
 * golden food, an axolotl's bucket of fish leaves its water bucket (handed down, as a machine's results are), and a claim
 * mod that keeps a neighbour's animals from a stranger's hand keeps them from the owner's feeder too. An animal that
 * cannot be tamed by it is not offered food at all (an untamed wolf, cat or horse would be tamed by, or grow fond of, the
 * hand). An animal it fed is left alone for as long as vanilla leaves a pair between two breedings, so a pair kept apart
 * by a fence, or a mule, eats once, not every few seconds.
 * <p>
 * It takes only food ({@link #FOOD}: vanilla's foods of the animals that breed, a data pack may add more), by hand, by a
 * hopper or in its screen: a block clicked on it is not swallowed, and a mixed hopper line cannot clog it.
 */
public class FeederBlockEntity extends TecMachineBlockEntity {
    public static final int SLOTS = 9;
    public static final int REACH = 4;
    /** Animals of a kind round it past which it feeds that kind no more. */
    public static final int CROWD = 16;
    public static final int INTERVAL = 100;
    /** What it takes: #nooktech:feeder_food. */
    public static final TagKey<Item> FOOD = ItemTags.create(NookTech.id("feeder_food"));
    /**
     * How long an animal it fed is left alone: vanilla's wait between two breedings, so one that bred is ready again just
     * as its rest ends, and one that fell in love but could not breed (a mule; a pair a fence keeps apart) waits as long.
     * An animal a claim kept from it is asked about again after as long, as Nookworks keeps its answers.
     */
    public static final int REST = 6000;
    /** ...one that ate without falling in love (a hurt horse given wheat heals), or would eat nothing in it: as long as love lasts. */
    public static final int SHORT_REST = 600;
    /** How full its trough shows (FeederBlock.FILL): empty, then by thirds of what its nine slots hold. */
    public static final int FILL_STEPS = 3;
    private static final int[] ALL;

    static {
        ALL = new int[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            ALL[i] = i;
        }
    }

    private int wait;
    /**
     * The animals it fed or offered food lately, by id: until when they are left alone, and whether a claim kept them from
     * it. Not saved: a world loaded anew forgets, at most a feeding sooner than it would have had.
     */
    private final Map<UUID, Rest> resting = new HashMap<>();

    private record Rest(long until, boolean refused) {}

    /** What came of offering an animal its food. */
    enum Offer {
        /** It ate and fell in love. */
        IN_LOVE,
        /** It ate, and is not in love (a hurt horse healed by wheat). */
        ATE,
        /** It would eat none of the food in the feeder (a tame horse at full health is offered no golden food). */
        NOT_EATEN,
        /** The hand was kept from it (a claim mod, by NeoForge's entity-interact event). */
        REFUSED
    }

    public FeederBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.FEEDER.get(), pos, state, SLOTS, 0, 0, 0);
    }

    @Override
    public TecLayout layout() {
        return TecLayout.FEEDER;
    }

    public AABB reach() {
        return new AABB(this.worldPosition).inflate(REACH, 0, REACH).expandTowards(0, 2, 0).expandTowards(0, -1, 0);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FeederBlockEntity feeder) {
        if (!feeder.redstoneAllows()) {
            feeder.setStatus(TecStatus.REDSTONE);
        } else if (++feeder.wait >= INTERVAL) {
            feeder.wait = 0;
            feeder.setStatus(feeder.isEmpty() ? TecStatus.IDLE : feeder.feed((ServerLevel) level));
        }
        feeder.showLamp(level, pos);
        feeder.show(level, pos, FeederBlock.FILL, feeder.fill()); // its trough drawn as full as its slots are
    }

    /** How full it is, 0 (empty) to {@link #FILL_STEPS}: any food at all shows the first step. */
    public int fill() {
        int held = 0;
        int room = 0;
        for (ItemStack stack : this.items) {
            held += stack.getCount();
            room += stack.isEmpty() ? Item.DEFAULT_MAX_STACK_SIZE : stack.getMaxStackSize();
        }
        return held == 0 ? 0 : Math.clamp((int) Math.ceil(FILL_STEPS * (double) held / room), 1, FILL_STEPS);
    }

    /**
     * Feeds a pair of each kind that is ready and not crowded, while it has their food - or the partner of one already in
     * love (a player fed it, or its partner would not eat). What came of it, for its status: {@link TecStatus#RUNNING}
     * if it fed any; else why not - animals ready that a claim keeps from it, a kind ready with none of the food that
     * breeds it in it, every kind ready already as many as it feeds, or no grown animals ready round it.
     */
    public TecStatus feed(ServerLevel level) {
        long now = level.getGameTime();
        this.resting.values().removeIf(rest -> rest.until() <= now);
        Map<EntityType<?>, List<Animal>> kinds = new LinkedHashMap<>();
        for (Animal animal : level.getEntitiesOfClass(Animal.class, this.reach(), Animal::isAlive)) {
            kinds.computeIfAbsent(animal.getType(), k -> new ArrayList<>()).add(animal);
        }
        FakePlayer hand = null;
        boolean fed = false;
        boolean crowded = false;
        boolean hungry = false;
        boolean refused = false;
        for (List<Animal> kind : kinds.values()) {
            List<Animal> ready = new ArrayList<>();
            int inLove = 0;
            for (Animal animal : kind) {
                Rest rest = this.resting.get(animal.getUUID());
                if (animal.isInLove()) {
                    inLove++;
                } else if (rest != null) {
                    refused |= rest.refused();
                } else if (mayBreed(animal)) {
                    ready.add(animal);
                }
            }
            int lonely = inLove % 2;
            if (ready.size() + lonely < 2 || !eatsFeed(ready.getFirst())) {
                continue;
            }
            // the babies already coming (a pair in love, or one waiting for its partner) count against the crowd
            int pairs = CROWD - kind.size() - (inLove + 1) / 2;
            if (pairs < 0 || pairs == 0 && lonely == 0) {
                crowded = true;
                continue;
            }
            int want = Math.min(lonely + 2 * pairs, ready.size());
            want -= (want - lonely) % 2;
            Util.shuffle(ready, level.getRandom()); // so a third of a kind is not always the one left over
            int given = 0;
            for (Animal animal : ready) {
                if (given >= want) {
                    break;
                }
                boolean startsPair = (given + lonely) % 2 == 0;
                if (this.foodFor(animal) < (startsPair ? 2 : 1)) {
                    hungry = true;
                    break;
                }
                if (hand == null) {
                    hand = Permission.actor(level, this.owner());
                }
                Offer offer = this.offer(level, hand, animal);
                if (offer == Offer.IN_LOVE) {
                    given++;
                    if (!startsPair) { // the second of a pair in love: a breeding, its owner's
                        dev.nooktech.advancement.TecStats.credit(level, this.owner(), dev.nooktech.advancement.TecStats.FEEDER_BRED, 1);
                    }
                }
                refused |= offer == Offer.REFUSED;
                hungry |= offer == Offer.NOT_EATEN; // food of its kind, but none that breeds it (wheat for a tame horse)
                long rest = offer == Offer.IN_LOVE || offer == Offer.REFUSED ? REST : SHORT_REST;
                this.resting.put(animal.getUUID(), new Rest(now + rest, offer == Offer.REFUSED));
            }
            fed |= given > 0;
        }
        if (fed) {
            this.setChanged();
            return TecStatus.RUNNING;
        }
        return refused ? TecStatus.ANIMALS_PROTECTED : hungry ? TecStatus.NO_FOOD : crowded ? TecStatus.CROWDED : TecStatus.NO_ANIMALS;
    }

    /**
     * Whether it may offer {@code animal} food to breed it, as a player might: grown, not resting from its last breeding,
     * not in love already - and, of the animals a hand tames, tame (an untamed wolf, cat or nautilus would be tamed to the
     * feeder's hand, an untamed horse only grows less wild; neither breeds).
     */
    static boolean mayBreed(Animal animal) {
        if (animal.getAge() != 0 || !animal.canFallInLove()) {
            return false;
        }
        return !(animal instanceof TamableAnimal tamable && !tamable.isTame()) && !(animal instanceof AbstractHorse horse && !horse.isTamed());
    }

    /** Whether anything the feeder takes is food for {@code animal}: a parrot, which breeds on nothing, is not hungry. */
    private static boolean eatsFeed(Animal animal) {
        for (Holder<Item> food : BuiltInRegistries.ITEM.getTagOrEmpty(FOOD)) {
            if (animal.isFood(new ItemStack(food))) {
                return true;
            }
        }
        return false;
    }

    /** How much of what {@code animal} eats it holds, over all its slots. */
    private int foodFor(Animal animal) {
        int food = 0;
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty() && animal.isFood(stack)) {
                food += stack.getCount();
            }
        }
        return food;
    }

    /**
     * Offers {@code animal} its food as {@code hand}, a player's click with one in hand: each kind of food it eats that the
     * feeder holds, in slot order, until one is eaten. Claim mods are asked first, as for a player's click (NeoForge's
     * entity-interact event); then the animal does what it does with the food in a player's hand. One eaten is taken from
     * its slot; what it leaves in the hand (a water bucket) is handed down, or put out where nothing below takes it.
     */
    Offer offer(ServerLevel level, FakePlayer hand, Animal animal) {
        ItemStack held = hand.getItemInHand(InteractionHand.MAIN_HAND);
        hand.snapTo(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5, 0.0F, 0.0F);
        hand.setShiftKeyDown(false);
        Set<Item> offered = new HashSet<>();
        try {
            for (ItemStack stack : this.items) {
                if (stack.isEmpty() || !animal.isFood(stack) || !offered.add(stack.getItem())) {
                    continue;
                }
                ItemStack food = stack.copyWithCount(1);
                hand.setItemInHand(InteractionHand.MAIN_HAND, food);
                Vec3 at = animal.position();
                if (CommonHooks.onInteractEntity(hand, animal, InteractionHand.MAIN_HAND, at) != null) {
                    return Offer.REFUSED;
                }
                animal.interact(hand, InteractionHand.MAIN_HAND, at);
                ItemStack left = hand.getItemInHand(InteractionHand.MAIN_HAND);
                boolean eaten = left != food || food.getCount() != 1;
                if (eaten) {
                    stack.shrink(1);
                    this.setChanged(); // eaten without falling in love (a hurt horse healed), nothing else marked it
                    if (!left.isEmpty() && left != food) {
                        // what the container below has no room for (a chest full of water buckets) is put out on top,
                        // not lost: deliverBelow hands back what did not fit and only drops it with no container there
                        ItemStack rest = MachineIO.deliverBelow(level, this.worldPosition, left);
                        if (!rest.isEmpty()) {
                            MachineIO.popOut(level, this.worldPosition, rest);
                        }
                    }
                    return animal.isInLove() ? Offer.IN_LOVE : Offer.ATE;
                }
                if (animal.isInLove()) {
                    return Offer.IN_LOVE; // another mod's animal, fallen in love at the sight of it
                }
            }
            return Offer.NOT_EATEN;
        } finally {
            hand.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
    }

    @Override
    public int guiEnergyRate() {
        return 0;
    }

    @Override
    public int guiProgress() {
        return this.wait;
    }

    @Override
    public int guiProgressMax() {
        return INTERVAL;
    }

    /** What slot {@code slot} takes, on either side (SlotRules): food ({@link #FOOD}), in its nine. */
    public static boolean takes(int slot, ItemStack stack) {
        return slot >= 0 && slot < SLOTS && stack.is(FOOD);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return takes(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL;
    }
}
