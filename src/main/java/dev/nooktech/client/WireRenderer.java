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
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.wire.WireCoilItem;
import dev.nooktech.wire.WireSpans;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The wires strung from a Utility Pole: each pole draws its own half of each of its spans - both conductors, insulator
 * to insulator ({@link WireSpans#conductors}), hanging a little slack - so a span shows whichever end the client has
 * loaded, and the halves meet in the middle where both are. A conductor is a black insulated cord a pixel thick, lit as
 * the air it passes through ({@link LineLight}, as Nookworks lights its rope). While a player holds a Wire Coil
 * whose wire was started at this pole's stack, the wire is drawn from the pole's nearer insulator to their hand, as Nookworks'
 * rope is paid out. Drawn off its own block: never culled with it (Nookworks' Drive Wheel and Laser are not), seen from
 * as far as a block is.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class WireRenderer implements BlockEntityRenderer<UtilityPoleBlockEntity, WireRenderer.State> {
    private static final Identifier TEXTURE = NookTech.id("textures/entity/utility_wire.png");
    /** Half the cord's thickness: a pixel across. */
    private static final float HALF = 0.5F / 16;
    /** Corners of the square section, as (side, up), and the way each face looks; face k runs from corner k to k + 1. */
    private static final float[][] CORNERS = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
    private static final float[][] NORMALS = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    /**
     * A conductor as drawn: at each of its points, relative to the pole's block, the four corners of the cord's section
     * ({@code corners}, x y z each, corner k of point i at (4i + k) * 3), the way each face from it looks ({@code normals},
     * the same), the block it lies in ({@code blocks}, as {@link BlockPos#asLong}) and the light there. Worked out with the
     * strand, not again each frame: the cords of a factory's poles were most of what it cost to draw (2026-12-06, measured).
     */
    public record Strand(float[] corners, float[] normals, long[] blocks, int[] lights) {
        /** How many points it runs through. */
        public int points() {
            return this.lights.length;
        }

        /** With its light as it is now: itself, where none of it has changed. */
        Strand relit(Level level) {
            int[] now = LineLight.along(level, this.blocks);
            return Arrays.equals(now, this.lights) ? this : new Strand(this.corners, this.normals, this.blocks, now);
        }
    }

    public static class State extends BlockEntityRenderState {
        /** What is drawn this frame. Public for tests. */
        public final List<Strand> strands = new ArrayList<>();
    }

    /**
     * A pole's half-spans as last worked out: from what (its state and its far poles' states), when their light was last
     * looked up (by the clock, in milliseconds), the strands.
     */
    private record Drawn(BlockState state, List<BlockPos> wires, List<BlockState> far, long lit, List<Strand> strands) {
        Drawn relit(Level level, long now) {
            return new Drawn(this.state, this.wires, this.far, now, this.strands.stream().map(strand -> strand.relit(level)).toList());
        }
    }

    private final Map<UtilityPoleBlockEntity, Drawn> drawn = new WeakHashMap<>();

    /** Public for tests. */
    public WireRenderer(BlockEntityRendererProvider.@Nullable Context context) {}

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.UTILITY_POLE.get(), WireRenderer::new));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(UtilityPoleBlockEntity pole, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pole, state, partialTicks, camera, breakProgress);
        state.strands.clear();
        Level level = pole.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = pole.getBlockPos();
        List<BlockPos> wires = List.copyOf(pole.wires());
        List<BlockState> far = new ArrayList<>(wires.size());
        for (BlockPos to : wires) {
            far.add(level.isLoaded(to) ? level.getBlockState(to) : null);
        }
        long now = Util.getMillis();
        Drawn last = this.drawn.get(pole);
        if (last == null || last.state() != pole.getBlockState() || !last.wires().equals(wires) || !last.far().equals(far)) {
            List<Strand> strands = new ArrayList<>();
            for (int i = 0; i < wires.size(); i++) {
                for (Vec3[] wire : WireSpans.conductors(pos, pole.getBlockState(), wires.get(i), far.get(i))) {
                    strands.add(strand(level, pos, wire[0], wire[1], 0.5));
                }
            }
            last = new Drawn(pole.getBlockState(), wires, far, now, strands);
            this.drawn.put(pole, last);
        } else if (now - last.lit() >= LineLight.RELIGHT_MILLIS) {
            last = last.relit(level, now);
            this.drawn.put(pole, last);
        }
        state.strands.addAll(last.strands());
        // a wire started here, paid out to the hand of each player holding its coil
        if (level instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), level, pos) || startedHere(player.getOffhandItem(), level, pos)) {
                    Vec3 hand = player.getRopeHoldPosition(partialTicks);
                    Vec3[] ties = WireSpans.insulators(pos, pole.getBlockState());
                    Vec3 tie = ties[0].distanceToSqr(hand) <= ties[1].distanceToSqr(hand) ? ties[0] : ties[1];
                    state.strands.add(strand(level, pos, tie, hand, 1.0));
                }
            }
        }
    }

    /**
     * Whether {@code stack}'s wire was started at the stack of poles {@code pos} tops: drawn from the crossarm it will be
     * tied at, the top's (WireCoilItem.use), so from a pole set on the one it was started at since, not from that one.
     */
    private static boolean startedHere(ItemStack stack, Level level, BlockPos pos) {
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        if (start == null || !start.dimension().equals(level.dimension())) {
            return false;
        }
        BlockPos from = start.pos();
        return from.getX() == pos.getX() && from.getZ() == pos.getZ() && from.getY() <= pos.getY() && WireCoilItem.top(level, from).equals(pos);
    }

    /** The wire from {@code a} to {@code b}, as far as {@code upTo} of the way along, as points from the pole's block. */
    private static Strand strand(Level level, BlockPos pos, Vec3 a, Vec3 b, double upTo) {
        int steps = Math.max(3, (int) Math.ceil(a.distanceTo(b) * upTo * 2));
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3[] points = new Vec3[steps + 1];
        long[] blocks = new long[steps + 1];
        for (int i = 0; i <= steps; i++) {
            Vec3 point = WireSpans.at(a, b, upTo * i / steps);
            points[i] = point.subtract(origin);
            blocks[i] = BlockPos.containing(point).asLong();
        }
        return section(points, blocks, LineLight.along(level, blocks));
    }

    /**
     * A square cord a pixel thick through {@code points}: at each, its section square to the way the cord runs there
     * (the line from the point before to the point after), one side level - so the cord does not twist as it droops.
     * The blocks the points lie in and the light there go with it as they are. Public for tests.
     */
    public static Strand section(Vec3[] points, long[] blocks, int[] lights) {
        int n = points.length;
        float[] corners = new float[n * 12];
        float[] normals = new float[n * 12];
        for (int i = 0; i < n; i++) {
            Vec3 along = points[Math.min(n - 1, i + 1)].subtract(points[Math.max(0, i - 1)]).normalize();
            Vec3 side = along.cross(new Vec3(0, 1, 0));
            side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
            Vec3 up = side.cross(along).normalize();
            for (int k = 0; k < 4; k++) {
                int at = (i * 4 + k) * 3;
                Vec3 corner = points[i].add(side.scale(CORNERS[k][0] * HALF)).add(up.scale(CORNERS[k][1] * HALF));
                corners[at] = (float) corner.x;
                corners[at + 1] = (float) corner.y;
                corners[at + 2] = (float) corner.z;
                Vec3 normal = side.scale(NORMALS[k][0]).add(up.scale(NORMALS[k][1]));
                normals[at] = (float) normal.x;
                normals[at + 1] = (float) normal.y;
                normals[at + 2] = (float) normal.z;
            }
        }
        return new Strand(corners, normals, blocks, lights);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.strands.isEmpty()) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (p, buffer) -> {
            for (Strand strand : state.strands) {
                cord(p, buffer, strand);
            }
        });
    }

    /**
     * A strand's cord, each face of it to a column of its texture, from its section worked out before. Each face's corners
     * go round anticlockwise seen from outside, the way it looks: the entity pipeline draws both sides of a face and
     * lights its back as if it looked the other way, so a face wound the other way round was lit as the face across the
     * cord - the top dark, the bottom bright (wound so from the first cords until 2026-12-06). Public for tests.
     */
    public static void cord(PoseStack.Pose pose, VertexConsumer buffer, Strand strand) {
        float[] corners = strand.corners();
        float[] normals = strand.normals();
        int[] lights = strand.lights();
        for (int i = 0; i < strand.points() - 1; i++) {
            for (int k = 0; k < 4; k++) {
                int next = (k + 1) % 4;
                float u0 = k / 4.0F;
                float u1 = (k + 1) / 4.0F;
                int face = (i * 4 + k) * 3;
                float nx = normals[face];
                float ny = normals[face + 1];
                float nz = normals[face + 2];
                vertex(pose, buffer, corners, (i * 4 + next) * 3, u1, 0, lights[i], nx, ny, nz);
                vertex(pose, buffer, corners, (i * 4 + k) * 3, u0, 0, lights[i], nx, ny, nz);
                vertex(pose, buffer, corners, ((i + 1) * 4 + k) * 3, u0, 1, lights[i + 1], nx, ny, nz);
                vertex(pose, buffer, corners, ((i + 1) * 4 + next) * 3, u1, 1, lights[i + 1], nx, ny, nz);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] corners, int at, float u, float v, int light,
            float nx, float ny, float nz) {
        buffer.addVertex(pose, corners[at], corners[at + 1], corners[at + 2]).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** Wires are tied at and paid out from a stack's top: a lower block with none - two of every pole's three - has nothing to draw. */
    private static boolean bare(UtilityPoleBlockEntity pole) {
        BlockState state = pole.getBlockState();
        return state.hasProperty(dev.nooktech.wire.UtilityPoleBlock.TOP) && !state.getValue(dev.nooktech.wire.UtilityPoleBlock.TOP) && pole.wires().isEmpty();
    }

    @Override
    public boolean shouldRender(UtilityPoleBlockEntity pole, Vec3 camera) {
        return !bare(pole) && BlockEntityRenderer.super.shouldRender(pole, camera);
    }

    /** Drawn well off its own block, the wires must not be culled with it. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** Seen from as far as a block is. */
    @Override
    public int getViewDistance() {
        return 128;
    }

    /** Its wires' whole spans and droop, and a player paying a wire out from it: culled by these alone. */
    @Override
    public AABB getRenderBoundingBox(UtilityPoleBlockEntity pole) {
        BlockPos pos = pole.getBlockPos();
        AABB box = new AABB(pos);
        if (bare(pole)) {
            return box;
        }
        for (BlockPos to : pole.wires()) {
            box = box.minmax(WireSpans.bounds(pos, to));
        }
        if (pole.getLevel() instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), client, pos) || startedHere(player.getOffhandItem(), client, pos)) {
                    box = box.minmax(player.getBoundingBox().inflate(1));
                }
            }
        }
        return box;
    }
}
