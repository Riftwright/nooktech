package dev.nooktech.cart;

import dev.nookworks.block.BlockSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

/**
 * The Hand Truck's item: used on a block, the truck is set down on it - on its top, or in the cell before a side clicked
 * (the block clicked itself, one a block could be placed into) - facing away from its user, as a boat is set down; not
 * into anything solid nor onto anyone. The item is used up only for a truck that stands.
 */
public class HandTruckItem extends Item {
    public HandTruckItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos cell = level.getBlockState(clicked).canBeReplaced() ? clicked : clicked.relative(context.getClickedFace());
        Player player = context.getPlayer();
        float yaw = player == null ? context.getHorizontalDirection().toYRot() : player.getYRot();
        HandTruck truck = HandTruck.standing(level, Vec3.atBottomCenterOf(cell), yaw);
        if (!level.noCollision(truck, truck.getBoundingBox()) || !level.getEntities(truck, truck.getBoundingBox(), e -> e.blocksBuilding).isEmpty()) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel server) {
            if (!server.addFreshEntity(truck)) {
                // kept out of the level - another mod's say on what joins it: nothing set down, nothing heard, the item
                // kept (the review of 2026-12-26: it was used up all the same)
                return InteractionResult.FAIL;
            }
            server.gameEvent(player, GameEvent.ENTITY_PLACE, truck.position());
            server.playSound(null, truck.getX(), truck.getY(), truck.getZ(), BlockSounds.event(SoundEvents.CHAIN.placeSound()), SoundSource.BLOCKS, 0.8F, 0.8F);
            ItemStack stack = context.getItemInHand();
            if (player == null || !player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
