package dev.nooktech.mixin;

import dev.nooktech.packing.BalerBlockEntity;
import dev.nooktech.packing.Bales;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.machine.MachineIO;
import dev.nookworks.recycling.BalerBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Nookworks' Baler, with the add-on installed, is one of the add-on's machines (the user, 2026-11-14: 「見た目も思いっきり
 * 機械だし、電気居るだろ。他の機械と同様に、電気使うしGUIも持たせたほうがいい」): its block given the add-on's block entity
 * (packing.BalerBlockEntity) and a machine's handling, as TecMachineBlock gives the add-on's own - a click opens its
 * screen whatever is held, but a wrench, which turns it; set down or taken away, the energy networks round it are looked
 * at again; a comparator reads its wire; its block events reach its block entity (its strokes). Nookworks alone, or with
 * the packing part off, it is Nookworks' decor press as before: no block entity, nothing on a click.
 */
@Mixin(BalerBlock.class)
abstract class BalerBlockMixin extends HorizontalDirectionalBlock implements EntityBlock {
    private BalerBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return Bales.on() ? new BalerBlockEntity(pos, state) : null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != TecBlockEntities.BALER.get()) {
            return null;
        }
        return level.isClientSide()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<BalerBlockEntity>) BalerBlockEntity::clientTick
                : (BlockEntityTicker<T>) (BlockEntityTicker<BalerBlockEntity>) BalerBlockEntity::serverTick;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!Bales.on()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        return stack.is(Tags.Items.TOOLS_WRENCH) ? InteractionResult.PASS : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!Bales.on()) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BalerBlockEntity baler) {
            baler.openScreen(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (Bales.on() && !oldState.is(state.getBlock())) {
            MachineIO.networkChanged(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (Bales.on()) {
            Containers.updateNeighboursAfterDestroy(state, level, pos);
            MachineIO.networkChanged(level, pos);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return Bales.on();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof BalerBlockEntity baler ? baler.comparatorSignal() : 0;
    }

    /** Its power and its name kept in its item however it goes - mined, taken up by a Wrench, blown up (BalerBlockEntity#keepOnItem). */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BalerBlockEntity baler) {
            baler.keepOnItem(drops);
        }
        return drops;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        super.triggerEvent(state, level, pos, id, param);
        BlockEntity entity = level.getBlockEntity(pos);
        return entity != null && entity.triggerEvent(id, param);
    }
}
