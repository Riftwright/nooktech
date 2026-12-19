package dev.nooktech.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.deco.SteelStairsBlock;
import dev.nooktech.deco.SteelStairsItem;
import dev.nookworks.client.render.WorkOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Where a Steel Stair in hand would go, before it is set, as a Conveyor Belt's is (the user, 2026-12-18:
 * 「コンベアみたいに予告表示が出るといいかもしれない」): its four treads and their risers drawn faint where it would stand,
 * climbing the way it would climb, each tread's nosing and the flight's two sides edged in brass - the dark steel and
 * brass of the belt's preview and Nookworks' WorkOutline. Worked out exactly as the click would be (SteelStairsItem#placing,
 * then the block's own placement), on the client's world; nothing is drawn where nothing would be set.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class StairsPreview {
    private static final int FILL = WorkOutline.Style.WORK.fill();
    private static final int EDGE = WorkOutline.Style.WORK.edge();
    /** A tread's rise, and its going, as a part of the block. */
    private static final float STEP = SteelStairsBlock.RISE / 16.0F;
    /** How thick a brass edge is. */
    private static final float BAR = 0.04F;
    /** An edge lifted off the face it lies on, so it is not lost in it. */
    private static final float LIFT = 0.003F;
    /** Drawn a hair inside its block, so a face against a neighbour's does not flicker with it. */
    private static final float INSET = 0.995F;

    private StairsPreview() {}

    private record Placed(BlockPos pos, Direction facing) {}

    /**
     * The stair a click would set and where; null when the player holds none, or it would not go, or the click goes
     * elsewhere first (BeltPreview#aimed, and a main hand's other block, tool or food before the off hand's stairs).
     */
    private static @Nullable Placed placed(Minecraft minecraft) {
        BlockHitResult hit = BeltPreview.aimed(minecraft);
        if (hit == null) {
            return null;
        }
        LocalPlayer player = minecraft.player;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SteelStairsItem item) {
                BlockPlaceContext context = item.placing(player, hand, stack, hit);
                if (context == null) {
                    return null;
                }
                BlockState state = item.getBlock().getStateForPlacement(context);
                return state == null || !(state.getBlock() instanceof SteelStairsBlock) ? null
                        : new Placed(context.getClickedPos(), state.getValue(SteelStairsBlock.FACING));
            }
            if (hand == InteractionHand.MAIN_HAND && !stack.isEmpty() && BeltPreview.takesClick(stack)) {
                return null;
            }
        }
        return null;
    }

    @SubscribeEvent
    static void submit(SubmitCustomGeometryEvent event) {
        Placed placed = placed(Minecraft.getInstance());
        if (placed == null) {
            return;
        }
        Direction facing = placed.facing();
        // drawn as for a flight climbing north (toward z 0), turned to its facing: tread i from z 1 - i * STEP back to
        // 1 - (i + 1) * STEP at height (i + 1) * STEP, its riser standing at its front edge
        WorkOutline.submit(event, placed.pos(), (at, out) -> {
            for (int i = 0; i < 16 / SteelStairsBlock.RISE; i++) {
                float low = i * STEP;
                float high = (i + 1) * STEP;
                float front = 1 - i * STEP;
                float back = 1 - (i + 1) * STEP;
                // the tread and its riser, faint
                quad(at, out, facing, FILL, 0, high, front, 1, high, front, 1, high, back, 0, high, back);
                quad(at, out, facing, FILL, 0, low, front, 1, low, front, 1, high, front, 0, high, front);
                // the nosing in brass: a bar along the tread's front edge, and down the top of its riser
                float top = high + LIFT;
                float face = front + LIFT;
                quad(at, out, facing, EDGE, 0, top, front, 1, top, front, 1, top, front - BAR, 0, top, front - BAR);
                quad(at, out, facing, EDGE, 0, high - BAR, face, 1, high - BAR, face, 1, high, face, 0, high, face);
                // the flight's two sides in brass, along the tread and down its riser
                for (float x : new float[] {0, 1 - BAR}) {
                    quad(at, out, facing, EDGE, x, top, front, x + BAR, top, front, x + BAR, top, back, x, top, back);
                    quad(at, out, facing, EDGE, x, low, face, x + BAR, low, face, x + BAR, high, face, x, high, face);
                }
            }
        });
    }

    /**
     * A quad through four corners (x, y, z, as for a flight climbing north), turned to {@code facing} and drawn a hair
     * inside its block; both ways round, so it shows from behind as well.
     */
    private static void quad(PoseStack.Pose at, VertexConsumer out, Direction facing, int colour, float... corners) {
        float[][] points = new float[4][];
        for (int i = 0; i < 4; i++) {
            float x = corners[i * 3];
            float y = corners[i * 3 + 1];
            float z = corners[i * 3 + 2];
            float[] turned = switch (facing) {
                case SOUTH -> new float[] {1 - x, 1 - z};
                case EAST -> new float[] {1 - z, x};
                case WEST -> new float[] {z, 1 - x};
                default -> new float[] {x, z};
            };
            points[i] = new float[] {inset(turned[0]), inset(y), inset(turned[1])};
        }
        for (int i = 0; i < 4; i++) {
            out.addVertex(at, points[i][0], points[i][1], points[i][2]).setColor(colour);
        }
        for (int i = 3; i >= 0; i--) {
            out.addVertex(at, points[i][0], points[i][1], points[i][2]).setColor(colour);
        }
    }

    private static float inset(float v) {
        return 0.5F + (v - 0.5F) * INSET;
    }
}
