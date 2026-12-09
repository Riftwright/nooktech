package dev.nooktech.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.ropeway.RopewayLine;
import dev.nooktech.ropeway.RopewayNode;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import dev.nooktech.ropeway.RopewayTowerBlock;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A ropeway's node drawn beyond its block model: the two ropes of each of its cables, from it to the cable's middle (the
 * far node draws the other half, so a cable shows whichever end the client has loaded) - the zipline's wire rope
 * (ZiplineRenderer#rope), sagging as a gondola rides it; at a station the bull wheel lying flat on top, turning while its
 * line runs (models/item/ropeway_station_wheel); at a tower's top the crossarm and its two sheaves, turned square to the
 * line along the bisector of its two cables (models/item/ropeway_tower_arm). While a player holds the Wire Rope started
 * here, a rope is drawn from it to their hand. Never culled with its block, and seen as far as a cable reaches beyond it.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class RopewayRenderer<T extends BlockEntity & RopewayNode> implements BlockEntityRenderer<T, RopewayRenderer.State> {
    static final StandaloneModelKey<BlockStateModelPart> WHEEL = new StandaloneModelKey<>(() -> NookTech.MODID + ":ropeway_station_wheel");
    static final StandaloneModelKey<BlockStateModelPart> ARM = new StandaloneModelKey<>(() -> NookTech.MODID + ":ropeway_tower_arm");
    private static final int RELIGHT = 20;
    private static final double LAY = 3.0 / 16;
    private static final int[] NO_TINTS = new int[0];

    record Strand(Vec3[] points, int[] lights) {}

    public static final class State extends BlockEntityRenderState {
        final List<Strand> strands = new ArrayList<>();
        boolean station;
        boolean top;
        float wheel;
        /** The crossarm's turn round the vertical (radians), and how far it is drawn out where the line turns. */
        float armAngle;
        float armStretch = 1.0F;
    }

    private record Drawn(List<BlockPos> links, long lit, List<Strand> strands) {}

    private final Map<T, Drawn> drawn = new WeakHashMap<>();

    RopewayRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        event.register(WHEEL, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/ropeway_station_wheel")));
        event.register(ARM, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id("item/ropeway_tower_arm")));
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, renderers -> {
            TecRenderers.blockEntity(renderers, TecBlockEntities.ROPEWAY_STATION.get(), RopewayRenderer::new);
            TecRenderers.blockEntity(renderers, TecBlockEntities.ROPEWAY_TOWER.get(), RopewayRenderer::new);
        });
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T node, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(node, state, partialTicks, camera, breakProgress);
        state.strands.clear();
        Level level = node.getLevel();
        if (level == null) {
            return;
        }
        state.station = node.station();
        state.top = node.station() || node.getBlockState().getOptionalValue(RopewayTowerBlock.TOP).orElse(true);
        if (node instanceof RopewayStationBlockEntity station) {
            state.wheel = station.wheelAngle(partialTicks);
        }
        BlockPos pos = node.getBlockPos();
        Vec3 here = node.centre();
        List<Vec3> links = new ArrayList<>();
        for (BlockPos far : node.links()) {
            links.add(centreOf(level, far));
        }
        if (!node.station() && state.top) {
            Vec3 rope = RopewayLine.ropesAt(here, links)[0];
            Vec3 right = rope.subtract(here);
            state.armAngle = (float) Math.atan2(-right.z, right.x);
            state.armStretch = (float) Math.max(1.0, right.horizontalDistance() / RopewayLine.GAUGE);
        }
        List<BlockPos> cables = List.copyOf(node.links());
        long now = level.getGameTime();
        Drawn last = this.drawn.get(node);
        if (last == null || !last.links().equals(cables) || now - last.lit() >= RELIGHT || now < last.lit()) {
            List<Strand> strands = new ArrayList<>();
            Vec3[] mine = RopewayLine.ropesAt(here, links);
            for (int i = 0; i < cables.size(); i++) {
                Vec3 there = links.get(i);
                Vec3[] theirs = farRopes(level, cables.get(i), there, here);
                for (Vec3 a : mine) {
                    int side = RopewayLine.side(here, there, a);
                    Vec3 b = RopewayLine.side(here, there, theirs[0]) == side ? theirs[0] : theirs[1];
                    strands.add(strand(level, pos, a, b, 0.5));
                }
            }
            last = new Drawn(cables, now, strands);
            this.drawn.put(node, last);
        }
        state.strands.addAll(last.strands());
        if (level instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), level, pos) || startedHere(player.getOffhandItem(), level, pos)) {
                    state.strands.add(strand(level, pos, here, player.getRopeHoldPosition(partialTicks), 1.0));
                }
            }
        }
    }

    /** Where the ropes meet over the node at {@code far}: read from it where the client has it, else as a tower's. */
    private static Vec3 centreOf(Level level, BlockPos far) {
        return level.isLoaded(far) && level.getBlockEntity(far) instanceof RopewayNode node ? node.centre() : RopewayLine.centre(far, false);
    }

    /** The two ropes over the node at {@code far} (centre {@code there}), from its own cables where the client has it. */
    private static Vec3[] farRopes(Level level, BlockPos far, Vec3 there, Vec3 here) {
        if (level.isLoaded(far) && level.getBlockEntity(far) instanceof RopewayNode node) {
            List<Vec3> links = new ArrayList<>();
            for (BlockPos link : node.links()) {
                links.add(centreOf(level, link));
            }
            if (!links.isEmpty()) {
                return RopewayLine.ropesAt(there, links);
            }
        }
        return RopewayLine.ropesAt(there, List.of(here));
    }

    private static boolean startedHere(ItemStack stack, Level level, BlockPos pos) {
        GlobalPos start = stack.get(TecComponents.WIRE_START.get());
        return start != null && start.pos().equals(pos) && start.dimension().equals(level.dimension())
                && stack.getItem() instanceof dev.nooktech.zipline.ZiplineCableItem;
    }

    private static Strand strand(Level level, BlockPos pos, Vec3 a, Vec3 b, double upTo) {
        int steps = Math.max(2, (int) Math.ceil(a.distanceTo(b) * upTo / LAY));
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Vec3[] points = new Vec3[steps + 1];
        int[] lights = new int[steps + 1];
        for (int i = 0; i <= steps; i++) {
            Vec3 point = ZiplineAnchorBlockEntity.at(a, b, upTo * i / steps);
            points[i] = point.subtract(origin);
            BlockPos at = BlockPos.containing(point);
            lights[i] = LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at));
        }
        return new Strand(points, lights);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var models = Minecraft.getInstance().getModelManager();
        if (state.station) {
            BlockStateModelPart wheel = models.getStandaloneModel(WHEEL);
            if (wheel != null) {
                pose.pushPose();
                pose.translate(0.5F, (float) RopewayLine.STATION_TIE, 0.5F);
                pose.rotate(Axis.YP.rotationDegrees(-state.wheel));
                pose.translate(-0.5F, -0.5F, -0.5F);
                collector.submitMultiLayerBlockModel(pose, List.of(wheel), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        } else if (state.top) {
            BlockStateModelPart arm = models.getStandaloneModel(ARM);
            if (arm != null) {
                pose.pushPose();
                pose.translate(0.5F, (float) RopewayLine.TOWER_TIE, 0.5F);
                pose.rotate(Axis.YP.rotation(state.armAngle));
                pose.scale(state.armStretch, 1.0F, 1.0F);
                pose.translate(-0.5F, -0.5F, -0.5F);
                collector.submitMultiLayerBlockModel(pose, List.of(arm), false, NO_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
        if (state.strands.isEmpty()) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(ZiplineRenderer.TEXTURE), (p, buffer) -> {
            for (Strand strand : state.strands) {
                ZiplineRenderer.rope(p, buffer, strand.points(), strand.lights());
            }
        });
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 64 + RopewayLine.REACH;
    }

    /** Its ropes' halves and their sag, its wheel or crossarm, and a player paying a cable out from it: culled by these alone. */
    @Override
    public AABB getRenderBoundingBox(T node) {
        BlockPos pos = node.getBlockPos();
        Vec3 here = node.centre();
        AABB box = new AABB(pos).expandTowards(0, RopewayLine.STATION_TIE, 0).inflate(1.0);
        for (BlockPos far : node.links()) {
            Vec3 there = RopewayLine.centre(far, false);
            box = box.minmax(new AABB(here, here.lerp(there, 0.5)).inflate(1.5));
        }
        if (node.getLevel() instanceof ClientLevel client) {
            for (Player player : client.players()) {
                if (startedHere(player.getMainHandItem(), client, pos) || startedHere(player.getOffhandItem(), client, pos)) {
                    box = box.minmax(player.getBoundingBox().inflate(1));
                }
            }
        }
        return box;
    }
}
