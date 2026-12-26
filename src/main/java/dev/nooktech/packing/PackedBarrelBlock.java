package dev.nooktech.packing;

import org.jspecify.annotations.Nullable;

import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.feature.Permission;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A packed Storage Barrel set down (the user, 2026-11-10: set down packed, opened by a click; left packed, broken and
 * carried again). It faces whoever set it down - a Block Placer's, the placer. Used with an empty hand it opens: the
 * packing is gone and the barrel stands in its place, everything in it, turned to the way the packed block faces (a
 * barrel facing up or down as it was). Nothing opens it but a hand: opening on arrival is the Cargo Bale's (the user).
 * Broken, by any tool and quickly - an axe's, as a barrel - or blown up, it is always the packed item again, with all it
 * holds (its loot table, no survives_explosion); no piston moves it. Its {@link #TIER} shows which barrel is inside.
 */
public class PackedBarrelBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Which of Nookworks' Storage Barrels is inside (its tag on the packing). */
    public enum Tier implements StringRepresentable {
        IRON("iron"), GOLD("gold"), DIAMOND("diamond"), NETHERITE("netherite"), VELARIUM("velarium");

        private final String name;

        Tier(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }

        /** The tier of the barrel {@code carried} holds; iron for anything else. */
        public static Tier of(@Nullable CarriedBlock carried) {
            if (carried == null) {
                return IRON;
            }
            BlockState barrel = carried.state();
            return barrel.is(ModBlocks.GOLD_STORAGE.get()) ? GOLD : barrel.is(ModBlocks.DIAMOND_STORAGE.get()) ? DIAMOND
                    : barrel.is(ModBlocks.NETHERITE_STORAGE.get()) ? NETHERITE : barrel.is(ModBlocks.VELARIUM_STORAGE.get()) ? VELARIUM : IRON;
        }
    }

    public static final EnumProperty<Tier> TIER = EnumProperty.create("tier", Tier.class);

    /** The wrapped load, a whole block as the barrel it holds is: its bands and angles out to the faces, crossing on top. */
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public PackedBarrelBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TIER, Tier.IRON));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TIER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(TIER, Tier.of(stack.get(ModDataComponents.CARRIED_BLOCK.get())));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PackedBarrelBlockEntity(pos, state);
    }

    /** Opened with an empty hand; with anything in hand the click is the item's (another packed barrel set on top). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        return open(server, pos, player) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    /**
     * Opens the packed block at {@code pos} (server side): the packing taken off quietly - nothing dropped - and the barrel
     * set in its place, turned to the way the packed block faces. Whether it opened; refused, {@code player} is told why
     * and the packed block stands as it was. Claims are asked both ways a hand's carrying asks them: the packing taken
     * off as one who could break it ({@link Permission#mayTake}: r1 T1-CMP-003, where a claim let a stranger use a block
     * and not break it, they opened another's packing), the barrel set down as one who may place it (Carrying.put).
     * Public for tests.
     */
    public static boolean open(ServerLevel level, BlockPos pos, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PackedBarrelBlock) || !(level.getBlockEntity(pos) instanceof PackedBarrelBlockEntity packed)
                || packed.carried() == null) {
            return false;
        }
        if (!Permission.mayTake(level, pos, player != null ? player : Permission.actor(level, null))) {
            Packing.tell(player, Component.translatable("message.nooktech.packing.not_yours_to_open"));
            return false;
        }
        CarriedBlock carried = packed.carried();
        if (!Packing.unpacks(carried)) {
            // asked before the packing is taken off: taken off and set back, a torch on its side fell at every click
            Packing.tell(player, dev.nookworks.carry.Carrying.Why.NOT_CARRIABLE.text());
            return false;
        }
        net.minecraft.core.GlobalPos packedAt = packed.packedAt();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (!Packing.unpack(level, pos, state.getValue(FACING), carried, player)) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof PackedBarrelBlockEntity back) {
                back.setCarried(carried);
                back.setPackedAt(packedAt);
            } else {
                // not set back (the review of 2026-12-05: what it held was gone): given as its item where it stood
                PackedBarrelBlockEntity kept = new PackedBarrelBlockEntity(pos, state);
                kept.setCarried(carried);
                kept.setPackedAt(packedAt);
                net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(state.getBlock());
                stack.applyComponents(kept.collectComponents());
                Block.popResource(level, pos, stack);
            }
            return false;
        }
        // opened somewhere else than it was packed: one barrel of the storehouse moved (the quest book's, three of them)
        if (packedAt != null && !packedAt.equals(net.minecraft.core.GlobalPos.of(level.dimension(), pos))) {
            dev.nooktech.advancement.TecTriggers.didNext(player, dev.nooktech.advancement.TecTriggers.BARRELS_MOVED);
        }
        return true;
    }

    /**
     * Broken by a creative player, whose breaking drops nothing by the loot table: the packed barrel given all the same,
     * as Nookworks' crate gives itself - else the barrel and all in it were gone (r1, found beside T1-COD-004).
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof PackedBarrelBlockEntity packed
                && packed.carried() != null && !dev.nooktech.machine.TecRecovery.recovering()) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(packed.collectComponents());
            ItemEntity dropped = new ItemEntity(server, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            dropped.setDefaultPickUpDelay();
            server.addFreshEntity(dropped);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
