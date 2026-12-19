package dev.nooktech.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The steel cables strung from a Zipline Anchor: each anchor draws its own half of each of its cables, from the eye on
 * its top to the middle, so a cable shows whichever end the client has loaded, and the halves meet in the middle where
 * both are - pulled taut, sagging a little ({@link ZiplineAnchorBlockEntity#at}, the curve ridden). A cable is a wire
 * rope a pixel thick, its three strands twisted round it, as Nookworks draws its rope's twist (a face to a column of
 * {@code textures/entity/zipline_cable.png}, a turn of the lay down it), lit as the air it passes through
 * ({@link LineLight}, as Nookworks lights its rope). While a player holds a Wire Rope started at this anchor, the cable is
 * drawn from its eye to their hand, as Nookworks' chain is paid out. Drawn off its own block: never culled with it
 * (Nookworks' Drive Wheel and Laser are not), seen from as far as its reach beyond a block's distance.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class ZiplineRenderer implements BlockEntityRenderer<ZiplineAnchorBlockEntity, ZiplineRenderer.State> {
    static final Identifier TEXTURE = NookTech.id("textures/entity/zipline_cable.png");
    /** Half the rope's thickness: a pixel across, so it lies in the trolley pulley's groove. */
    private static final float HALF = 0.5F / 16;
    /** One turn of the strands' lay, which is one run down the texture. */
    private static final double LAY = 3.0 / 16;
    /** Corners of the square section, as (side, up), and the way each face looks; face k runs from corner k to k + 1. */
    private static final float[][] CORNERS = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
    private static final float[][] NORMALS = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    /**
     * A strand of cable: its points, relative to the block it is drawn from, the block each lies in (as
     * {@link BlockPos#asLong}) and the light there. Public for tests.
     */
    public record Strand(Vec3[] points, long[] blocks, int[] lights) {
        /** With its light as it is now: itself, where none of it has changed. */
        Strand relit(Level level) {
            int[] now = LineLight.along(level, this.blocks);
            return Arrays.equals(now, this.lights) ? this : new Strand(this.points, this.blocks, now);
        }
    }

    public static class State extends BlockEntityRenderState {
        /** What is drawn this frame. Public for tests. */
        public final List<Strand> strands = new ArrayList<>();
    }

    /** An anchor's half-cables as last worked out: to where, when last lit (by the clock, in milliseconds), the strands. */
    private record Drawn(List<BlockPos> cables, long lit, List<Strand> strands) {
        Drawn relit(Level level, long now) {
            return new Drawn(this.cables, now, this.strands.stream().map(strand -> strand.relit(level)).toList());
        }
    }

    private final Map<ZiplineAnchorBlockEntity, Drawn> drawn = new WeakHashMap<>();

    /** Public for tests. */
    public ZiplineRenderer(BlockEntityRendererProvider.@Nullable Context context) {}

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.ZIPLINE_ANCHOR.get(), ZiplineRenderer::new));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ZiplineAnchorBlockEntity anchor, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(anchor, state, partialTicks, camera, breakProgress);
        state.strands.clear();
        Level level = anchor.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = anchor.getBlockPos();
        List<BlockPos> cables = List.copyOf(anchor.cables());
        long now = Util.getMillis();
        Drawn last = this.drawn.get(anchor);
        if (last == null || !last.cables().equals(cables)) {
            List<Strand> strands = new ArrayList<>();
            Vec3 tie = ZiplineAnchorBlockEntity.tie(pos);
            for (BlockPos far : cables) {
                strands.add(strand(level, pos, tie, ZiplineAnchorBlockEntity.tie(far), 0.5));
            }
            last = new Drawn(cables, now, strands);
            this.drawn.put(anchor, last);
        } else if (now - last.lit() >= LineLight.RELIGHT_MILLIS) {
            last = last.relit(level, now);
            this.drawn.put(anchor, last);
        }
        state.strands.addAll(last.strands());
        // a cable started here, paid out to the hand of each player holding its coil
        if (level instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), level, pos) || startedHere(player.getOffhandItem(), level, pos)) {
                    state.strands.add(strand(level, pos, ZiplineAnchorBlockEntity.tie(pos), player.getRopeHoldPosition(partialTicks), 1.0));
                }
            }
        }
    }

    private static boolean startedHere(ItemStack stack, Level level, BlockPos pos) {
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        return start != null && start.pos().equals(pos) && start.dimension().equals(level.dimension());
    }

    /**
     * The cable from {@code a} to {@code b}, as far as {@code upTo} of the way along, as points from the block at
     * {@code pos}: one a turn of its lay. A ropeway's ropes are the same (RopewayRenderer).
     */
    static Strand strand(Level level, BlockPos pos, Vec3 a, Vec3 b, double upTo) {
        int steps = Math.max(2, (int) Math.ceil(a.distanceTo(b) * upTo / LAY));
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3[] points = new Vec3[steps + 1];
        long[] blocks = new long[steps + 1];
        for (int i = 0; i <= steps; i++) {
            Vec3 point = ZiplineAnchorBlockEntity.at(a, b, upTo * i / steps);
            points[i] = point.subtract(origin);
            blocks[i] = BlockPos.containing(point).asLong();
        }
        return new Strand(points, blocks, LineLight.along(level, blocks));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.strands.isEmpty()) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (p, buffer) -> {
            for (Strand strand : state.strands) {
                rope(p, buffer, strand.points(), strand.lights());
            }
        });
    }

    /**
     * A square rope a pixel thick through {@code points}, each lit by {@code lights}: a face of it to a column of its
     * texture, each piece a turn of the lay down it (Nookworks' RopeDrawing), so its strands twist on along it unbroken.
     */
    static void rope(PoseStack.Pose pose, VertexConsumer buffer, Vec3[] points, int[] lights) {
        int n = points.length;
        Vec3[] side = new Vec3[n];
        Vec3[] up = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vec3 along = points[Math.min(n - 1, i + 1)].subtract(points[Math.max(0, i - 1)]).normalize();
            Vec3 s = along.cross(new Vec3(0, 1, 0));
            s = s.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : s.normalize();
            side[i] = s;
            up[i] = s.cross(along).normalize();
        }
        for (int i = 0; i < n - 1; i++) {
            float v1 = (float) Math.min(1.0, points[i + 1].distanceTo(points[i]) / LAY);
            for (int k = 0; k < 4; k++) {
                int next = (k + 1) % 4;
                float u0 = k / 4.0F;
                float u1 = (k + 1) / 4.0F;
                Vec3 normal = side[i].scale(NORMALS[k][0]).add(up[i].scale(NORMALS[k][1]));
                vertex(pose, buffer, corner(points[i], side[i], up[i], k), u0, 0, lights[i], normal);
                vertex(pose, buffer, corner(points[i], side[i], up[i], next), u1, 0, lights[i], normal);
                vertex(pose, buffer, corner(points[i + 1], side[i + 1], up[i + 1], next), u1, v1, lights[i + 1], normal);
                vertex(pose, buffer, corner(points[i + 1], side[i + 1], up[i + 1], k), u0, v1, lights[i + 1], normal);
            }
        }
    }

    private static Vec3 corner(Vec3 at, Vec3 side, Vec3 up, int k) {
        return at.add(side.scale(CORNERS[k][0] * HALF)).add(up.scale(CORNERS[k][1] * HALF));
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int light, Vec3 normal) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    /** Drawn well off its own block, the cables must not be culled with it. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** A cable is seen from as far as the anchors' reach beyond a block's distance. */
    @Override
    public int getViewDistance() {
        return 64 + ZiplineAnchorBlockEntity.REACH;
    }

    /** Its cables' halves and their sag, and a player paying a cable out from it: culled by these alone. */
    @Override
    public AABB getRenderBoundingBox(ZiplineAnchorBlockEntity anchor) {
        BlockPos pos = anchor.getBlockPos();
        Vec3 tie = ZiplineAnchorBlockEntity.tie(pos);
        AABB box = new AABB(pos).expandTowards(0, ZiplineAnchorBlockEntity.TIE_Y, 0);
        for (BlockPos far : anchor.cables()) {
            Vec3 other = ZiplineAnchorBlockEntity.tie(far);
            box = box.minmax(new AABB(tie, tie.lerp(other, 0.5)).expandTowards(0, -ZiplineAnchorBlockEntity.sag(tie, other), 0).inflate(0.1));
        }
        if (anchor.getLevel() instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), client, pos) || startedHere(player.getOffhandItem(), client, pos)) {
                    box = box.minmax(player.getBoundingBox().inflate(1));
                }
            }
        }
        return box;
    }
}
