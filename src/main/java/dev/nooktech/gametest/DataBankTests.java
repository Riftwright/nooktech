package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.DataBankExtension;
import dev.nooktech.databank.DataBankNetwork;
import dev.nooktech.databank.GridScroll;
import dev.nooktech.databank.MobBook;
import dev.nooktech.databank.MobData;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.databank.MobDataBankBlockEntity.Result;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecComponents;
import dev.nookworks.machine.MachineBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.spawner.SpawnerControllerBlockEntity;
import dev.nookworks.spawner.SpawnerControllerExtensions;
import dev.nookworks.spawner.SpawnerControllerMenu;
import dev.nookworks.spawner.SpawnerLinkReceiverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;

/**
 * The Mob Data Bank (dev.nooktech.databank): registering by egg only, a boss's egg and a mob not to be taken out refused;
 * a boss joining the book of every bank its killer owns when killed; switching every spawner its receiver reaches, for
 * power, at most once in five seconds; its redstone map; its data lost after ten hours of game time without power, the gap
 * reckoned across an unload; its power drawn from the receiver beside it; and its page's server half on the Spawner
 * Controller - the slot, the numbers, the buttons and the payloads.
 */
final class DataBankTests {
    static void register() {
        TecGameTests.test("data_bank_book_holds_what_a_spawner_can_take_and_bosses_apart", DataBankTests::book);
        TecGameTests.test("data_bank_registers_a_mob_by_its_egg_only", 60, DataBankTests::egg);
        TecGameTests.test("data_bank_book_takes_26_4s_frostbite_by_its_egg", DataBankTests::frostbite);
        TecGameTests.test("data_bank_boss_joins_every_bank_its_killer_owns_when_killed", 60, DataBankTests::kill);
        TecGameTests.test("data_bank_switches_linked_spawners_for_power_with_a_cooldown", 200, DataBankTests::switching);
        TecGameTests.test("data_bank_redstone_map_picks_the_mob", 260, DataBankTests::redstone);
        TecGameTests.test("data_bank_loses_its_data_after_ten_hours_unpowered", 80, DataBankTests::lose);
        TecGameTests.test("data_bank_comparator_reads_its_power_and_hours_left", DataBankTests::comparator);
        TecGameTests.test("data_bank_clock_stands_while_its_chunk_lies_unloaded_with_power", 40, DataBankTests::unloadedPowered);
        TecGameTests.test("data_bank_whose_power_stopped_just_before_its_chunk_is_saved_with_power", DataBankTests::unloadedJustAfter);
        TecGameTests.test("data_bank_draws_its_power_from_the_receiver", 60, DataBankTests::drawsPower);
        TecGameTests.test("data_bank_page_server_side_slot_numbers_buttons", 60, DataBankTests::page);
        TecGameTests.test("data_bank_keeps_its_book_in_its_item", DataBankTests::item);
        TecGameTests.test("data_bank_page_does_nothing_without_power", 40, DataBankTests::unpowered);
        TecGameTests.test("data_bank_keeps_an_egg_unseen_without_power", 60, DataBankTests::eggKept);
        TecGameTests.test("data_bank_grid_scrolls_by_wheel_and_mark", DataBankTests::scrolling);
        TecGameTests.test("data_bank_between_two_receivers_is_only_its_own_receivers", 20, DataBankTests::twoReceivers);
        TecGameTests.test("data_bank_redstone_switch_waiting_survives_a_reload", 260, DataBankTests::pendingSaved);
        TecGameTests.test("data_bank_page_holding_slot_gives_back_or_drops", 20, DataBankTests::holdingSlot);
        TecGameTests.test("data_bank_page_hidden_with_its_part_off", DataBankTests::hiddenWhenOff);
        TecGameTests.test("data_bank_item_set_down_after_ten_hours_is_wiped", 40, DataBankTests::itemExpired);
        TecGameTests.test("data_bank_full_archive_is_every_template_pattern_and_disc", 40, DataBankTests::fullArchive);
    }

    /** A receiver at {@code at} holding {@code energy} FE, a controller on it and a bank east of it owned by {@code owner}. */
    private record Rig(SpawnerLinkReceiverBlockEntity receiver, SpawnerControllerBlockEntity controller, MobDataBankBlockEntity bank,
            List<SpawnerBlockEntity> spawners) {}

    private static Rig rig(GameTestHelper helper, BlockPos at, int energy, @Nullable ServerPlayer owner, boolean spawners) {
        helper.setBlock(at, ModBlocks.SPAWNER_LINK_RECEIVER.get());
        helper.setBlock(at.above(), ModBlocks.SPAWNER_CONTROLLER.get());
        helper.setBlock(at.east(), TecBlocks.MOB_DATA_BANK.get());
        SpawnerLinkReceiverBlockEntity receiver = helper.getBlockEntity(at, SpawnerLinkReceiverBlockEntity.class);
        receiver.energy().set(energy);
        MobDataBankBlockEntity bank = helper.getBlockEntity(at.east(), MobDataBankBlockEntity.class);
        if (owner != null) {
            bank.setOwner(owner.getUUID());
        }
        List<SpawnerBlockEntity> found = List.of();
        if (spawners) {
            // a sender in the corner with a spawner above it and one beside it, both of pigs, the receiver paired with it
            BlockPos sender = new BlockPos(1, 1, 1);
            helper.setBlock(sender, ModBlocks.SPAWNER_LINK_SENDER.get());
            helper.setBlock(sender.above(), Blocks.SPAWNER);
            helper.setBlock(sender.east(), Blocks.SPAWNER);
            found = List.of(helper.getBlockEntity(sender.above(), SpawnerBlockEntity.class), helper.getBlockEntity(sender.east(), SpawnerBlockEntity.class));
            for (SpawnerBlockEntity spawner : found) {
                spawner.setEntityId(EntityTypes.PIG, helper.getLevel().getRandom());
            }
            receiver.setLink(GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(sender)), 0L);
        }
        return new Rig(receiver, helper.getBlockEntity(at.above(), SpawnerControllerBlockEntity.class), bank, found);
    }

    private static void power(GameTestHelper helper, MobDataBankBlockEntity bank) {
        bank.period(helper.getLevel(), helper.getLevel().getGameTime());
    }

    private static Identifier id(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type);
    }

    /**
     * The book's pages: a zombie and a pig (spawn eggs) a spawner can take; the Wither and the Ender Dragon bosses
     * (#c:bosses), listed after every one a spawner can take; the player and an item frame none. A mob tagged
     * #c:capturing_not_supported (Nook of the Dead's infected; no vanilla mob is, so a zombie stands in) is kept apart as
     * a danger. Neither a boss's egg nor such a mob's registers.
     */
    /**
     * 26.4's new mob, the Frostbite (a zombie that throws ice balls), goes in the book as any mob with an egg does: a spawner
     * can be set to it (the 26.4 review, 2026-12-09). Looked up by id, so on 26.3, which has none, it passes at once.
     */
    static void frostbite(GameTestHelper helper) {
        Optional<EntityType<?>> frostbite = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace("frostbite"));
        Optional<Item> egg = BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace("frostbite_spawn_egg"));
        if (frostbite.isPresent()) {
            check(helper, MobBook.kind(frostbite.get()) == MobBook.Kind.SPAWNABLE, "the Frostbite goes on a spawner: " + MobBook.kind(frostbite.get()));
            check(helper, egg.isPresent() && MobBook.registers(new ItemStack(egg.get())) == frostbite.get(), "its egg registers it");
            check(helper, MobBook.pages().stream().anyMatch(page -> page.type() == frostbite.get()), "it has a page");
        }
        helper.succeed();
    }

    static void book(GameTestHelper helper) {
        check(helper, MobBook.kind(EntityTypes.ZOMBIE) == MobBook.Kind.SPAWNABLE && MobBook.kind(EntityTypes.PIG) == MobBook.Kind.SPAWNABLE,
                "a zombie and a pig go on a spawner");
        check(helper, MobBook.kind(EntityTypes.WITHER) == MobBook.Kind.BOSS && MobBook.kind(EntityTypes.ENDER_DRAGON) == MobBook.Kind.BOSS,
                "the Wither and the Ender Dragon are bosses");
        check(helper, MobBook.kind(EntityTypes.PLAYER) == null && MobBook.kind(EntityTypes.ITEM_FRAME) == null, "no page for the player or a frame");
        // 26.4's boats and minecarts name their entity in their item as an egg does: still no page (the 26.4 review)
        for (EntityType<?> vehicle : List.of(EntityTypes.OAK_BOAT, EntityTypes.BAMBOO_RAFT, EntityTypes.MINECART, EntityTypes.COMMAND_BLOCK_MINECART)) {
            check(helper, MobBook.kind(vehicle) == null, "no page for a boat or a minecart: " + vehicle + " " + MobBook.kind(vehicle));
        }
        check(helper, MobBook.kind(EntityTypes.ZOMBIE, tag -> tag == Tags.EntityTypes.CAPTURING_NOT_SUPPORTED) == MobBook.Kind.DANGER,
                "a mob not to be taken out is a danger");
        // no egg of theirs in survival: joined by a kill, so the book can be had whole (the user, 2026-11-04)
        for (EntityType<?> rare : List.of(EntityTypes.ELDER_GUARDIAN, EntityTypes.WARDEN, EntityTypes.VEX)) {
            check(helper, MobBook.kind(rare) == MobBook.Kind.RARE && MobBook.killOnly(rare), "joined only by a kill: " + rare);
        }
        check(helper, MobBook.registers(new ItemStack(Items.ELDER_GUARDIAN_SPAWN_EGG)) == null && MobBook.registers(new ItemStack(Items.WARDEN_SPAWN_EGG)) == null
                && MobBook.registers(new ItemStack(Items.VEX_SPAWN_EGG)) == null, "nor do their eggs register");
        check(helper, MobBook.registers(new ItemStack(Items.WITHER_SPAWN_EGG)) == null && MobBook.registers(new ItemStack(Items.ENDER_DRAGON_SPAWN_EGG)) == null,
                "a boss's egg registers nothing");
        check(helper, MobBook.registers(new ItemStack(Items.ZOMBIE_SPAWN_EGG)) == EntityTypes.ZOMBIE && MobBook.registers(new ItemStack(Items.DIRT)) == null,
                "a zombie's egg registers a zombie, dirt nothing");
        List<MobBook.Page> pages = MobBook.pages();
        int lastSpawnable = -1;
        int firstBoss = Integer.MAX_VALUE;
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).kind().spawnable()) {
                lastSpawnable = i;
            } else {
                firstBoss = Math.min(firstBoss, i);
            }
        }
        check(helper, lastSpawnable < firstBoss, "the bosses come after every mob a spawner takes");
        check(helper, pages.stream().anyMatch(p -> p.type() == EntityTypes.WITHER) && pages.stream().noneMatch(p -> p.type() == EntityTypes.PLAYER),
                "the Wither has a page, the player none");
        check(helper, pages.getFirst().group() == MobBook.Group.VANILLA, "vanilla's first: " + pages.getFirst());
        int[] vanilla = MobBook.count(pages, Set.of(id(EntityTypes.ZOMBIE)), MobBook.Group.VANILLA);
        check(helper, vanilla[0] == 1 && vanilla[1] > 60, "one of vanilla's many held: " + vanilla[0] + " / " + vanilla[1]);
        helper.succeed();
    }

    /**
     * Two zombie eggs fed in with power: one registers its mob, heard, and is used up, the other, of a mob it knows, stays to be
     * taken back. With no power an egg waits. The page's slot takes no boss's egg. The owner earns the advancement, and the
     * challenge with the last of vanilla's mobs.
     */
    static void egg(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, player, false);
        MobDataBankBlockEntity bank = rig.bank();
        check(helper, !new DataBankExtension().mayPlace(0, new ItemStack(Items.WITHER_SPAWN_EGG))
                && new DataBankExtension().mayPlace(0, new ItemStack(Items.SKELETON_SPAWN_EGG)), "the slot takes a skeleton's egg, no Wither's");
        rig.receiver().energy().set(0);
        power(helper, bank);
        bank.eggs().setItem(0, new ItemStack(Items.ZOMBIE_SPAWN_EGG, 2));
        var heard = TecGameTests.heard(helper);
        helper.runAfterDelay(3, () -> {
            check(helper, !bank.powered() && bank.book().isEmpty() && bank.eggs().getItem(0).getCount() == 2, "no power: the egg waits");
            check(helper, !heard.contains(dev.nooktech.registry.TecSounds.MOB_DATA_BANK_REGISTER.get()), "nothing registered, nothing heard");
            rig.receiver().energy().set(100_000);
            power(helper, bank);
            helper.runAfterDelay(3, () -> {
                check(helper, bank.knows(EntityTypes.ZOMBIE), "the zombie registered: " + bank.book());
                check(helper, bank.eggs().getItem(0).getCount() == 1, "one egg used up, the other kept: " + bank.eggs().getItem(0));
                // heard as its own, once (the sound check of 2026-11-14: it went in silent)
                check(helper, heard.stream().filter(sound -> sound == dev.nooktech.registry.TecSounds.MOB_DATA_BANK_REGISTER.get()).count() == 1,
                        "the egg heard registered, once: " + heard);
                check(helper, TecGameTests.earned(helper, player, TecTriggers.MOB_REGISTERED), "its owner earned the advancement");
                check(helper, !TecGameTests.earned(helper, player, TecTriggers.BOOK_WHOLE), "not yet the challenge");
                // every vanilla mob but the skeleton, then its egg
                for (MobBook.Page page : MobBook.pages()) {
                    if (page.group() == MobBook.Group.VANILLA && page.type() != EntityTypes.SKELETON) {
                        bank.registerForTest(page.type());
                    }
                }
                bank.eggs().setItem(0, new ItemStack(Items.SKELETON_SPAWN_EGG));
                helper.runAfterDelay(3, () -> {
                    check(helper, bank.knows(EntityTypes.SKELETON) && bank.eggs().getItem(0).isEmpty(), "the skeleton registered");
                    check(helper, TecGameTests.earned(helper, player, TecTriggers.BOOK_WHOLE), "vanilla's book whole: the challenge");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A Wither killed by a player joins both banks that player owns, not a stranger's; a zombie killed joins none (its egg
     * registers it); a bank without power takes the kill in once it has power again. Neither boss goes on a spawner.
     */
    static void kill(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        ServerPlayer stranger = TecGameTests.serverPlayer(helper);
        MobDataBankBlockEntity first = rig(helper, new BlockPos(1, 1, 1), 100_000, player, false).bank();
        Rig second = rig(helper, new BlockPos(1, 1, 4), 0, player, false);
        MobDataBankBlockEntity theirs = rig(helper, new BlockPos(4, 1, 1), 100_000, stranger, false).bank();
        for (MobDataBankBlockEntity bank : List.of(first, second.bank(), theirs)) {
            power(helper, bank);
        }
        helper.runAfterDelay(2, () -> {
            var wither = helper.spawn(EntityTypes.WITHER, new BlockPos(4, 2, 5));
            wither.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), Float.MAX_VALUE);
            var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 2, 5));
            zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), Float.MAX_VALUE);
            check(helper, wither.isDeadOrDying() && zombie.isDeadOrDying(), "both killed");
            helper.runAfterDelay(3, () -> {
                check(helper, first.knows(EntityTypes.WITHER), "the Wither joined its killer's bank: " + first.book());
                check(helper, TecGameTests.earned(helper, player, TecTriggers.MOB_REGISTERED), "a kill registered: its killer earned On File");
                check(helper, !TecGameTests.earned(helper, stranger, TecTriggers.MOB_REGISTERED), "the stranger did not");
                check(helper, !theirs.knows(EntityTypes.WITHER), "not a stranger's: " + theirs.book());
                check(helper, !first.knows(EntityTypes.ZOMBIE), "a zombie killed joins no book");
                check(helper, !second.bank().knows(EntityTypes.WITHER), "a bank without power waits");
                check(helper, first.switchTo(helper.getLevel(), id(EntityTypes.WITHER)) == Result.NOT_SPAWNABLE, "a boss goes on no spawner");
                second.receiver().energy().set(100_000);
                power(helper, second.bank());
                helper.runAfterDelay(3, () -> {
                    check(helper, second.bank().knows(EntityTypes.WITHER), "with power, its owner's kill came in");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A zombie clicked: both pig spawners the receiver reaches turn to zombies, 10,000 FE from the receiver; a pig already
     * out stays. At once a skeleton: refused, five seconds to wait; after them, done. A mob not in the book, one already on
     * every spawner (nothing paid) and too little power each refused. The switch is the bank's owner's quest book's,
     * not its switch by redstone.
     */
    static void switching(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 100_000, owner, true);
        MobDataBankBlockEntity bank = rig.bank();
        ServerLevel level = helper.getLevel();
        bank.registerForTest(EntityTypes.ZOMBIE);
        bank.registerForTest(EntityTypes.SKELETON);
        power(helper, bank);
        var pig = helper.spawn(EntityTypes.PIG, new BlockPos(3, 1, 3));
        long before = rig.receiver().energy().getAmountAsLong();
        check(helper, bank.switchTo(level, id(EntityTypes.CREEPER)) == Result.NOT_KNOWN, "a creeper is not in the book");
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.SPAWNER_SWITCHED), "a refused switch earns nothing");
        check(helper, bank.switchTo(level, id(EntityTypes.ZOMBIE)) == Result.SWITCHED, "switched to zombies");
        check(helper, TecGameTests.earned(helper, owner, TecTriggers.SPAWNER_SWITCHED)
                && !TecGameTests.earned(helper, owner, TecTriggers.BANK_REDSTONE), "the switch is its owner's, and no switch by redstone");
        for (SpawnerBlockEntity spawner : rig.spawners()) {
            check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, spawner)), "each spawner on zombies");
        }
        long paid = before - rig.receiver().energy().getAmountAsLong();
        check(helper, paid == MobDataBankBlockEntity.switchCost(), "a switch paid 10,000 FE: " + paid);
        check(helper, pig.isAlive(), "the pig already out stays");
        check(helper, id(EntityTypes.ZOMBIE).equals(bank.lastMob()), "it knows what its spawners are on");
        check(helper, bank.switchTo(level, id(EntityTypes.SKELETON)) == Result.COOLDOWN, "a second switch at once waits");
        helper.runAfterDelay(MobDataBankBlockEntity.COOLDOWN + 2, () -> {
            power(helper, bank);
            long now = rig.receiver().energy().getAmountAsLong();
            check(helper, bank.switchTo(level, id(EntityTypes.ZOMBIE)) == Result.ALREADY && rig.receiver().energy().getAmountAsLong() == now,
                    "zombies already: nothing paid");
            rig.receiver().energy().set(5_000);
            check(helper, bank.switchTo(level, id(EntityTypes.SKELETON)) == Result.NO_POWER_TO_SWITCH, "too little power for a switch");
            check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())), "still zombies");
            rig.receiver().energy().set(100_000);
            check(helper, bank.switchTo(level, id(EntityTypes.SKELETON)) == Result.SWITCHED, "after five seconds, skeletons");
            check(helper, id(EntityTypes.SKELETON).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getLast())), "on skeletons");
            helper.succeed();
        });
    }

    /**
     * Full Archive, its owner's: with every one of the game's smithing templates but the last learnt, the last fed into
     * its slot meets the advancement's "templates" alone - not yet the whole; the last banner pattern and the last disc
     * fed in meet "patterns" and "discs", and with all three it is earned.
     */
    static void fullArchive(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        MobDataBankBlockEntity bank = rig(helper, new BlockPos(3, 1, 3), 100_000, owner, false).bank();
        power(helper, bank);
        Map<Collected.Kind, Item> last = new java.util.EnumMap<>(Collected.Kind.class);
        for (Collected.Kind kind : Collected.Kind.values()) {
            List<Item> vanilla = kind.all(helper.getLevel().recipeAccess()).stream()
                    .filter(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(Identifier.DEFAULT_NAMESPACE)).toList();
            check(helper, vanilla.size() > 1, "the game's own " + kind.key() + ": " + vanilla.size());
            vanilla.subList(0, vanilla.size() - 1).forEach(item -> bank.collectForTest(kind, item));
            last.put(kind, vanilla.getLast());
        }
        var archive = helper.getLevel().getServer().getAdvancements().get(dev.nooktech.NookTech.id(TecTriggers.FULL_ARCHIVE));
        check(helper, archive != null, "no advancement " + TecTriggers.FULL_ARCHIVE);
        java.util.function.Predicate<String> met = part -> owner.getAdvancements().getOrStartProgress(archive).getCriterion(part).isDone();
        check(helper, !met.test("templates") && !met.test("patterns") && !met.test("discs"), "all but one of each: no part met");
        bank.collecting().setItem(Collected.Kind.TEMPLATES.ordinal(), new ItemStack(last.get(Collected.Kind.TEMPLATES)));
        helper.runAfterDelay(3, () -> {
            check(helper, bank.has(Collected.Kind.TEMPLATES, last.get(Collected.Kind.TEMPLATES)), "the last template learnt");
            check(helper, met.test("templates") && !met.test("patterns") && !met.test("discs"), "every template: that part met, the others not");
            check(helper, !TecGameTests.earned(helper, owner, TecTriggers.FULL_ARCHIVE), "one part is not the whole archive");
            bank.collecting().setItem(Collected.Kind.PATTERNS.ordinal(), new ItemStack(last.get(Collected.Kind.PATTERNS)));
            bank.collecting().setItem(Collected.Kind.DISCS.ordinal(), new ItemStack(last.get(Collected.Kind.DISCS)));
            helper.runAfterDelay(3, () -> {
                check(helper, met.test("patterns") && met.test("discs"), "every pattern and every disc: those parts met");
                check(helper, TecGameTests.earned(helper, owner, TecTriggers.FULL_ARCHIVE), "all three: Full Archive earned");
                helper.succeed();
            });
        });
    }

    /**
     * Strength 15 mapped to zombies, 0 to skeletons: a redstone block beside the bank turns its spawners to zombies; taken
     * away, 0 picks skeletons - after the five seconds since the last switch. A boss is mapped to nothing; a strength is
     * cleared. A switch by its map is the bank's owner's quest book's switch by redstone.
     */
    static void redstone(GameTestHelper helper) {
        ServerPlayer owner = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 400_000, owner, true);
        MobDataBankBlockEntity bank = rig.bank();
        ServerLevel level = helper.getLevel();
        bank.registerForTest(EntityTypes.ZOMBIE);
        bank.registerForTest(EntityTypes.SKELETON);
        bank.registerForTest(EntityTypes.WITHER);
        check(helper, bank.map(level, 3, id(EntityTypes.WITHER)) == Result.NOT_SPAWNABLE && bank.mapped(3) == null, "no boss on the map");
        check(helper, bank.map(level, 4, id(EntityTypes.CREEPER)) == Result.NOT_KNOWN, "nor a mob not in the book");
        bank.map(level, 15, id(EntityTypes.ZOMBIE));
        bank.map(level, 0, id(EntityTypes.SKELETON));
        bank.map(level, 9, id(EntityTypes.ZOMBIE));
        bank.map(level, 9, null);
        check(helper, bank.mapped(9) == null && id(EntityTypes.ZOMBIE).equals(bank.mapped(15)), "a strength cleared, another set");
        check(helper, !TecGameTests.earned(helper, owner, TecTriggers.BANK_REDSTONE), "a map set switches nothing yet");
        power(helper, bank);
        BlockPos beside = new BlockPos(6, 1, 4);
        helper.runAfterDelay(MobDataBankBlockEntity.COOLDOWN + 2, () -> {
            // its first read was 0: skeletons, already switched to
            check(helper, id(EntityTypes.SKELETON).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())),
                    "strength 0 picked skeletons: " + MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst()));
            check(helper, TecGameTests.earned(helper, owner, TecTriggers.BANK_REDSTONE) && TecGameTests.earned(helper, owner, TecTriggers.SPAWNER_SWITCHED),
                    "switched by its map: its owner's switch by redstone, and a switch");
            helper.setBlock(beside, Blocks.REDSTONE_BLOCK);
            helper.runAfterDelay(3, () -> {
                check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())),
                        "strength 15 picked zombies");
                helper.setBlock(beside, Blocks.AIR);
                helper.runAfterDelay(20, () -> {
                    check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())),
                            "back to 0 within five seconds: still zombies, waiting");
                    helper.runAfterDelay(MobDataBankBlockEntity.COOLDOWN, () -> {
                        check(helper, id(EntityTypes.SKELETON).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())),
                                "after the cooldown, skeletons");
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A bank with no power: twenty ticks short of ten hours it keeps its book; at ten hours it loses all, the Wither too.
     * Across an unload: saved ten hours and more since it had power, loaded again beside a receiver with power, it has
     * lost all on its first period - the gap is reckoned before it draws.
     */
    static void lose(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(new BlockPos(1, 1, 1), MobDataBankBlockEntity.class);
        bank.registerForTest(EntityTypes.ZOMBIE);
        bank.registerForTest(EntityTypes.WITHER);
        long now = level.getGameTime();
        bank.setLastPoweredForTest(now - MobDataBankBlockEntity.DATA_LIFE + 20);
        bank.period(level, now);
        check(helper, bank.knows(EntityTypes.ZOMBIE) && bank.dataLeft(now) == 20, "twenty ticks short: kept, " + bank.dataLeft(now) + " left");
        bank.period(level, now + 20);
        check(helper, bank.book().isEmpty(), "at ten hours: all lost, the Wither too");
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, null, false);
        rig.bank().registerForTest(EntityTypes.ZOMBIE);
        rig.bank().setLastPoweredForTest(now - MobDataBankBlockEntity.DATA_LIFE - 5);
        MobDataBankBlockEntity loaded = SaveTests.reload(helper, new BlockPos(4, 1, 3), MobDataBankBlockEntity.class);
        check(helper, loaded.knows(EntityTypes.ZOMBIE), "saved and loaded, it still has its book until it ticks");
        helper.runAfterDelay(MobDataBankBlockEntity.PERIOD + 2, () -> {
            check(helper, loaded.book().isEmpty(), "the unloaded hours counted: lost on its first period, " + loaded.book());
            check(helper, loaded.powered(), "and it has power again after");
            helper.succeed();
        });
    }

    /**
     * A comparator reads 15 from a bank with power; without, the hours its data has left, rounded up - 10 as the power
     * goes, 7 with six and a half left, 1 in its last ticks - and 0 with nothing to keep (the user, 2026-11-25).
     */
    static void comparator(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = level.getGameTime();
        long hour = MobDataBankBlockEntity.DATA_LIFE / 10;
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(at, MobDataBankBlockEntity.class);
        java.util.function.IntSupplier read = () -> helper.getBlockState(at).getAnalogOutputSignal(level, helper.absolutePos(at), net.minecraft.core.Direction.NORTH);
        check(helper, helper.getBlockState(at).hasAnalogOutputSignal(), "a comparator reads it");
        bank.setLastPoweredForTest(now);
        bank.period(level, now);
        check(helper, read.getAsInt() == 0, "empty and without power: nothing to keep, 0: " + read.getAsInt());
        bank.registerForTest(EntityTypes.ZOMBIE);
        check(helper, read.getAsInt() == 10, "its power just gone: 10: " + read.getAsInt());
        bank.setLastPoweredForTest(now - hour * 7 / 2);
        check(helper, read.getAsInt() == 7, "six and a half hours left: 7: " + read.getAsInt());
        bank.setLastPoweredForTest(now - MobDataBankBlockEntity.DATA_LIFE + 20);
        check(helper, read.getAsInt() == 1, "its last ticks: 1: " + read.getAsInt());
        bank.period(level, now + 20);
        check(helper, read.getAsInt() == 0, "all lost: 0: " + read.getAsInt());
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, null, false);
        rig.bank().registerForTest(EntityTypes.ZOMBIE);
        rig.bank().period(level, now);
        int powered = level.getBlockState(rig.bank().getBlockPos()).getAnalogOutputSignal(level, rig.bank().getBlockPos(), net.minecraft.core.Direction.NORTH);
        check(helper, rig.bank().powered() && powered == 15, "with power: 15: " + powered);
        helper.succeed();
    }

    /**
     * Its chunk unloaded while it had power (the user, 2026-11-04: a server's owner away for a day must lose nothing):
     * saved powered, ten hours and more of game time going by unloaded, then loaded beside a receiver now empty, it keeps
     * its book, its ten hours starting only then.
     */
    static void unloadedPowered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, null, false);
        MobDataBankBlockEntity bank = rig.bank();
        bank.registerForTest(EntityTypes.ZOMBIE);
        power(helper, bank);
        check(helper, bank.powered(), "it has power before its chunk goes");
        long now = level.getGameTime();
        bank.setLastPoweredForTest(now - MobDataBankBlockEntity.DATA_LIFE - 5);
        rig.receiver().energy().set(0);
        MobDataBankBlockEntity loaded = SaveTests.reload(helper, new BlockPos(4, 1, 3), MobDataBankBlockEntity.class);
        check(helper, loaded.resumesPowered(), "saved with power, it says so");
        helper.runAfterDelay(MobDataBankBlockEntity.PERIOD + 2, () -> {
            long then = level.getGameTime();
            check(helper, loaded.knows(EntityTypes.ZOMBIE), "the unloaded hours did not count: its book kept");
            check(helper, !loaded.powered() && loaded.dataLeft(then) > MobDataBankBlockEntity.DATA_LIFE - 40,
                    "no power now: its ten hours start from its load, " + loaded.dataLeft(then) + " left");
            helper.succeed();
        });
    }

    /**
     * Its power gone only moments before its chunk went - the chunk its generators stand in goes first, and an Enchanter's
     * store lasts it ten seconds - it is saved as one with power, and ten hours elsewhere take nothing (the review of
     * 2026-12-14). Without power longer than that, it is not.
     */
    static void unloadedJustAfter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, null, false);
        MobDataBankBlockEntity bank = rig.bank();
        bank.registerForTest(EntityTypes.ZOMBIE);
        power(helper, bank);
        rig.receiver().energy().set(0);
        power(helper, bank);
        check(helper, !bank.powered(), "its power's source went first");
        long now = level.getGameTime();
        bank.setLastPoweredForTest(now - 6_001);
        MobDataBankBlockEntity long_ago = SaveTests.reload(helper, new BlockPos(4, 1, 3), MobDataBankBlockEntity.class);
        check(helper, !long_ago.resumesPowered(), "over five minutes without it: saved as without it");
        long_ago.setLastPoweredForTest(now - 400);
        check(helper, SaveTests.reload(helper, new BlockPos(4, 1, 3), MobDataBankBlockEntity.class).resumesPowered(),
                "twenty seconds without it: saved as with it");
        helper.succeed();
    }

    /** Beside a receiver with power: 100 FE a tick taken from it, the reels turning; with none, they stop. */
    static void drawsPower(GameTestHelper helper) {
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 10_000, null, false);
        helper.runAfterDelay(25, () -> {
            long left = rig.receiver().energy().getAmountAsLong();
            check(helper, rig.bank().powered(), "powered from the receiver");
            check(helper, left <= 10_000 - 2 * MobDataBankBlockEntity.PERIOD * MobDataBankBlockEntity.standingCost()
                    && left >= 10_000 - 3 * MobDataBankBlockEntity.PERIOD * MobDataBankBlockEntity.standingCost(),
                    "two or three periods of 100 FE/t taken in 25 ticks: " + left + " left");
            check(helper, helper.getBlockState(new BlockPos(4, 1, 3)).getValue(MachineBlockEntity.RUNNING), "its reels turn");
            rig.receiver().energy().set(0);
            helper.runAfterDelay(MobDataBankBlockEntity.PERIOD + 1, () -> {
                check(helper, !rig.bank().powered() && !helper.getBlockState(new BlockPos(4, 1, 3)).getValue(MachineBlockEntity.RUNNING),
                        "no power: stopped");
                helper.succeed();
            });
        });
    }

    /**
     * The page's server half on a controller with a bank by its receiver: its slot is the bank's own (an egg shift-clicked
     * in registers), it takes no Wither's egg; its numbers say a bank is there with power; a click switches the spawners
     * (only from the player's open screen, never a spectator's); a button clears a strength; the book sent holds what the
     * bank holds. With the bank gone, the numbers say so, and an egg left in the slot goes back to the player at closing.
     */
    static void page(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 200_000, player, true);
        ServerLevel level = helper.getLevel();
        BlockPos controllerAt = helper.absolutePos(new BlockPos(4, 2, 4));
        player.setPos(controllerAt.getX() + 0.5, controllerAt.getY(), controllerAt.getZ() - 1.5);
        power(helper, rig.bank());
        SpawnerControllerMenu menu = (SpawnerControllerMenu) rig.controller().createMenu(7, player.getInventory(), player);
        player.containerMenu = menu;
        int index = SpawnerControllerExtensions.all().stream().map(SpawnerControllerExtensions.Extension::id).toList().indexOf(DataBankExtension.ID);
        check(helper, index >= 0, "the page's extension is registered");
        int slot = 0;
        for (int i = 0; i < index; i++) {
            slot += SpawnerControllerExtensions.all().get(i).slotCount();
        }
        check(helper, menu.extensionData(DataBankExtension.ID).get(DataBankExtension.PRESENT) == 1
                && menu.extensionData(DataBankExtension.ID).get(DataBankExtension.POWERED) == 1, "a bank there, with power");
        int hotbar = menu.slots.size() - 9;
        player.getInventory().setItem(0, new ItemStack(Items.WITHER_SPAWN_EGG));
        menu.quickMoveStack(player, hotbar);
        check(helper, player.getInventory().getItem(0).is(Items.WITHER_SPAWN_EGG) && rig.bank().eggs().isEmpty(), "no Wither's egg goes in");
        player.getInventory().setItem(0, new ItemStack(Items.ZOMBIE_SPAWN_EGG));
        menu.quickMoveStack(player, hotbar);
        check(helper, rig.bank().eggs().getItem(0).is(Items.ZOMBIE_SPAWN_EGG) && menu.slots.get(slot).getItem().is(Items.ZOMBIE_SPAWN_EGG),
                "the zombie's egg went into the bank's own slot");
        int finalSlot = slot;
        helper.runAfterDelay(2, () -> {
            check(helper, rig.bank().knows(EntityTypes.ZOMBIE), "registered from the page");
            check(helper, DataBankNetwork.act(player, new DataBankNetwork.Action(menu.containerId + 1, DataBankNetwork.Action.SWITCH,
                    id(EntityTypes.ZOMBIE), 0)) == null, "another screen's id does nothing");
            check(helper, DataBankNetwork.act(player, new DataBankNetwork.Action(menu.containerId, DataBankNetwork.Action.SWITCH,
                    id(EntityTypes.ZOMBIE), 0)) == Result.SWITCHED, "a click switches");
            check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())), "the spawners on zombies");
            check(helper, menu.extensionData(DataBankExtension.ID).get(DataBankExtension.COOLDOWN) > 0, "its cooldown shown");
            DataBankNetwork.act(player, new DataBankNetwork.Action(menu.containerId, DataBankNetwork.Action.MAP, id(EntityTypes.ZOMBIE), 5));
            check(helper, id(EntityTypes.ZOMBIE).equals(rig.bank().mapped(5)), "strength 5 mapped from the page");
            DataBankNetwork.Book book = DataBankNetwork.book(menu.containerId, rig.controller());
            check(helper, book.present() && book.book().contains(id(EntityTypes.ZOMBIE)) && book.map().get(5).equals(id(EntityTypes.ZOMBIE).toString()),
                    "the book sent holds its book and map: " + book);
            menu.clickMenuButton(player, SpawnerControllerExtensions.FIRST_BUTTON + index * SpawnerControllerExtensions.BUTTONS
                    + DataBankExtension.CLEAR_MAP + 5);
            check(helper, rig.bank().mapped(5) == null, "its button cleared strength 5");
            @SuppressWarnings("removal")
            ServerPlayer watching = (ServerPlayer) helper.makeMockServerPlayer(GameType.SPECTATOR);
            watching.setPos(player.getX(), player.getY(), player.getZ());
            watching.containerMenu = menu;
            check(helper, DataBankNetwork.act(watching, new DataBankNetwork.Action(menu.containerId, DataBankNetwork.Action.MAP,
                    id(EntityTypes.ZOMBIE), 6)) == null && rig.bank().mapped(6) == null, "a spectator's click does nothing");
            // a zombie's egg (a mob it knows: it stays) in the slot, then the bank broken
            player.getInventory().clearContent();
            menu.slots.get(finalSlot).set(new ItemStack(Items.ZOMBIE_SPAWN_EGG));
            check(helper, rig.bank().eggs().getItem(0).is(Items.ZOMBIE_SPAWN_EGG), "the egg is in the bank");
            check(helper, menu.stillValid(player), "the screen stays open while its bank stands");
            helper.setBlock(new BlockPos(5, 1, 4), Blocks.AIR);
            check(helper, menu.extensionData(DataBankExtension.ID).get(DataBankExtension.PRESENT) == 0, "the bank gone: the page says so");
            check(helper, !DataBankNetwork.book(menu.containerId, rig.controller()).present(), "and the book sent says none");
            check(helper, !menu.stillValid(player), "the bank it opened with gone: the screen closes");
            player.closeContainer();
            check(helper, droppedItems(helper, Items.ZOMBIE_SPAWN_EGG) == 1 && TecGameTests.countIn(player.getInventory(), Items.ZOMBIE_SPAWN_EGG) == 0,
                    "exactly one egg dropped, none handed back as well: " + droppedItems(helper, Items.ZOMBIE_SPAWN_EGG));
            helper.succeed();
        });
    }

    /**
     * Without its standing power its page does not open (the user, 2026-11-03): the numbers say it has none, an egg
     * shift-clicked stays in the player's inventory (its slot takes nothing), a strength picked on the map is refused as
     * no power and a strength's clear button leaves the map as it was.
     */
    static void unpowered(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 0, player, false);
        BlockPos controllerAt = helper.absolutePos(new BlockPos(4, 2, 4));
        player.setPos(controllerAt.getX() + 0.5, controllerAt.getY(), controllerAt.getZ() - 1.5);
        rig.bank().registerForTest(EntityTypes.ZOMBIE);
        rig.bank().map(helper.getLevel(), 3, id(EntityTypes.ZOMBIE));
        power(helper, rig.bank());
        check(helper, !rig.bank().powered(), "no power in the receiver: the bank has none");
        SpawnerControllerMenu menu = (SpawnerControllerMenu) rig.controller().createMenu(8, player.getInventory(), player);
        player.containerMenu = menu;
        int index = SpawnerControllerExtensions.all().stream().map(SpawnerControllerExtensions.Extension::id).toList().indexOf(DataBankExtension.ID);
        check(helper, menu.extensionData(DataBankExtension.ID).get(DataBankExtension.PRESENT) == 1
                && menu.extensionData(DataBankExtension.ID).get(DataBankExtension.POWERED) == 0, "a bank there, without power");
        player.getInventory().setItem(0, new ItemStack(Items.PIG_SPAWN_EGG));
        menu.quickMoveStack(player, menu.slots.size() - 9);
        check(helper, player.getInventory().getItem(0).is(Items.PIG_SPAWN_EGG) && rig.bank().eggs().isEmpty(), "no egg goes in");
        // the client's slot stands on a container that takes anything: the client half's word that the bank is dark closes
        // it there too, so a shift-click or a click moves no egg in that the server would put back (a flicker)
        SpawnerControllerExtensions.Extension extension = SpawnerControllerExtensions.all().get(index);
        ItemStack egg = new ItemStack(Items.PIG_SPAWN_EGG);
        check(helper, extension.mayPlace(0, egg), "a registering egg may go in where nothing says the bank is dark");
        java.util.function.BooleanSupplier before = DataBankExtension.clientDark();
        DataBankExtension.clientDark(() -> true);
        try {
            check(helper, !extension.mayPlace(0, egg), "none while the client half says the bank has no power");
        } finally {
            DataBankExtension.clientDark(before);
        }
        check(helper, DataBankNetwork.act(player, new DataBankNetwork.Action(menu.containerId, DataBankNetwork.Action.MAP,
                id(EntityTypes.ZOMBIE), 5)) == Result.NO_POWER && rig.bank().mapped(5) == null, "the map is not changed: no power");
        menu.clickMenuButton(player, SpawnerControllerExtensions.FIRST_BUTTON + index * SpawnerControllerExtensions.BUTTONS
                + DataBankExtension.CLEAR_MAP + 3);
        check(helper, id(EntityTypes.ZOMBIE).equals(rig.bank().mapped(3)), "nor cleared by its button");
        player.closeContainer();
        helper.succeed();
    }

    /**
     * An egg already in the bank when its power goes (0.3.0's check: it showed over the page's cover): the page's slot reads
     * empty and gives nothing - neither a shift-click nor a set takes it, closing the screen hands nothing back - while the
     * bank keeps it; with the power back it registers.
     */
    static void eggKept(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 0, player, false);
        BlockPos controllerAt = helper.absolutePos(new BlockPos(4, 2, 4));
        player.setPos(controllerAt.getX() + 0.5, controllerAt.getY(), controllerAt.getZ() - 1.5);
        MobDataBankBlockEntity bank = rig.bank();
        bank.eggs().setItem(0, new ItemStack(Items.PIG_SPAWN_EGG));
        power(helper, bank);
        check(helper, !bank.powered(), "no power in the receiver: the bank has none");
        SpawnerControllerMenu menu = (SpawnerControllerMenu) rig.controller().createMenu(9, player.getInventory(), player);
        player.containerMenu = menu;
        int index = SpawnerControllerExtensions.all().stream().map(SpawnerControllerExtensions.Extension::id).toList().indexOf(DataBankExtension.ID);
        int slot = 0;
        for (int i = 0; i < index; i++) {
            slot += SpawnerControllerExtensions.all().get(i).slotCount();
        }
        check(helper, menu.slots.get(slot).getItem().isEmpty() && !menu.slots.get(slot).hasItem(), "the page's slot reads empty");
        player.getInventory().clearContent();
        menu.quickMoveStack(player, slot);
        check(helper, TecGameTests.countIn(player.getInventory(), Items.PIG_SPAWN_EGG) == 0, "a shift-click takes nothing out");
        menu.slots.get(slot).set(ItemStack.EMPTY);
        check(helper, bank.eggs().getItem(0).is(Items.PIG_SPAWN_EGG), "the bank still keeps its egg: " + bank.eggs().getItem(0));
        player.closeContainer();
        check(helper, TecGameTests.countIn(player.getInventory(), Items.PIG_SPAWN_EGG) == 0 && bank.eggs().getItem(0).is(Items.PIG_SPAWN_EGG),
                "closing hands nothing back: the egg stays in the bank");
        rig.receiver().energy().set(100_000);
        power(helper, bank);
        helper.runAfterDelay(3, () -> {
            check(helper, bank.knows(EntityTypes.PIG) && bank.eggs().getItem(0).isEmpty(), "the power back, the egg registered");
            helper.succeed();
        });
    }

    /**
     * The page's grid scrolling (client/databank/DataBankPage, its sums in GridScroll): 88 pages eleven a row are eight
     * rows, three shown, so it scrolls five; the wheel moves a row a notch and stops at either end; the scroll mark's knob
     * is as tall as the share shown and runs the track's length; dragged to the top, the middle and the foot it scrolls to
     * the first, middle and last rows, and a click in a scrolled row is the page that row shows.
     */
    static void scrolling(GameTestHelper helper) {
        int track = 3 * 13 - 1;
        check(helper, GridScroll.rows(88, 11) == 8 && GridScroll.rows(89, 11) == 9 && GridScroll.rows(0, 11) == 0, "rows of a list");
        int max = GridScroll.max(88, 11, 3);
        check(helper, max == 5 && GridScroll.max(30, 11, 3) == 0, "88 scroll five rows, 30 none: " + max);
        check(helper, GridScroll.wheel(0, -1.0, max) == 1 && GridScroll.wheel(1, 1.0, max) == 0, "a notch down, a notch up");
        check(helper, GridScroll.wheel(0, 1.0, max) == 0 && GridScroll.wheel(max, -1.0, max) == max, "stops at either end");
        check(helper, GridScroll.wheel(3, -2.5, max) == 4 && GridScroll.clamp(9, max) == max && GridScroll.clamp(-2, max) == 0, "a row a notch, kept in");
        int knob = GridScroll.knob(track, 3, 8);
        check(helper, knob == track * 3 / 8 && GridScroll.knob(track, 3, 300) == GridScroll.MIN_KNOB && GridScroll.knob(track, 3, 2) == track,
                "the knob the share shown: " + knob);
        check(helper, GridScroll.knobTop(track, knob, 0, max) == 0 && GridScroll.knobTop(track, knob, max, max) == track - knob, "the knob runs the track");
        check(helper, GridScroll.fromKnob(0, track, knob, max) == 0 && GridScroll.fromKnob(track, track, knob, max) == max
                && GridScroll.fromKnob(track / 2.0, track, knob, max) == (max + 1) / 2 && GridScroll.fromKnob(-30, track, knob, max) == 0,
                "dragged to the top, middle and foot: the first, middle and last rows");
        for (int scroll = 0; scroll <= max; scroll++) {
            check(helper, GridScroll.fromKnob(GridScroll.knobTop(track, knob, scroll, max) + knob / 2.0, track, knob, max) == scroll,
                    "the knob where it is drawn stands for its own row: " + scroll);
        }
        // the page under a click in the grid's second row, scrolled two: (2 + 1) * 11 + column, as DataBankPage#at
        List<MobBook.Page> pages = MobBook.pages();
        int index = (GridScroll.clamp(2, GridScroll.max(pages.size(), 11, 3)) + 1) * 11 + 4;
        check(helper, pages.size() > 11 * 4 && index == 37, "a click in a scrolled row: page " + index + " of " + pages.size());
        helper.succeed();
    }

    /** How many of {@code item} lie dropped in the test's arena. */
    private static int droppedItems(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12)).stream()
                .filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /** The menu's index of the Data Bank page's slot: after the slots of the extensions registered before it. */
    private static int pageSlot() {
        int index = SpawnerControllerExtensions.all().stream().map(SpawnerControllerExtensions.Extension::id).toList().indexOf(DataBankExtension.ID);
        int slot = 0;
        for (int i = 0; i < index; i++) {
            slot += SpawnerControllerExtensions.all().get(i).slotCount();
        }
        return slot;
    }

    /**
     * A bank between two receivers, each with its controller: it is the first receiver's (west, sides in the game's
     * order), the one it draws on and switches; the second's controller has no bank - its page says none, sends no book
     * and its clicks do nothing (it showed the bank's page, and a switch there set and charged the first's spawners).
     */
    static void twoReceivers(GameTestHelper helper) {
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        Rig rig = rig(helper, new BlockPos(3, 1, 3), 100_000, player, false);
        helper.setBlock(new BlockPos(5, 1, 3), ModBlocks.SPAWNER_LINK_RECEIVER.get());
        helper.setBlock(new BlockPos(5, 2, 3), ModBlocks.SPAWNER_CONTROLLER.get());
        SpawnerLinkReceiverBlockEntity other = helper.getBlockEntity(new BlockPos(5, 1, 3), SpawnerLinkReceiverBlockEntity.class);
        SpawnerControllerBlockEntity otherController = helper.getBlockEntity(new BlockPos(5, 2, 3), SpawnerControllerBlockEntity.class);
        other.energy().set(100_000);
        rig.bank().registerForTest(EntityTypes.ZOMBIE);
        power(helper, rig.bank());
        check(helper, rig.bank().receiver() == rig.receiver(), "the bank is the first receiver's");
        check(helper, DataBankExtension.bank(rig.controller()) == rig.bank(), "the first receiver's controller works it");
        check(helper, DataBankExtension.bank(otherController) == null, "the second's has no bank");
        check(helper, !DataBankNetwork.book(1, otherController).present(), "nor is its book sent there");
        BlockPos at = helper.absolutePos(new BlockPos(5, 2, 3));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
        SpawnerControllerMenu menu = (SpawnerControllerMenu) otherController.createMenu(11, player.getInventory(), player);
        player.containerMenu = menu;
        check(helper, menu.extensionData(DataBankExtension.ID).get(DataBankExtension.PRESENT) == 0, "its page says no bank");
        check(helper, DataBankNetwork.act(player, new DataBankNetwork.Action(menu.containerId, DataBankNetwork.Action.MAP, id(EntityTypes.ZOMBIE), 4)) == null
                && rig.bank().mapped(4) == null, "a click there does nothing to the bank");
        player.closeContainer();
        helper.succeed();
    }

    /**
     * Its redstone picks zombies within five seconds of a switch to skeletons: the switch waits; saved and loaded meanwhile
     * it still waits (it was dropped: the strength was saved, the waiting mob not), and after the cooldown the spawners turn
     * to zombies. An old save without the key loads with nothing waiting.
     */
    static void pendingSaved(GameTestHelper helper) {
        Rig rig = rig(helper, new BlockPos(4, 1, 4), 400_000, null, true);
        MobDataBankBlockEntity bank = rig.bank();
        ServerLevel level = helper.getLevel();
        bank.registerForTest(EntityTypes.ZOMBIE);
        bank.registerForTest(EntityTypes.SKELETON);
        bank.map(level, 15, id(EntityTypes.ZOMBIE));
        power(helper, bank);
        helper.runAfterDelay(2, () -> {
            check(helper, bank.switchTo(level, id(EntityTypes.SKELETON)) == Result.SWITCHED, "switched to skeletons");
            helper.setBlock(new BlockPos(6, 1, 4), Blocks.REDSTONE_BLOCK);
            helper.runAfterDelay(3, () -> {
                check(helper, id(EntityTypes.ZOMBIE).equals(bank.pending()), "strength 15 picked zombies, waiting: " + bank.pending());
                check(helper, id(EntityTypes.SKELETON).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())), "still skeletons");
                MobDataBankBlockEntity loaded = SaveTests.reload(helper, new BlockPos(5, 1, 4), MobDataBankBlockEntity.class);
                check(helper, id(EntityTypes.ZOMBIE).equals(loaded.pending()), "saved and loaded, the switch still waits: " + loaded.pending());
                CompoundTag old = SaveTests.saved(helper, loaded);
                old.remove("pending_mob");
                MobDataBankBlockEntity fromOld = new MobDataBankBlockEntity(loaded.getBlockPos(), loaded.getBlockState());
                fromOld.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), old));
                check(helper, fromOld.pending() == null && fromOld.knows(EntityTypes.ZOMBIE), "an old save loads, nothing waiting");
                helper.runAfterDelay(MobDataBankBlockEntity.COOLDOWN + MobDataBankBlockEntity.PERIOD + 2, () -> {
                    check(helper, id(EntityTypes.ZOMBIE).equals(MobDataBankBlockEntity.spawnerMob(level, rig.spawners().getFirst())),
                            "after the cooldown, zombies");
                    check(helper, loaded.pending() == null, "nothing waits now");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A controller with no bank: an egg left in its page's slot comes back at closing; a bank set down meanwhile closes the
     * screen. A dead player's egg (their inventory already dropped) drops where they are, and so does that of a player who
     * has left (already saved).
     */
    static void holdingSlot(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), ModBlocks.SPAWNER_LINK_RECEIVER.get());
        helper.setBlock(new BlockPos(3, 2, 3), ModBlocks.SPAWNER_CONTROLLER.get());
        SpawnerControllerBlockEntity controller = helper.getBlockEntity(new BlockPos(3, 2, 3), SpawnerControllerBlockEntity.class);
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        int slot = pageSlot();
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
        SpawnerControllerMenu menu = (SpawnerControllerMenu) controller.createMenu(12, player.getInventory(), player);
        player.containerMenu = menu;
        check(helper, menu.stillValid(player), "no bank, and none when it opened: the screen stays open");
        menu.slots.get(slot).set(new ItemStack(Items.PIG_SPAWN_EGG));
        player.getInventory().clearContent();
        player.closeContainer();
        check(helper, TecGameTests.countIn(player.getInventory(), Items.PIG_SPAWN_EGG) == 1, "the egg left in the slot came back at closing");
        menu = (SpawnerControllerMenu) controller.createMenu(13, player.getInventory(), player);
        player.containerMenu = menu;
        helper.setBlock(new BlockPos(4, 1, 3), TecBlocks.MOB_DATA_BANK.get());
        check(helper, !menu.stillValid(player), "a bank where none was: the screen closes");
        player.closeContainer();
        helper.setBlock(new BlockPos(4, 1, 3), Blocks.AIR);
        ServerPlayer dead = TecGameTests.serverPlayer(helper);
        dead.setPos(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
        menu = (SpawnerControllerMenu) controller.createMenu(14, dead.getInventory(), dead);
        dead.containerMenu = menu;
        menu.slots.get(slot).set(new ItemStack(Items.COW_SPAWN_EGG));
        dead.getInventory().clearContent();
        dead.setHealth(0.0F);
        dead.closeContainer();
        check(helper, TecGameTests.countIn(dead.getInventory(), Items.COW_SPAWN_EGG) == 0 && droppedItems(helper, Items.COW_SPAWN_EGG) == 1,
                "a dead player's egg dropped: " + droppedItems(helper, Items.COW_SPAWN_EGG));
        ServerPlayer gone = TecGameTests.serverPlayer(helper);
        gone.setPos(at.getX() + 0.5, at.getY(), at.getZ() - 1.5);
        menu = (SpawnerControllerMenu) controller.createMenu(15, gone.getInventory(), gone);
        gone.containerMenu = menu;
        menu.slots.get(slot).set(new ItemStack(Items.SHEEP_SPAWN_EGG));
        gone.getInventory().clearContent();
        gone.disconnect();
        gone.closeContainer();
        check(helper, TecGameTests.countIn(gone.getInventory(), Items.SHEEP_SPAWN_EGG) == 0 && droppedItems(helper, Items.SHEEP_SPAWN_EGG) == 1,
                "a gone player's egg dropped: " + droppedItems(helper, Items.SHEEP_SPAWN_EGG));
        helper.succeed();
    }

    /** Its part switched off (a server's setting followed): the page is left out of the controller's screen. */
    static void hiddenWhenOff(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), ModBlocks.SPAWNER_LINK_RECEIVER.get());
        helper.setBlock(new BlockPos(3, 2, 3), ModBlocks.SPAWNER_CONTROLLER.get());
        SpawnerControllerBlockEntity controller = helper.getBlockEntity(new BlockPos(3, 2, 3), SpawnerControllerBlockEntity.class);
        DataBankExtension extension = new DataBankExtension();
        check(helper, extension.shown(controller), "with its part on, shown");
        TecGameTests.afterTest(helper, () -> TecStartupConfig.followServer(null));
        TecStartupConfig.followServer(Map.of(TecParts.MOB_DATA_BANK, false));
        boolean off = extension.shown(controller);
        TecStartupConfig.followServer(null);
        check(helper, !off, "its part off: left out");
        helper.succeed();
    }

    /**
     * A bank's item past its ten hours (an item has no power): its tooltip says its data is gone, and set down it is wiped
     * at its first period. One within them says the time left; one holding nothing says neither.
     */
    static void itemExpired(GameTestHelper helper) {
        long now = helper.getLevel().getGameTime();
        List<String> noMap = Collections.nCopies(MobDataBankBlockEntity.STRENGTHS, "");
        MobData stale = new MobData(List.of(id(EntityTypes.ZOMBIE)), noMap, now - MobDataBankBlockEntity.DATA_LIFE - 5, now, Optional.empty());
        MobData fresh = new MobData(List.of(id(EntityTypes.ZOMBIE)), noMap, now - 100, now, Optional.empty());
        check(helper, key(stale.lifeLine(now)).equals("gui.nooktech.mob_data_bank.item_lost"), "past ten hours, the data is gone: " + key(stale.lifeLine(now)));
        check(helper, key(fresh.lifeLine(now)).equals("gui.nooktech.mob_data_bank.item_left"), "within them, the time left: " + key(fresh.lifeLine(now)));
        check(helper, new MobData(List.of(), noMap, now, now, Optional.empty()).lifeLine(now) == null, "nothing held: no line");
        ItemStack stack = new ItemStack(TecBlocks.MOB_DATA_BANK.get());
        stack.set(TecComponents.MOB_DATA.get(), stale);
        helper.setBlock(new BlockPos(2, 1, 2), TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity placed = helper.getBlockEntity(new BlockPos(2, 1, 2), MobDataBankBlockEntity.class);
        placed.applyComponentsFromItemStack(stack);
        check(helper, placed.knows(EntityTypes.ZOMBIE), "set down, it holds the zombie until it ticks");
        helper.runAfterDelay(MobDataBankBlockEntity.PERIOD + 2, () -> {
            check(helper, placed.book().isEmpty(), "past its ten hours: wiped at its first period, " + placed.book());
            helper.succeed();
        });
    }

    private static String key(@Nullable Component line) {
        return line != null && line.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(line);
    }

    /** Broken, it keeps its book in its item, and set down again it is its own again. */
    static void item(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity bank = helper.getBlockEntity(new BlockPos(1, 1, 1), MobDataBankBlockEntity.class);
        bank.registerForTest(EntityTypes.ZOMBIE);
        bank.registerForTest(EntityTypes.WITHER);
        bank.map(helper.getLevel(), 2, id(EntityTypes.ZOMBIE));
        ItemStack stack = new ItemStack(TecBlocks.MOB_DATA_BANK.get());
        stack.applyComponents(bank.collectComponents());
        check(helper, stack.has(TecComponents.MOB_DATA.get()) && stack.get(TecComponents.MOB_DATA.get()).book().size() == 2, "its item holds its book");
        helper.setBlock(new BlockPos(3, 1, 1), TecBlocks.MOB_DATA_BANK.get());
        MobDataBankBlockEntity placed = helper.getBlockEntity(new BlockPos(3, 1, 1), MobDataBankBlockEntity.class);
        placed.applyComponentsFromItemStack(stack);
        check(helper, placed.knows(EntityTypes.ZOMBIE) && placed.knows(EntityTypes.WITHER) && id(EntityTypes.ZOMBIE).equals(placed.mapped(2)),
                "set down again, its book and map are its own");
        helper.succeed();
    }
}
