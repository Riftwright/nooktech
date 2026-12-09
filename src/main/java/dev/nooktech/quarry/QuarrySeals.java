package dev.nooktech.quarry;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.material.rule.BlockRule;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * The stone the quarries dig in each dimension, which they seal their rim with (the user, 2026-12-09: 「ネザーで使ったら
 * ネザーラックで埋める、エンドで使ったらエンドストーンで埋める」, then of other mods' dimensions, 「自動で読む案で、データパック指定
 * も入れて」):
 * <ol>
 * <li>a data pack's choice for the dimension's type ({@code data/<namespace>/data_maps/dimension_type/quarry_seals.json}:
 * {@code "block"}, and {@code "silk_touch"} for a quarry digging with Silk Touch, the block itself if left out);</li>
 * <li>else the dimension's own stone, its generator's default block (the Overworld's stone, the Nether's netherrack, the
 * End's end stone, and another mod's as it made it) - with Silk Touch the block itself, without it what a pickaxe breaks it
 * into (stone into cobblestone);</li>
 * <li>else, a world with no such block (a flat one, an empty one), cobblestone - stone with Silk Touch.</li>
 * </ol>
 * A block is taken only if it is a plain one: a whole solid block with nothing kept in it, that does not fall and can be
 * broken; a data pack's that is not is passed over for the next. The dimension's stone is the ground over a cave's mouth
 * too, beside {@link LargeQuarryBlockEntity#GROUND}'s terrain. Worked out once a dimension, again after a reload.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class QuarrySeals {
    /** A data pack's choice: the block a quarry seals with, and the one with Silk Touch (the same if left out). */
    public record Choice(Holder<Block> block, Optional<Holder<Block>> silkTouch) {
        public static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("block").forGetter(Choice::block),
                BuiltInRegistries.BLOCK.holderByNameCodec().optionalFieldOf("silk_touch").forGetter(Choice::silkTouch))
                .apply(i, Choice::new));
    }

    /** By dimension type, the server's only: the screen is told the block by its menu. */
    public static final DataMapType<DimensionType, Choice> MAP = DataMapType.builder(NookTech.id("quarry_seals"), Registries.DIMENSION_TYPE,
            Choice.CODEC).build();

    /** What a dimension comes to: its own stone (null for none), and the blocks sealed with, without and with Silk Touch. */
    record Resolved(@Nullable Block base, BlockState dug, BlockState silkTouch) {}

    private static final Map<ResourceKey<Level>, Resolved> RESOLVED = new HashMap<>();

    /** The stone a quarry digs in {@code level}, Silk Touch or not; cobblestone (stone) where it cannot be told (a client). */
    public static BlockState dugStone(@Nullable Level level, boolean silkTouch) {
        if (!(level instanceof ServerLevel server)) {
            return (silkTouch ? Blocks.STONE : Blocks.COBBLESTONE).defaultBlockState();
        }
        Resolved resolved = resolved(server);
        return silkTouch ? resolved.silkTouch() : resolved.dug();
    }

    /** Whether {@code state} is ground over a cave's mouth in {@code level}: natural terrain, or the dimension's own stone. */
    public static boolean ground(Level level, BlockState state) {
        return ground(state, level instanceof ServerLevel server ? resolved(server).base() : null);
    }

    /** Whether {@code state} is ground in a dimension of stone {@code base} (null for none). Public for GameTests. */
    public static boolean ground(BlockState state, @Nullable Block base) {
        return state.is(LargeQuarryBlockEntity.GROUND) || base != null && state.is(base);
    }

    private static Resolved resolved(ServerLevel level) {
        Resolved resolved = RESOLVED.get(level.dimension());
        if (resolved == null) {
            resolved = resolve(level, level.dimensionTypeRegistration().getData(MAP));
            RESOLVED.put(level.dimension(), resolved);
        }
        return resolved;
    }

    /** What {@code level} comes to with {@code choice} as a data pack's choice for it (or none). Public for GameTests. */
    public static BlockState[] resolveForTest(ServerLevel level, @Nullable Choice choice) {
        Resolved resolved = resolve(level, choice);
        return new BlockState[] {resolved.dug(), resolved.silkTouch()};
    }

    private static Resolved resolve(ServerLevel level, @Nullable Choice choice) {
        BlockState base = baseStone(level);
        Block baseBlock = base != null ? base.getBlock() : null;
        if (choice != null) {
            BlockState dug = choice.block().value().defaultBlockState();
            BlockState silk = choice.silkTouch().map(block -> block.value().defaultBlockState()).orElse(dug);
            if (plain(level, dug) && plain(level, silk)) {
                return new Resolved(baseBlock, dug, silk);
            }
            NookTech.LOGGER.warn("quarry_seals for {} names a block a quarry cannot seal with ({}, {}): its own stone is used",
                    level.dimension().identifier(), dug, silk);
        }
        if (base != null) {
            return new Resolved(baseBlock, dugForm(level, base), base);
        }
        return new Resolved(null, Blocks.COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
    }

    /** The stone {@code level} is made of: its generator's default block, if a plain one; null for none (a flat world). */
    private static @Nullable BlockState baseStone(ServerLevel level) {
        if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise) {
            BlockState base = baseStone(noise.generatorSettings().value());
            return base != null && plain(level, base) ? base : null;
        }
        return null;
    }

    /**
     * The stone a world made by {@code settings} is of: what its material rule ends on whatever else holds - the
     * Overworld's stone, the Nether's netherrack, the End's end stone (26.3 named it as its default block). Public for
     * GameTests.
     */
    public static @Nullable BlockState baseStone(NoiseGeneratorSettings settings) {
        return lastBlock(settings.materialRule().value(), 0);
    }

    /** The block {@code rule} comes to when nothing before it applies: a block's own, a sequence's last; null for none. */
    private static @Nullable BlockState lastBlock(MaterialRule rule, int depth) {
        if (depth > 32) {
            return null;
        }
        return switch (rule) {
            case BlockRule block -> block.resultState();
            case SequenceRule sequence -> sequence.sequence().isEmpty() ? null : lastBlock(sequence.sequence().getLast(), depth + 1);
            case MaterialRule.HolderHolder named -> lastBlock(named.holder().value(), depth + 1);
            default -> null;
        };
    }

    /**
     * What a netherite pickaxe without Silk Touch breaks {@code base} into, if one plain block of it; else {@code base}.
     * Public for GameTests.
     */
    public static BlockState dugForm(ServerLevel level, BlockState base) {
        List<ItemStack> drops = Block.getDrops(base, level, BlockPos.ZERO, null, null, new ItemStack(Items.NETHERITE_PICKAXE));
        if (drops.size() == 1 && drops.getFirst().getItem() instanceof BlockItem item) {
            BlockState dug = item.getBlock().defaultBlockState();
            if (plain(level, dug)) {
                return dug;
            }
        }
        return base;
    }

    /** Whether {@code state} is a block a quarry can seal with: whole and solid, nothing kept in it, not falling, breakable. */
    static boolean plain(Level level, BlockState state) {
        return !state.isAir() && !state.hasBlockEntity() && state.getFluidState().isEmpty() && !(state.getBlock() instanceof FallingBlock)
                && state.getDestroySpeed(level, BlockPos.ZERO) >= 0 && state.isCollisionShapeFullBlock(level, BlockPos.ZERO);
    }

    @SubscribeEvent
    static void register(RegisterDataMapTypesEvent event) {
        event.register(MAP);
    }

    @SubscribeEvent
    static void updated(DataMapsUpdatedEvent event) {
        if (event.getRegistryKey() == Registries.DIMENSION_TYPE) {
            RESOLVED.clear();
        }
    }

    @SubscribeEvent
    static void starting(ServerStartingEvent event) {
        RESOLVED.clear();
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        RESOLVED.clear();
    }

    private QuarrySeals() {}
}
