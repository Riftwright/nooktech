package dev.nooktech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltItem;
import dev.nookworks.client.render.WorkOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Where a Conveyor Belt in hand would go, before it is set (the user, 2026-11-05: belts would not go the way meant, and
 * slopes were hard to lay): the belt's top drawn faint where it would lie - level, or tilted up or down its slope - and an
 * arrow on it the way it would carry, in brass over dark steel; in a muted red where it would sit wrong with the belts
 * round it (ConveyorBeltBlock#misfits), which it may all the same. Worked out exactly as the click would be (the item's run, then the block's own
 * placement), on the client's world.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BeltPreview {
    /**
     * Brass over dark steel, as Nookworks' and the add-on's screens are drawn (the user, 2026-11-05: 「もう少しシックな感じ」,
     * the first pale sky blue stood out of the game); a belt that would sit wrong with those round it in a muted brick red.
     */
    private static final int FILL = ARGB.color(0x48, 0x3A3428);
    private static final int ARROW = ARGB.color(0xE0, 0xD9B56A);
    private static final int MISFIT_FILL = ARGB.color(0x58, 0x4A1E18);
    private static final int MISFIT_ARROW = ARGB.color(0xE0, 0xD06A52);
    private static final float TOP = ConveyorBeltBlock.HEIGHT / 16.0F + 0.01F;

    private BeltPreview() {}

    /**
     * The belt the click would set and where; null when the player holds none or it would not go - nor where the click
     * goes elsewhere first: a block with a screen clicked without sneaking opens it, a main hand holding something else
     * uses that before the off hand's belt, and a spectator or an adventurer sets nothing (r21 review, T11-3: a belt was
     * shown where none would be set).
     */
    /**
     * Whether the main hand's {@code stack} takes a click on a block itself, so the game never goes on to the off hand's
     * belt: a block, a Wrench, a thing eaten, drunk, drawn, thrown, worn or poured, a spawn egg, or an axe, shovel or hoe
     * (which strip, flatten and till what they can - taken as taking it). Anything else - a pickaxe, a sword, a stick -
     * lets the off hand's belt be laid, and it is shown (U7-4: hidden whenever the main hand held anything).
     */
    static boolean takesClick(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BlockItem || item instanceof ProjectileItem || item instanceof BucketItem || item instanceof FishingRodItem
                || item instanceof SpawnEggItem || stack.is(Tags.Items.TOOLS_WRENCH) || stack.getUseAnimation() != ItemUseAnimation.NONE
                || stack.has(DataComponents.CONSUMABLE) || stack.has(DataComponents.EQUIPPABLE)
                || stack.is(ItemTags.AXES) || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);
    }

    /**
     * The block the player aims at, where a click with a block in hand could set one (the Steel Stairs' preview too,
     * client StairsPreview); null where none is aimed at, the player may not build, or the block clicked takes the click
     * for its screen.
     */
    static @Nullable BlockHitResult aimed(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || player.isSpectator() || !player.mayBuild()) {
            return null;
        }
        BlockPos target = hit.getBlockPos();
        // a tunnel's click is its screen's but with a Conveyor Belt in the main hand, which lays the run's next belt on from
        // it: a tunnel there, or a belt in the off hand only, opens the screen (SortingTunnelBlock#useItemOn)
        boolean tunnel = minecraft.level.getBlockState(target).getBlock() instanceof dev.nooktech.conveyor.SortingTunnelBlock;
        if (!player.isSecondaryUseActive() && (tunnel ? !dev.nooktech.conveyor.SortingTunnelBlock.laysFrom(player.getMainHandItem())
                : minecraft.level.getBlockState(target).getMenuProvider(minecraft.level, target) != null
                        || minecraft.level.getBlockEntity(target) instanceof net.minecraft.world.MenuProvider)) {
            return null;
        }
        return hit;
    }

    private static @Nullable Placed placed(Minecraft minecraft) {
        BlockHitResult hit = aimed(minecraft);
        if (hit == null) {
            return null;
        }
        LocalPlayer player = minecraft.player;
        BlockPos target = hit.getBlockPos();
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand == InteractionHand.MAIN_HAND && !stack.isEmpty() && !(stack.getItem() instanceof ConveyorBeltItem)
                    && takesClick(stack)) {
                return null;
            }
            if (stack.getItem() instanceof dev.nooktech.conveyor.SortingTunnelItem item && !player.isSecondaryUseActive()) {
                // a tunnel clicked onto a belt's top takes its place
                BlockState replacing = dev.nooktech.conveyor.SortingTunnelItem.replacing(minecraft.level, target, hit.getDirection(), item.getBlock());
                if (replacing != null) {
                    return new Placed(target, replacing);
                }
            }
            if (stack.getItem() instanceof ConveyorBeltItem item) {
                BlockPlaceContext context = item.updatePlacementContext(new BlockPlaceContext(player, hand, stack, hit));
                if (context == null || !context.canPlace()) {
                    return null;
                }
                BlockState state = item.getBlock().getStateForPlacement(context);
                return state == null ? null : new Placed(context.getClickedPos(), state);
            }
        }
        return null;
    }

    private record Placed(BlockPos pos, BlockState state) {}

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Placed placed = placed(Minecraft.getInstance());
        if (placed == null) {
            return;
        }
        boolean misfits = ConveyorBeltBlock.misfits(Minecraft.getInstance().level, placed.state(), placed.pos());
        int fill = misfits ? MISFIT_FILL : FILL;
        int arrow = misfits ? MISFIT_ARROW : ARROW;
        Direction facing = placed.state().getValue(ConveyorBeltBlock.FACING);
        ConveyorBeltBlock.Slope slope = placed.state().getValue(ConveyorBeltBlock.SLOPE);
        // through Nookworks' WorkOutline (since its 1.5): drawn into debugQuads here, it was not seen under an Iris shader
        // pack; there it is drawn over the pack's picture, as the Hand Truck's frame and Nookworks' wand outline are
        WorkOutline.submit(event, placed.pos(), (at, out) -> {
            // the top, then the arrow a hair over it: drawn as for a belt carrying north (toward z 0), turned to its facing
            quad(at, out, facing, slope, new float[][] {{0, 1}, {1, 1}, {1, 0}, {0, 0}}, 0, fill);
            // a thin brass rim round it, so its edge reads on grass or stone alike
            float w = 0.04F;
            quad(at, out, facing, slope, new float[][] {{0, 1}, {1, 1}, {1, 1 - w}, {0, 1 - w}}, 0.005F, arrow);
            quad(at, out, facing, slope, new float[][] {{0, w}, {1, w}, {1, 0}, {0, 0}}, 0.005F, arrow);
            quad(at, out, facing, slope, new float[][] {{0, 1}, {w, 1}, {w, 0}, {0, 0}}, 0.005F, arrow);
            quad(at, out, facing, slope, new float[][] {{1 - w, 1}, {1, 1}, {1, 0}, {1 - w, 0}}, 0.005F, arrow);
            quad(at, out, facing, slope, new float[][] {{0.42F, 0.85F}, {0.58F, 0.85F}, {0.58F, 0.45F}, {0.42F, 0.45F}}, 0.01F, arrow);
            quad(at, out, facing, slope, new float[][] {{0.22F, 0.45F}, {0.78F, 0.45F}, {0.5F, 0.15F}, {0.5F, 0.15F}}, 0.01F, arrow);
        });
    }

    /**
     * A quad on the belt's top through {@code corners} (x, z as for a belt carrying north), lifted {@code lift}: each corner
     * turned to {@code facing}, at the top's height there - level, or rising toward the front of a climb, the back of a
     * descent. Drawn both ways round, so it shows from below a slope too.
     */
    private static void quad(PoseStack.Pose at, VertexConsumer out, Direction facing, ConveyorBeltBlock.Slope slope, float[][] corners,
            float lift, int colour) {
        float[][] points = new float[4][];
        for (int i = 0; i < 4; i++) {
            float x = corners[i][0];
            float z = corners[i][1];
            float rise = switch (slope) {
                case UP -> 1 - z;
                case DOWN -> z;
                case FLAT -> 0;
            };
            float[] turned = switch (facing) {
                case SOUTH -> new float[] {1 - x, 1 - z};
                case EAST -> new float[] {1 - z, x};
                case WEST -> new float[] {z, 1 - x};
                default -> new float[] {x, z};
            };
            points[i] = new float[] {turned[0], TOP + rise + lift, turned[1]};
        }
        for (int i = 0; i < 4; i++) {
            out.addVertex(at, points[i][0], points[i][1], points[i][2]).setColor(colour);
        }
        for (int i = 3; i >= 0; i--) {
            out.addVertex(at, points[i][0], points[i][1], points[i][2]).setColor(colour);
        }
    }
}
