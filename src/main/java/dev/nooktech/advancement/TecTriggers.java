package dev.nooktech.advancement;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.predicates.MinMaxBounds;
import net.minecraft.advancements.triggers.CriterionTrigger;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's advancement triggers: a speed gear or an electrode fitted into a machine ({@code nooktech:fitted}, by
 * the item and, where asked, the machine's block), a heat machine's power set ({@code nooktech:power_set}, by the step, 0
 * for x1), a structure standing built ({@code nooktech:built}, by its kind: coke_oven, blast_furnace) - the pack's own
 * hidden advancements use them too. And the advancements of a thing done that only the add-on can tell ({@link #did}),
 * awarded as Nookworks awards its own (its Mob Bottle's): a {@code minecraft:impossible} criterion granted from the code
 * - the tab's (a belt ridden, a wire strung, the first pig iron, a house moved...) and the quest book's display-less
 * {@code quest/} ones (the series' rules of 2026-11-28: advancements are points worth remembering, the quests the making).
 * A machine's own doing with no one at it goes to its owner ({@link #didOwner}), kept for them while they are away.
 */
public final class TecTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, NookTech.MODID);

    public static final DeferredHolder<CriterionTrigger<?>, Fitted> FITTED = TRIGGERS.register("fitted", Fitted::new);
    public static final DeferredHolder<CriterionTrigger<?>, PowerSet> POWER_SET = TRIGGERS.register("power_set", PowerSet::new);
    public static final DeferredHolder<CriterionTrigger<?>, Built> BUILT = TRIGGERS.register("built", Built::new);
    /** How far from a structure's controller a player counts as there when it stands built. */
    private static final double BUILT_REACH = 16.0;
    /** The criterion of an advancement awarded by {@link #did} (tools/gen_data.py writes it so). */
    public static final String DONE = "done";
    /*
     * The advancements of things done, each by its name (data/nooktech/advancement/<name>.json). Those of the tab mark a
     * point worth remembering (the series' rules of 2026-11-28); those under quest/ have no display - no tab, toast or
     * chat line - and are what only the add-on's code can tell, for the pack's quest book to point at.
     */
    /** A running belt ridden. */
    public static final String BELT_RIDDEN = "conveyor_belt";
    /** A zipline ridden to its end; {@link #ZIPLINE_LONG} one 48 blocks long or more. */
    public static final String ZIPLINE_RIDDEN = "zipline_handle";
    /** A player carried in a gondola from one station to the other. */
    public static final String ROPEWAY_RIDDEN = "ropeway";
    /** A ropeway line finished 256 blocks long or more, by the player who strung its last cable (a goal). */
    public static final String LONG_ROPEWAY = "long_ropeway";
    /** A Storage Terminal opened that reaches a container. */
    public static final String TERMINAL_JOINED = "storage_terminal";
    /** A wire strung between two Utility Poles. */
    public static final String WIRE_STRUNG = "utility_pole";
    /** A Power Meter's last second at 10,000 FE/t or more (a challenge). */
    public static final String HIGH_VOLTAGE = "high_voltage";
    /** The first pig iron a Blast Furnace gives: those near it, and whoever takes it. */
    public static final String PIG_IRON_TAPPED = "blast_furnace";
    /** A block with things in it carried on a Hand Truck and set down somewhere else. */
    public static final String MOVED_HOUSE = "hand_truck";
    /** The 1,000th steel ingot of a player's Converters and Arc Furnaces (a challenge; TecStats#STEEL_TOWN). */
    public static final String STEEL_TOWN = "steel_town";
    /** A Quarry started digging; {@link #ROCK_BOTTOM} its chunks dug to the world's floor (its owner's, a challenge). */
    public static final String QUARRY_STARTED = "quarry";
    public static final String ROCK_BOTTOM = "rock_bottom";
    /** A mob registered in a Mob Data Bank its player owns, by egg or by kill (databank.MobDataBankBlockEntity). */
    public static final String MOB_REGISTERED = "mob_data_bank";
    /** Every one of vanilla's mobs in a Mob Data Bank its player owns, the Wither and the Ender Dragon too. */
    public static final String BOOK_WHOLE = "full_bestiary";
    /** Every one of the game's smithing templates, banner patterns and music discs in one Data Bank: a criterion each. */
    public static final String FULL_ARCHIVE = "full_archive";

    /** The quest book's: a Long Hopper made an outlet with the Wrench; {@link #HOPPER_FAR} a delivery 32 blocks from its intake. */
    public static final String OUTLET_MADE = "quest/long_hopper_outlet";
    public static final String HOPPER_FAR = "quest/long_hopper_far";
    /** Something put in at a belt's end; {@link #ARM_FED} a Loading Arm's handful in its machine, {@link #LINE_THREE} three machines of one belt fed. */
    public static final String BELT_DELIVERED = "quest/belt_delivered";
    public static final String ARM_FED = "quest/loading_arm_fed";
    public static final String LINE_THREE = "quest/belt_line_three";
    /** A Splitter Tunnel's items sent all three ways. */
    public static final String SPLIT_THREE_WAYS = "quest/splitter_three_ways";
    /** A line of Shafts turning the machine at its far end: any, eight Shafts long, round a corner with a Clutch in it. */
    public static final String LINE_TURNED = "quest/line_turned";
    public static final String LINE_LONG = "quest/line_turned_long";
    public static final String LINE_ROUNDED = "quest/line_rounded";
    /** A Reversing Gear's lever thrown while its line turns. */
    public static final String REVERSED = "quest/reversed";
    public static final String ZIPLINE_LONG = "quest/zipline_long";
    /** Pig iron of sinter. */
    public static final String SINTER_SMELTED = "quest/sinter_smelted";
    /** A line's power reaching a machine at a pole 64 blocks from another of the line. */
    public static final String POLE_LINE_FAR = "quest/pole_line_far";
    /** A pole with three wires. */
    public static final String POLE_HUB = "quest/pole_hub";
    /** A pole feeding the machine beside its foot, seen by those near. */
    public static final String POLE_FEEDING = "quest/pole_feeding";
    /** A full battery held as an item. */
    public static final String BATTERY_FULL = "quest/battery_full_carried";
    /** Power in a line of sixteen poles or more. */
    public static final String POLE_NETWORK_BIG = "quest/pole_network_big";
    /** A line's power taken from a battery. */
    public static final String POLE_FROM_BATTERY = "quest/pole_from_battery";
    public static final String PATTERN_SET = "quest/pattern_set";
    public static final String WOODCUTTER_SET = "quest/woodcutter_set";
    public static final String DESIGN_SET = "quest/design_set";
    public static final String TRACK_PLAYED = "quest/track_played";
    public static final String POTION_BREWED = "quest/potion_brewed";
    /** A potion of three steps or more brewed in one run. */
    public static final String BREWED_THREE = "quest/brewed_three_steps";
    /** A Fishing Machine's catch from the treasure table. */
    public static final String FISHING_TREASURE = "quest/fishing_treasure";
    /** Nookworks' Planter tilling, with the add-on's Till switch on. */
    public static final String PLANTER_TILLED = "quest/planter_tilled";
    /** A Storage Terminal opened that reaches ten containers; {@link #TERMINAL_CRAFTED} a craft from its network. */
    public static final String TERMINAL_TEN = "quest/terminal_ten";
    public static final String TERMINAL_CRAFTED = "quest/terminal_crafted";
    /** A "below" Stock Sensor's signal on, then off again once the stock came back. */
    public static final String SENSOR_RESTOCKED = "quest/sensor_restocked";
    /** A Monitor showing photos, text, a network's stock, sound; {@link #MONITOR_BIG} anything on a screen 4 by 3 or more. */
    public static final String MONITOR_PHOTO = "quest/monitor_photo";
    public static final String MONITOR_TEXT = "quest/monitor_text";
    public static final String MONITOR_STOCK = "quest/monitor_stock";
    public static final String MONITOR_SOUND = "quest/monitor_sound";
    public static final String MONITOR_BIG = "quest/monitor_big";
    /** A Monitor showing a photo taken in Nookworks' If (Photos#dimensionOf), its owner's: the pack's challenge. */
    public static final String IF_SLIDESHOW = "quest/if_slideshow";
    /** A storage network with a Terminal, a Stock Sensor and a Monitor showing its stock. */
    public static final String CONTROL_ROOM = "quest/control_room";
    /** Three packed Storage Barrels unpacked away from where they were packed. */
    public static final String BARRELS_MOVED = "quest/barrels_moved";
    /** The Stirring Tank's soul sand or soul soil, of creosote oil and liquid experience. */
    public static final String SOUL_STIRRED = "quest/soul_stirred";
    /**
     * The Stirring Tank's calcite, of quicklime, water and a Lime Kiln's gas: to the tank's owner (a line nobody stands
     * at) and whoever is near.
     */
    public static final String CALCITE_STIRRED = "quest/calcite_stirred";
    /**
     * A mob at full health caught in a Reinforced Mob Bottle. (One made a spawn egg is Nookworks' Spawn Egg Brewer's job
     * done, judged by Nookworks' own trigger for a machine's work.)
     */
    public static final String REINFORCED_CATCH = "quest/reinforced_catch";
    /** A chunk chosen to keep loaded. */
    public static final String CHUNK_CHOSEN = "quest/chunk_chosen";
    /** A Quarry started with a Cutting Unit or an Ore Dressing Unit in it (a Silk Touch or Fortune book until 2026-12-20). */
    public static final String QUARRY_ENCHANTED = "quest/quarry_enchanted";
    /** A Data Bank's work: spawners switched to a mob of it, by a click and by redstone; its templates, patterns, discs and enchantments used. */
    public static final String SPAWNER_SWITCHED = "quest/spawner_switched";
    public static final String BANK_REDSTONE = "quest/bank_redstone_switched";
    public static final String SMITHING_FROM_BANK = "quest/smithing_from_bank";
    public static final String LOOM_FROM_BANK = "quest/loom_from_bank";
    public static final String TAPE_FROM_BANK = "quest/tape_from_bank";
    public static final String BANK_ENCHANTED = "quest/bank_enchanted";
    /** Twenty blocks or more in one swing of the Heavy Hammer. */
    public static final String HAMMER_SWING = "quest/heavy_hammer_swing";
    /** Two Large Experience Tanks stacked into one. */
    public static final String XP_TANK_STACKED = "quest/xp_tank_stacked";
    /** A gondola's load set down at the far station (its sending station's owner); {@link #BALE_DELIVERED} a Cargo Bale's. */
    public static final String ROPEWAY_CARGO = "quest/ropeway_cargo";
    public static final String BALE_DELIVERED = "quest/bale_delivered";
    /** A player's Centrifuge, Data Bank and Quarry all at work within one day (TecWorks). */
    public static final String WORKS_RUNNING = "quest/works_running";

    /**
     * {@code player} did what advancement {@code name} of the add-on's asks. Nothing while that advancement is not loaded
     * (its part switched off), and nothing for no player or a fake one (a machine's hand, Nookworks' Permission.actor).
     */
    public static void did(@Nullable Player player, String name) {
        didCriterion(player, name, DONE);
    }

    /** {@code player} met criterion {@code criterion} of advancement {@code name} (one of several it asks for all of). */
    public static void didCriterion(@Nullable Player player, String name, String criterion) {
        if (!(player instanceof ServerPlayer server) || player instanceof FakePlayer) {
            return;
        }
        AdvancementHolder advancement = server.level().getServer().getAdvancements().get(NookTech.id(name));
        if (advancement != null) {
            server.getAdvancements().award(advancement, criterion);
        }
    }

    /**
     * One more time of what advancement {@code name} asks some times over ("three barrels moved"): its first criterion not
     * yet met is met, so its progress counts them (tools/gen_data.py writes such one with criteria 1, 2, 3, all asked).
     */
    public static void didNext(@Nullable Player player, String name) {
        if (!(player instanceof ServerPlayer server) || player instanceof FakePlayer) {
            return;
        }
        AdvancementHolder advancement = server.level().getServer().getAdvancements().get(NookTech.id(name));
        if (advancement == null) {
            return;
        }
        var progress = server.getAdvancements().getOrStartProgress(advancement);
        for (String criterion : advancement.value().criteria().keySet().stream().sorted().toList()) {
            if (!progress.getCriterion(criterion).isDone()) {
                server.getAdvancements().award(advancement, criterion);
                return;
            }
        }
    }

    /**
     * What advancement {@code name} asks was done by a machine of {@code owner}'s while no hand was in it: theirs, now if
     * they are here, else when they next join (TecStats' pending), as its statistics are. Nothing for a machine of no owner.
     */
    public static void didOwner(net.minecraft.world.level.Level level, java.util.@Nullable UUID owner, String name) {
        if (owner == null || !(level instanceof ServerLevel server)) {
            return;
        }
        ServerPlayer player = server.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            did(player, name);
        } else if (server.getServer().getAdvancements().get(NookTech.id(name)) != null) {
            TecStats.owe(server.getServer(), owner, name);
        }
    }

    /**
     * What advancement {@code name} asks was done by a machine at {@code pos} with no one's hand in it (the Auto Brewer's
     * brew, handed down): every player near it, as near as {@link #built} counts, did it.
     */
    public static void didNear(ServerLevel level, BlockPos pos, String name) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(pos)) <= BUILT_REACH * BUILT_REACH) {
                did(player, name);
            }
        }
    }

    /**
     * Whether a player near enough {@code pos} for {@link #didNear} has not yet done advancement {@code name} (one that is
     * loaded): what is costly to judge for it alone - a network walked - is judged only for such a one.
     */
    public static boolean anyNearLacking(ServerLevel level, BlockPos pos, String name) {
        AdvancementHolder advancement = level.getServer().getAdvancements().get(NookTech.id(name));
        if (advancement == null) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (!(player instanceof FakePlayer) && player.distanceToSqr(Vec3.atCenterOf(pos)) <= BUILT_REACH * BUILT_REACH
                    && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                return true;
            }
        }
        return false;
    }

    /** Whether a player is near enough {@code pos} for {@link #didNear}: what is costly to judge is judged only then. */
    public static boolean anyNear(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            if (!(player instanceof FakePlayer) && player.distanceToSqr(Vec3.atCenterOf(pos)) <= BUILT_REACH * BUILT_REACH) {
                return true;
            }
        }
        return false;
    }

    /**
     * {@code player} fitted {@code stack} (a speed gear or an electrode) into {@code machine} (null where it is not known: a
     * criterion asking for a machine is then not met); a client's player is ignored.
     */
    public static void fitted(Player player, ItemStack stack, @Nullable BlockEntity machine) {
        if (player instanceof ServerPlayer server && !stack.isEmpty()) {
            FITTED.get().trigger(server, stack, machine == null ? null : machine.getBlockState());
        }
    }

    /** {@code player} set a heat machine's power to {@code step}. */
    public static void powerSet(Player player, int step) {
        if (player instanceof ServerPlayer server) {
            POWER_SET.get().trigger(server, step);
        }
    }

    /** A structure of {@code kind} stands built at {@code controller}: every player near it is there for it. */
    public static void built(ServerLevel level, BlockPos controller, String kind) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(Vec3.atCenterOf(controller)) <= BUILT_REACH * BUILT_REACH) {
                BUILT.get().trigger(player, kind);
            }
        }
    }

    public static final class Fitted extends SimpleCriterionTrigger<Fitted.Instance> {
        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        void trigger(ServerPlayer player, ItemStack stack, @Nullable BlockState machine) {
            this.trigger(player, instance -> instance.item().map(item -> item.test(stack)).orElse(true)
                    && instance.machine().map(blocks -> machine != null && machine.is(blocks)).orElse(true));
        }

        /** What was fitted, and, where given, the blocks of the machines it counts in (Full Throttle's generators). */
        public record Instance(Optional<Holder<LootItemCondition>> player, Optional<ItemPredicate> item, Optional<HolderSet<Block>> machine)
                implements SimpleInstance {
            static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                    LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
                    ItemPredicate.CODEC.optionalFieldOf("item").forGetter(Instance::item),
                    RegistryCodecs.holderSet(Registries.BLOCK).optionalFieldOf("machine").forGetter(Instance::machine))
                    .apply(i, Instance::new));
        }
    }

    public static final class PowerSet extends SimpleCriterionTrigger<PowerSet.Instance> {
        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        void trigger(ServerPlayer player, int step) {
            this.trigger(player, instance -> instance.step().matches(step));
        }

        public record Instance(Optional<Holder<LootItemCondition>> player, MinMaxBounds.Ints step) implements SimpleInstance {
            static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                    LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
                    MinMaxBounds.Ints.CODEC.optionalFieldOf("step", MinMaxBounds.Ints.ANY).forGetter(Instance::step)).apply(i, Instance::new));
        }
    }

    public static final class Built extends SimpleCriterionTrigger<Built.Instance> {
        @Override
        public Codec<Instance> codec() {
            return Instance.CODEC;
        }

        void trigger(ServerPlayer player, String kind) {
            this.trigger(player, instance -> instance.structure().map(kind::equals).orElse(true));
        }

        public record Instance(Optional<Holder<LootItemCondition>> player, Optional<String> structure) implements SimpleInstance {
            static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                    LootItemCondition.CODEC.optionalFieldOf("player").forGetter(Instance::player),
                    Codec.STRING.optionalFieldOf("structure").forGetter(Instance::structure)).apply(i, Instance::new));
        }
    }

    private TecTriggers() {}
}
