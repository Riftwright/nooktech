package dev.nooktech.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.PowerMeterBlock;
import dev.nooktech.power.PowerMeterBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The Power Meter's readout: its last second's flow lit in the dark glass window of each face that is not a terminal -
 * the figure, short past four digits (12.5k), and "FE/t" under it - green while power passes, a dim zero while none
 * does, at full light as a lamp is, so it reads in the dark. Drawn by the client from the reading the meter tells it
 * now and then (PowerMeterBlockEntity#getUpdateTag). On its top and bottom the reading turns to read the right way up
 * from the side it is looked at from (PowerMeterBlock#topTurn), drawn smaller where it then runs along the window's
 * short side.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class PowerMeterRenderer implements BlockEntityRenderer<PowerMeterBlockEntity, PowerMeterRenderer.State> {
    /** The window's face, from the block's middle: the body is twelve pixels across. */
    private static final float FACE = 6.0F / 16.0F + 0.002F;
    /** The window, in block units: its width, the figure's line height and where its lines stand from the middle. */
    private static final float WIDTH = 7.0F / 16.0F;
    private static final float FIGURE_H = 3.0F / 16.0F;
    private static final float FIGURE_Y = 1.5F / 16.0F;
    private static final float UNIT_H = 1.5F / 16.0F;
    private static final float UNIT_Y = -1.5F / 16.0F;
    /** Its width across the top or bottom window's short side (six pixels): the whole reading drawn this much smaller. */
    private static final float ACROSS = 5.5F / 16.0F;
    private static final int LIT = 0xFF7CEC78;
    private static final int DARK = 0xFF3E6A40;
    private static final int UNIT = 0xFF5AAE5A;
    private static final int FULL_BRIGHT = 0xF000F0;

    private final Font font;

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.POWER_METER.get(), PowerMeterRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        Direction out = Direction.SOUTH;
        int reading;
        /** Its top and bottom reading's quarter turns, toward the eye (PowerMeterBlock#topTurn). */
        int topTurn;
    }

    PowerMeterRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PowerMeterBlockEntity meter, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(meter, state, partialTicks, camera, breakProgress);
        state.out = TecMachineBlock.front(meter.getBlockState());
        state.reading = meter.shown();
        Vec3 middle = Vec3.atCenterOf(meter.getBlockPos());
        state.topTurn = PowerMeterBlock.topTurn(camera.x - middle.x, camera.z - middle.z);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        String figure = state.reading >= 10_000 ? TecText.shortNumber(state.reading).getString() : TecText.number(state.reading).getString();
        FormattedCharSequence figureText = Component.literal(figure).getVisualOrderText();
        FormattedCharSequence unitText = Component.literal("FE/t").getVisualOrderText();
        int colour = state.reading > 0 ? LIT : DARK;
        for (Direction face : Direction.values()) {
            if (face.getAxis() == state.out.getAxis()) {
                continue; // its terminals
            }
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            // local +z out of this face, +y up its window, +x to the right of one looking at it
            if (face.getAxis().isHorizontal()) {
                pose.rotate(Axis.YP.rotationDegrees(-face.toYRot()));
            } else {
                // as it stands each reads from the south: on top its up is north, on the bottom south (from below, the
                // near side is up); each quarter of topTurn turns the top's up north to west, for an eye to the east, and
                // the bottom's the other way about
                pose.rotate(Axis.XP.rotationDegrees(face == Direction.UP ? -90.0F : 90.0F));
                pose.rotate(Axis.ZP.rotationDegrees((face == Direction.UP ? 90.0F : -90.0F) * state.topTurn));
            }
            pose.translate(0.0F, 0.0F, FACE);
            if (face.getAxis().isVertical() && !PowerMeterBlock.topRunsLong(state.out.getAxis(), state.topTurn)) {
                pose.scale(ACROSS / WIDTH, ACROSS / WIDTH, 1.0F);
            }
            this.line(pose, collector, figureText, FIGURE_Y, FIGURE_H, colour);
            this.line(pose, collector, unitText, UNIT_Y, UNIT_H, state.reading > 0 ? UNIT : DARK);
            pose.popPose();
        }
    }

    /** One line of the readout, centred across the window at {@code y} (its middle), at most {@code height} tall. */
    private void line(PoseStack pose, SubmitNodeCollector collector, FormattedCharSequence text, float y, float height, int colour) {
        int width = Math.max(1, this.font.width(text));
        // the font's letters stand 7 of its pixels high (of a 9-pixel line)
        float scale = Math.min(WIDTH / width, height / 7.0F);
        pose.pushPose();
        pose.translate(0.0F, y, 0.0F);
        pose.scale(scale, -scale, scale);
        collector.submitText(pose, -width / 2.0F, -3.5F, text, false, Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, colour, 0, 0);
        pose.popPose();
    }
}
