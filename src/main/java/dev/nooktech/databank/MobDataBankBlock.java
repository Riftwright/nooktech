package dev.nooktech.databank;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecSounds;
import dev.nookworks.block.MachineBlock;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;

/**
 * The Mob Data Bank's cabinet (see {@link MobDataBankBlockEntity}): a tape library in the add-on's dark steel, its front
 * two reels behind glass that turn while it has power ({@link MachineBlockEntity#RUNNING}, Nookworks' status lamp lit with
 * them). It has no screen of its own - a click says so, and how it stands - since it is worked from the Spawner
 * Controller's screen or the Enchanter's Data Bank tab. It faces the player who set it down.
 */
public class MobDataBankBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public MobDataBankBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MachineBlockEntity.RUNNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MachineBlockEntity.RUNNING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MobDataBankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TecBlockEntities.MOB_DATA_BANK.get(), MobDataBankBlockEntity::serverTick);
    }

    /** Its reels clicking over now and then while they turn, at the rate Nookworks' machines sound. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        MachineBlock.soundNowAndThen(level, pos, random, state.getValue(MachineBlockEntity.RUNNING) ? TecSounds.MOB_DATA_BANK_RUN.get() : null, true);
    }

    /** A wrench passes through to Nookworks' Wrench; anything else, an egg or a book too, is a click on the cabinet. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        return stack.is(Tags.Items.TOOLS_WRENCH) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** A click tells how it stands, and what it is worked from: the Spawner Controller's screen, the Enchanter's tab. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MobDataBankBlockEntity bank) {
            int[] count = MobBook.count(MobBook.pages(), bank.book(), null);
            Component spawners = Component.translatable("gui.nooktech.mob_data_bank.use", TecText.number(count[0]), TecText.number(count[1]));
            Component enchanter = Component.translatable("gui.nooktech.mob_data_bank.use.enchanter", TecText.number(bank.enchantments().size()));
            // what it is worked from where it stands: the Spawner Controller's screen, the Enchanter's tab, or both
            Component line = bank.uses() == 0 ? Component.translatable("gui.nooktech.mob_data_bank.use.no_receiver")
                    : bank.receiver() == null && bank.enchanter() == null ? Component.translatable("gui.nooktech.mob_data_bank.use.machines")
                    : bank.receiver() == null ? enchanter
                    : bank.enchanter() == null ? spawners : spawners.copy().append(" / ").append(enchanter);
            player.sendOverlayMessage(line);
        }
        return InteractionResult.SUCCESS;
    }

    /** A comparator reads its power: 15 with it, the hours its data has left without (MobDataBankBlockEntity#comparatorSignal). */
    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof MobDataBankBlockEntity bank ? bank.comparatorSignal(level.getGameTime()) : 0;
    }

    /**
     * Taken away, the comparators reading it through a block are told (r24 review, CX-06 / GM-05: one held its old
     * strength until something else changed by it), as vanilla's containers and Nookworks' pots tell them.
     */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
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
