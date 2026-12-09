package dev.nooktech.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.nooktech.NookTech;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import dev.nooktech.zipline.ZiplineTrolley;
import dev.nookworks.Clamp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A player riding a zipline (ZiplineTrolley), as every player sees them: hanging under the cable, both arms straight up,
 * the fists on the handle's grip (drawn on the cable by ZiplineTrolleyRenderer), legs hanging, not sat - facing the
 * way the cable runs, whichever way they look. Their own first-person view shows their two hands up at its top on the
 * grip, whatever they hold meanwhile out of sight (both hands are on the grip: ZiplineEvents keeps them from using
 * anything). The arm pose is one of our own (an extension of vanilla's, META-INF/enumextensions.json). Every trolley a
 * client sees whirs along its cable as it runs (ZiplineTrolleySound).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ZiplineRiding {
    /** Both arms straight up beside the head, the fists on the grip's two ends over it. */
    public static final EnumProxy<HumanoidModel.ArmPose> HOLDING = new EnumProxy<>(HumanoidModel.ArmPose.class, true, true,
            (IArmPoseTransformer) ZiplineRiding::hold);
    /** How far a rider's head turns from the way they hang before it stops (vanilla's, for a rider of anything alive). */
    private static final float HEAD_TURN = 85.0F;
    /**
     * First person, in the view's own space (x right, y up, -z ahead, from the eye; for the right arm - the left mirrors
     * it): the end of the fist just past the top edge of the view, a little out from its middle, the arm laid in to it
     * from the shoulder, out of sight to the side - two arms across the top corners, as Nookworks' squint lays one, and the
     * grip across the top between the fists, its wooden ends in them. Worked out on the hand pass's fixed 70-degree view
     * (its top edge 0.70 blocks up for each block ahead) so the horizon stays clear; not yet seen in a running game.
     */
    private static final Vector3f FIST = new Vector3f(0.30F, 0.52F, -0.80F);
    private static final Vector3f ALONG = new Vector3f(-0.6F, 0.35F, -0.3F).normalize();
    /** An arm's model reaches 10 pixels past its pivot (its shoulder), the fist's middle 1.75 short of its end. */
    private static final float ARM_REACH = 10.0F / 16;
    private static final float FIST_MIDDLE = 1.75F / 16;
    /** Ticks for the hands to come up as the handle hooks on. */
    private static final float RISE_TICKS = 4.0F;

    private ZiplineRiding() {}

    static void hold(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        model.rightArm.xRot = (float) -Math.PI;
        model.rightArm.yRot = 0.0F;
        model.rightArm.zRot = 0.0F;
        model.leftArm.xRot = (float) -Math.PI;
        model.leftArm.yRot = 0.0F;
        model.leftArm.zRot = 0.0F;
    }

    /** The way its cable runs, as an entity's yaw. */
    static float heading(ZiplineTrolley trolley) {
        return ZiplineTrolley.yaw(ZiplineAnchorBlockEntity.tie(trolley.from()), ZiplineAnchorBlockEntity.tie(trolley.to()));
    }

    /**
     * Riders of a zipline, this player and others alike, as each game knows them from the server: hanging from the grip
     * with both hands, nothing in them, legs down, the body square to the cable and the head turned as far as a neck turns.
     */
    @SubscribeEvent
    static void renderState(RegisterRenderStateModifiersEvent event) {
        event.<Avatar, AvatarRenderState>registerEntityModifier(rawAvatarRenderer(), (avatar, state) -> {
            if (!(avatar.getVehicle() instanceof ZiplineTrolley trolley)) {
                return;
            }
            state.rightArmPose = HOLDING.getValue();
            state.leftArmPose = HOLDING.getValue();
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.rightHandItemStack = ItemStack.EMPTY;
            state.leftHandItemStack = ItemStack.EMPTY;
            state.isPassenger = false;
            state.isCrouching = false;
            state.isUsingItem = false;
            state.swingAnimation = 0.0F;
            float head = state.bodyRot + state.yRot;
            state.bodyRot = heading(trolley);
            state.yRot = Clamp.clamp(Mth.wrapDegrees(head - state.bodyRot), -HEAD_TURN, HEAD_TURN);
        });
    }

    /** A rider's own view: both hands up at its top, on the grip - drawn once, for the main hand, and nothing for the other. */
    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !(player.getVehicle() instanceof ZiplineTrolley trolley)) {
            return;
        }
        event.setCanceled(true);
        AvatarRenderState avatar = event.getPlayerState().avatarRenderState;
        if (event.getHand() != InteractionHand.MAIN_HAND || avatar == null) {
            return;
        }
        PoseStack pose = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        int light = event.getPackedLight();
        // coming up from under the view as the handle hooks on
        float up = Clamp.clamp((trolley.tickCount + event.getPartialTick()) / RISE_TICKS, 0.0F, 1.0F);
        float below = (1.0F - up) * (1.0F - up) * 0.7F;
        if (!player.isInvisible()) {
            AvatarRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(avatar);
            var skin = player.getSkin().body().texturePath();
            for (HumanoidArm arm : HumanoidArm.values()) {
                float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
                pose.pushPose();
                pose.translate(0.0F, -below, 0.0F);
                arm(pose, side);
                if (arm == HumanoidArm.RIGHT) {
                    renderer.submitRightHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
                } else {
                    renderer.submitLeftHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
                }
                pose.popPose();
            }
        }
        BlockStateModelPart grip = mc.getModelManager().getStandaloneModel(ZiplineTrolleyRenderer.GRIP);
        if (grip != null) {
            // through the middle of both fists: the grip model's bar is across it, its middle at (8, 1.4, 8)
            Vector3f middle = new Vector3f(ALONG.x(), ALONG.y(), ALONG.z()).mul(-FIST_MIDDLE).add(FIST);
            pose.pushPose();
            pose.translate(0.0F, middle.y() - below, middle.z());
            pose.translate(-0.5F, -1.4F / 16, -0.5F);
            ZiplineTrolleyRenderer.part(pose, collector, grip, light);
            pose.popPose();
        }
    }

    /**
     * Lays an arm's model from its shoulder to its fist at the top of the view: the model hangs from its pivot along +y,
     * so +y goes up the arm to the fist, its front to the eye and its outer side out; the pivot's own offset (5 pixels out,
     * 2 down) is taken back last.
     */
    private static void arm(PoseStack pose, float side) {
        Vector3f along = new Vector3f(side * ALONG.x(), ALONG.y(), ALONG.z());
        Vector3f fist = new Vector3f(side * FIST.x(), FIST.y(), FIST.z());
        Vector3f shoulder = new Vector3f(along).mul(-ARM_REACH).add(fist);
        // the model's +z (its back) away from the eye, square to the arm
        Vector3f back = new Vector3f(0.0F, 0.0F, -1.0F).sub(new Vector3f(along).mul(-along.z())).normalize();
        Vector3f across = new Vector3f(along).cross(back);
        pose.translate(shoulder.x(), shoulder.y(), shoulder.z());
        pose.mulPose(new Matrix4f(
                across.x(), across.y(), across.z(), 0.0F,
                along.x(), along.y(), along.z(), 0.0F,
                back.x(), back.y(), back.z(), 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F));
        pose.translate(side * 5.0F / 16, -2.0F / 16, 0.0F);
    }

    /** Every zipline trolley this game is told of whirs as it runs (ZiplineTrolleySound). */
    @SubscribeEvent
    static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof ZiplineTrolley trolley) {
            Minecraft.getInstance().getSoundManager().play(new ZiplineTrolleySound(trolley));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<? extends net.minecraft.client.renderer.entity.EntityRenderer<? extends Avatar, ? extends AvatarRenderState>> rawAvatarRenderer() {
        return (Class) AvatarRenderer.class;
    }
}
