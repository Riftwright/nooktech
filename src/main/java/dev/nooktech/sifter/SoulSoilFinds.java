package dev.nooktech.sifter;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import dev.nooktech.databank.Collected;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What sifting soul soil turns up once in a long while (the user, 2026-11-23: 「ソウルソイルふるった時に、すべての壺のかけら
 * レコード ヤギの角笛 旗の模様 鍛冶型 が低確率で出るようにして。ネザライトの鍛冶型とかも含めて全部ね。他のmodのものは
 * 対応しなくて良い。これらの出てくる確率は全部足して0.05％未満になるようにして」): one of the game's own things to
 * collect - every pottery sherd, music disc, goat horn, banner pattern and smithing template, the netherite upgrade among
 * them - each as likely as the next, the lot of them together at {@code chance} a block, under 0.05 %
 * ({@link #MOST}). Soul soil is a thing of the dead: what they kept comes up with it.
 * <p>
 * A global loot modifier on Nookworks' sifting tables for soul soil ({@code data/nooktech/loot_modifiers/
 * soul_soil_finds.json}: its condition names the two tables, coarse and fine; its {@code chance} is a pack's to lower),
 * so the Sifter, the Electric Sifter and sifting by hand all find them, and Nookworks alone does not. Only the game's
 * own ({@code minecraft:}) are found; another mod's sherds and discs are left to that mod.
 */
public final class SoulSoilFinds extends LootModifier {
    /** The chance of a find a block is kept under this: 0.05 %. */
    public static final double MOST = 0.0005;

    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, NookTech.MODID);

    public static final MapCodec<SoulSoilFinds> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(Codec.doubleRange(0.0, 1.0).fieldOf("chance").forGetter(SoulSoilFinds::chance))
            .apply(i, SoulSoilFinds::new));

    public static final Supplier<MapCodec<SoulSoilFinds>> TYPE = SERIALIZERS.register("soul_soil_finds", () -> CODEC);

    /** The modifier's own file, as the game loads it. */
    public static final Identifier ID = NookTech.id("soul_soil_finds");

    private final double chance;

    public SoulSoilFinds(Optional<Holder<LootItemCondition>> condition, int priority, double chance) {
        super(condition, priority);
        this.chance = chance;
    }

    /** The chance of one find a block, all kinds together. */
    public double chance() {
        return this.chance;
    }

    /** This modifier, on the same tables, at another chance (for tests). */
    public SoulSoilFinds withChance(double chance) {
        return new SoulSoilFinds(this.condition, this.priority, chance);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ItemStack found = find(context.getLevel(), context.getRandom(), this.chance);
        if (!found.isEmpty()) {
            generatedLoot.add(found);
        }
        return generatedLoot;
    }

    /** One roll: with {@code chance}, one of {@link #all} picked evenly; else nothing. The list is made only for a find. */
    public static ItemStack find(ServerLevel level, RandomSource random, double chance) {
        if (random.nextDouble() >= chance) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> all = all(level);
        return all.isEmpty() ? ItemStack.EMPTY : all.get(random.nextInt(all.size())).copy();
    }

    /**
     * Everything there is to find: the game's own smithing templates, banner patterns and music discs (as the Data Bank
     * knows its collections: {@link Collected.Kind}), its pottery sherds (the decorated pot's tag), and a goat horn of
     * each of its calls.
     */
    public static List<ItemStack> all(ServerLevel level) {
        List<ItemStack> all = new ArrayList<>();
        for (Collected.Kind kind : Collected.Kind.values()) {
            for (Item item : kind.all(level.recipeAccess())) {
                if (vanilla(BuiltInRegistries.ITEM.getKey(item))) {
                    all.add(new ItemStack(item));
                }
            }
        }
        for (Holder<Item> sherd : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.DECORATED_POT_SHERDS)) {
            if (vanilla(BuiltInRegistries.ITEM.getKey(sherd.value()))) {
                all.add(new ItemStack(sherd.value()));
            }
        }
        level.registryAccess().lookupOrThrow(Registries.INSTRUMENT).listElements()
                .filter(call -> vanilla(call.key().identifier()))
                .forEach(call -> all.add(InstrumentItem.create(Items.GOAT_HORN, call)));
        return all;
    }

    private static boolean vanilla(Identifier id) {
        return id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
