package dev.nooktech.tool;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecItems;
import dev.nookworks.NookworksConfig;
import dev.nookworks.compat.FeatureGate;
import dev.nookworks.feature.Earthmover;
import dev.nookworks.feature.ExtraBreaks;
import dev.nookworks.feature.HammerMining;
import dev.nookworks.feature.Permission;
import dev.nookworks.item.Hammers;
import dev.nookworks.item.VelariumGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * The Heavy Hammer (ヘビーハンマー; the user, 2026-11-05: 「重い素材で強いハンマーを作る方向で」, 「7×7×3くらいの範囲を一発で掘れ
 * たらいいな」): a Tempered Velarium Block for its head over a Weighted Core, on Nookworks' Reinforced Rod. It digs the 7x7 face
 * round the block broken and the two layers behind it, as Nookworks' hammers dig their 3x3 - only what it mines properly,
 * nothing with a block entity, nothing much harder than the block hit, nothing Nookworks spares - each block broken by the
 * player's hand through Nookworks' own area breaking (drops, enchantments, wear, protection mods; known to its vein mining
 * and felling as extra breaks), on Nookworks' hammer setting (always, or only sneaking) and
 * standing down where Nookworks' hammers do for another mod. It is not one of Nookworks' hammers, so their 3x3 leaves it
 * alone. Slow to swing and to dig, and it wears for every block, so it lasts far longer than a pickaxe.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class HeavyHammer {
    /** Its reach across the face, either side of the block hit, and how many layers it digs in all. */
    public static final int HALF_WIDTH = 3;
    public static final int DEPTH = 3;
    /** A block taken may be at most this many times as hard as the one hit (plus a little), as Nookworks' hammers. */
    private static final float HARDNESS_RATIO = 2.0F;
    private static final float HARDNESS_ALLOWANCE = 0.5F;
    /**
     * Its digging speed against a Velarium pickaxe's, and its durability against one: twelve times, three times a Velarium
     * hammer's (Nookworks' hammers last four times their pickaxe).
     */
    private static final float SPEED_FACTOR = 0.25F;
    private static final int DURABILITY_FACTOR = 12;

    private HeavyHammer() {}

    /** Velarium's tool material, slower and longer-lasting, a hammer's heavy swing. */
    public static Item.Properties properties(Item.Properties p) {
        ToolMaterial base = VelariumGear.TOOL;
        ToolMaterial heavy = new ToolMaterial(base.incorrectBlocksForDrops(), base.durability() * DURABILITY_FACTOR, base.speed() * SPEED_FACTOR,
                base.attackDamageBonus(), base.enchantmentValue(), base.repairItems());
        return p.tool(heavy, BlockTags.MINEABLE_WITH_PICKAXE, Hammers.ATTACK_DAMAGE + 4.0F, Hammers.ATTACK_SPEED - 0.2F, 0.0F).fireResistant();
    }

    /**
     * With Nookworks' Earthmover it digs dirt, sand, gravel and wood at its pickaxe speed, as Nookworks speeds its own
     * hammers (Earthmover#onBreakSpeed, which asks only of #nookworks:hammers): without it the enchantment let the 7x7 take
     * them but each was dug at a bare hand's pace (the user, 2026-11-05: 「開拓が付くけど効かない」).
     */
    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        ItemStack tool = player.getMainHandItem();
        BlockState state = event.getState();
        if (!tool.is(TecItems.HEAVY_HAMMER.get()) || tool.isCorrectToolForDrops(state) || !Earthmover.has(tool)
                || !(state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(BlockTags.MINEABLE_WITH_AXE))) {
            return;
        }
        float hammerSpeed = tool.getDestroySpeed(Blocks.STONE.defaultBlockState());
        float efficiency = (float) player.getAttributeValue(Attributes.MINING_EFFICIENCY);
        event.setNewSpeed(event.getNewSpeed() * (hammerSpeed + efficiency));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        if (ExtraBreaks.inProgress() || Permission.asking() || event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)
                || player instanceof FakePlayer || !(event.getLevel() instanceof ServerLevel level) || player.preventsBlockDrops()) {
            return;
        }
        if (!ExtraBreaks.isOwnBreak(player, event.getPos())) {
            // the player's own break of the block they struck only, as Nookworks' hammers start from: not a block another
            // mod breaks for them inside it (FTB Ultimine's run), each of which set off a whole 7 by 7 by 3 (r21 re-check, R5-1)
            return;
        }
        ItemStack tool = player.getMainHandItem();
        if (!tool.is(TecItems.HEAVY_HAMMER.get()) || !FeatureGate.hammer()
                || !NookworksConfig.HAMMER_ACTIVATION.get().allows(player.isShiftKeyDown())
                || !Earthmover.hammerHandles(tool, event.getState())) {
            return;
        }
        BlockPos origin = event.getPos();
        List<BlockPos> targets = targets(level, player, tool, origin, event.getState(), hitFace(player, origin));
        List<BlockState> before = new java.util.ArrayList<>(targets.size());
        for (BlockPos pos : targets) {
            before.add(level.getBlockState(pos));
        }
        ExtraBreaks.breakAll(player, tool, targets);
        // the swing's blocks, the one struck among them: twenty or more, the quest book's road cut
        int broken = 1;
        for (int i = 0; i < targets.size(); i++) {
            if (level.getBlockState(targets.get(i)) != before.get(i)) {
                broken++;
            }
        }
        if (broken >= ROAD_CUT) {
            dev.nooktech.advancement.TecTriggers.did(player, dev.nooktech.advancement.TecTriggers.HAMMER_SWING);
        }
    }

    /** The blocks of one swing for the quest book's "cutting a road". */
    private static final int ROAD_CUT = 20;

    /** The face the player is looking at; else the way they look most nearly. */
    static Direction hitFace(ServerPlayer player, BlockPos origin) {
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
        if (hit instanceof BlockHitResult blockHit && blockHit.getType() == HitResult.Type.BLOCK && blockHit.getBlockPos().equals(origin)) {
            return blockHit.getDirection();
        }
        return Direction.orderedByNearest(player)[0].getOpposite();
    }

    /**
     * What a blow at {@code origin} on {@code face} digs besides it: the 7x7 square across the face and the layers behind
     * it, into the block, nearest first, each one the hammer takes (see the class notes).
     */
    public static List<BlockPos> targets(ServerLevel level, ServerPlayer player, ItemStack tool, BlockPos origin, BlockState originState,
            Direction face) {
        float maxHardness = originState.getDestroySpeed(level, origin) * HARDNESS_RATIO + HARDNESS_ALLOWANCE;
        Direction in = face.getOpposite();
        Direction.Axis axis = face.getAxis();
        List<BlockPos> result = new ArrayList<>();
        for (int d = 0; d < DEPTH; d++) {
            BlockPos layer = origin.relative(in, d);
            for (int a = -HALF_WIDTH; a <= HALF_WIDTH; a++) {
                for (int b = -HALF_WIDTH; b <= HALF_WIDTH; b++) {
                    if (d == 0 && a == 0 && b == 0) {
                        continue;
                    }
                    BlockPos pos = switch (axis) {
                        case X -> layer.offset(0, a, b);
                        case Y -> layer.offset(a, 0, b);
                        case Z -> layer.offset(a, b, 0);
                    };
                    BlockState state = level.getBlockState(pos);
                    float hardness = state.getDestroySpeed(level, pos);
                    if (!state.isAir() && hardness >= 0 && hardness <= maxHardness && !state.hasBlockEntity()
                            && !state.is(HammerMining.SPARES) && Earthmover.hammerHandles(tool, state) && state.canHarvestBlock(level, pos, player)) {
                        result.add(pos);
                    }
                }
            }
        }
        return result;
    }
}
