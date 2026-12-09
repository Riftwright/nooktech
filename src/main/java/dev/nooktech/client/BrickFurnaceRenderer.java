package dev.nooktech.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.machine.Facing;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.steel.BrickFurnaceBlock;
import dev.nooktech.steel.BrickFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.FurnacePorts;
import dev.nookworks.machine.MachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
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
 * A brick furnace's steelwork, drawn over its bricks while it stands built ({@link BrickFurnaceBlock#FORMED}) - so the
 * last brick laid snaps it on, and it reads as a Coke Oven or a Blast Furnace from across a field, not as a box of
 * bricks (DECISIONS: built structures are one machine, not stacked casing). Its parts and where they stand are
 * tools/gen_models_furnace.py's, drawn in the structure's own pixels facing south and turned with the controller, as the
 * add-on's moving parts are.
 * <p>
 * Its models are sorted by where they stand - each face and each corner at each course, and the roof - and each is lit
 * by the air just out from it, not by the controller's light: a controller is a solid block, its own light the fire's
 * glow at its door, and an upper course or a side in the shade would have been drawn as lit as the door. What glows while
 * the furnace works (the seam round the oven's lid, the furnace's charge burning in its throat, its tuyeres' sights) is
 * drawn then at full light. Baked models, so drawing it costs what a few blocks' faces do.
 * <p>
 * What has no room is left out, course by course ({@link BrickStructure#room}): a face with solid blocks all along it is
 * not drawn into them, and a face against another built furnace's brickwork leaves out its corners too - two furnaces
 * side by side drew their angles in the same place and both flickered. A face with any of its width open is drawn whole,
 * a piece before a block standing into it: left out for one block before its middle, it left the pieces either side of
 * that block floating. A face's glow goes with the course it is on. Worked out once a game tick, not every frame. The
 * Coke Oven's lid boss and bail, standing up off its roof, are left out under a block set on the roof's middle (a hopper
 * charging it).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BrickFurnaceRenderer implements BlockEntityRenderer<BrickFurnaceBlockEntity, BrickFurnaceRenderer.State> {
    /** Where on its brickwork a model of the steelwork stands, and so where its light is taken (gen_models_furnace.py's SIDES). */
    private enum Side {
        FRONT, BACK, LEFT, RIGHT, FRONT_LEFT, FRONT_RIGHT, BACK_LEFT, BACK_RIGHT;

        final String id = this.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** {@link Side}'s values, asked for each model every frame: one array, not a copy each time. */
    private static final Side[] SIDES = Side.values();

    /** What glows, by the face it is on or the roof (gen_models_furnace.py's GLOW_SIDES): the roof's, then the faces' in {@link Side}'s order. */
    private static final List<String> GLOWS = List.of("top", "front", "back", "left", "right");
    /**
     * The course what glows on a face stands on: the tuyeres' sights, in their stocks on the bottom course
     * (gen_models_furnace.py holds every face's glow to it), left out with that course's steelwork.
     */
    private static final int GLOW_COURSE = 0;
    private static final Map<BrickStructure, Steelwork> STEELWORK = new EnumMap<>(BrickStructure.class);
    private static final int[] NO_TINTS = new int[0];

    static {
        for (BrickStructure structure : BrickStructure.values()) {
            STEELWORK.put(structure, new Steelwork(structure));
        }
    }

    /**
     * One furnace's models: the faces' and corners' by course, then by side; the roof's; what stands up off the roof's
     * middle (the Coke Oven's lid boss and bail; none for the Blast Furnace); what glows.
     */
    private record Steelwork(List<List<StandaloneModelKey<BlockStateModelPart>>> courses, StandaloneModelKey<BlockStateModelPart> top,
            @Nullable StandaloneModelKey<BlockStateModelPart> lid, List<StandaloneModelKey<BlockStateModelPart>> glows,
            @Nullable List<CokeSide> cokeSides) {
        Steelwork(BrickStructure structure) {
            this(courses(structure), key(structure, "top"), structure == BrickStructure.COKE_OVEN ? key(structure, "top_lid") : null,
                    GLOWS.stream().map(side -> key(structure, "glow_" + side)).toList(),
                    structure == BrickStructure.COKE_OVEN ? List.of(new CokeSide(structure, Side.LEFT), new CokeSide(structure, Side.RIGHT)) : null);
        }

        private static List<List<StandaloneModelKey<BlockStateModelPart>>> courses(BrickStructure structure) {
            List<List<StandaloneModelKey<BlockStateModelPart>>> courses = new ArrayList<>();
            for (int course = 0; course < structure.height; course++) {
                int at = course;
                courses.add(java.util.Arrays.stream(Side.values()).map(side -> key(structure, side.id + "_" + at)).toList());
            }
            return courses;
        }

        private static StandaloneModelKey<BlockStateModelPart> key(BrickStructure structure, String part) {
            String name = "block/furnace_dressing/" + structure.name().toLowerCase(java.util.Locale.ROOT) + "_" + part;
            return new StandaloneModelKey<>(() -> NookTech.MODID + ":" + name);
        }

        List<StandaloneModelKey<BlockStateModelPart>> all() {
            List<StandaloneModelKey<BlockStateModelPart>> all = new ArrayList<>();
            this.courses.forEach(all::addAll);
            all.add(this.top);
            if (this.lid != null) {
                all.add(this.lid);
            }
            all.addAll(this.glows);
            if (this.cokeSides != null) {
                for (CokeSide side : this.cokeSides) {
                    all.addAll(side.stay());
                    all.addAll(side.doorway());
                    all.add(side.door());
                    all.add(side.opening());
                }
            }
            return all;
        }
    }

    /**
     * A Coke Oven's side's models drawn by the renderer by what stands against it (gen_models_furnace.py's coke_side): its
     * middle buckstay, course by course, while no Coke Pusher works the oven; with one, the doorway each side has - two
     * buckstays and a lintel - and on the side opposite the pusher its door, lifted for a push; behind either door, while
     * it is open, the chamber glowing. {@code side} is LEFT or RIGHT: LEFT the side clockwise of the front (FurnacePorts' +1).
     */
    private record CokeSide(Side side, List<StandaloneModelKey<BlockStateModelPart>> stay, List<StandaloneModelKey<BlockStateModelPart>> doorway,
            StandaloneModelKey<BlockStateModelPart> door, StandaloneModelKey<BlockStateModelPart> opening) {
        CokeSide(BrickStructure structure, Side side) {
            this(side, java.util.stream.IntStream.range(0, structure.height).mapToObj(c -> Steelwork.key(structure, side.id + "_" + c + "_stay")).toList(),
                    java.util.stream.IntStream.range(0, structure.height).mapToObj(c -> Steelwork.key(structure, side.id + "_" + c + "_doorway")).toList(),
                    Steelwork.key(structure, side.id + "_" + FurnacePorts.CHAMBER + "_door"),
                    Steelwork.key(structure, side.id + "_" + FurnacePorts.CHAMBER + "_opening"));
        }

        /** FurnacePorts' side of it: +1 for LEFT. */
        int x() {
            return this.side == Side.LEFT ? 1 : -1;
        }
    }

    /**
     * How far open a push has the Coke Oven's doors {@code t} ticks into it (CokeOvenBlockEntity#PUSH_TICKS): drawn out
     * and up over its first {@link #DOOR_MOVES} ticks, held open while the ram is in, let down again at its end.
     */
    static float doorsOpen(float t) {
        if (t < 0 || t >= CokeOvenBlockEntity.PUSH_TICKS) {
            return 0;
        }
        float shut = CokeOvenBlockEntity.PUSH_TICKS - DOOR_MOVES;
        float f = t < DOOR_MOVES ? t / DOOR_MOVES : t > shut ? 1 - (t - shut) / DOOR_MOVES : 1;
        return net.minecraft.util.Mth.smoothstep(Math.clamp(f, 0, 1));
    }

    /** The ticks the doors take to open, and to shut. */
    static final float DOOR_MOVES = 8;
    /** How far a door is drawn out from the brick before it is lifted, and how high it is lifted, in pixels. */
    private static final float DOOR_OUT = 1.5F;
    private static final float DOOR_LIFT = 14;

    @SubscribeEvent
    static void models(ModelEvent.RegisterStandalone event) {
        for (Steelwork work : STEELWORK.values()) {
            for (var key : work.all()) {
                event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(NookTech.id(key.getName().substring(NookTech.MODID.length() + 1))));
            }
        }
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, renderers -> {
            TecRenderers.blockEntity(renderers, TecBlockEntities.COKE_OVEN.get(), BrickFurnaceRenderer::new);
            TecRenderers.blockEntity(renderers, TecBlockEntities.BLAST_FURNACE.get(), BrickFurnaceRenderer::new);
        });
    }

    public static final class State extends BlockEntityRenderState {
        /** The furnace standing built, or null: nothing drawn. */
        @Nullable BrickStructure structure;
        Direction facing = Direction.SOUTH;
        boolean running;
        /** Each model's light, by course then {@link Side}; the roof's. */
        int[] light = new int[0];
        int topLight;
        /** The models left out for want of room, a bit each by course then {@link Side}. */
        long hidden;
        /** Whether what stands up off the roof's middle has air to stand in. */
        boolean lid;
        /** The Coke Oven's pusher's side (FurnacePorts' +1 or -1), or 0 for none working it. */
        int pusher;
        /** How far open its doors are for a push, 0 to 1, and how far in the ram is, 0 to 1. */
        float doors;
        float ram;
    }

    /**
     * Each furnace's models left out, as last worked out: a render state is made fresh every frame, and against another
     * furnace each face's room is a few searches of a hundred blocks for its controller. Held weakly, so a furnace unloaded
     * is forgotten with it.
     */
    private final Map<BrickFurnaceBlockEntity, LeftOut> leftOut = new WeakHashMap<>();

    /** A furnace's models left out ({@link State#hidden}), worked out on game tick {@code tick} for it facing {@code front}. */
    private record LeftOut(long tick, Direction front, long hidden) {}

    BrickFurnaceRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BrickFurnaceBlockEntity furnace, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(furnace, state, partialTicks, camera, breakProgress);
        BlockState block = furnace.getBlockState();
        Level level = furnace.getLevel();
        state.structure = null;
        if (level == null || !block.hasProperty(BrickFurnaceBlock.FORMED) || !block.getValue(BrickFurnaceBlock.FORMED)) {
            return;
        }
        BrickStructure structure = furnace.structure();
        Direction front = TecMachineBlock.front(block);
        state.structure = structure;
        state.facing = front;
        state.running = block.getValue(MachineBlockEntity.RUNNING);
        int sides = SIDES.length;
        if (state.light.length != structure.height * sides) {
            state.light = new int[structure.height * sides];
        }
        // the air just out from the middle of each face at each course; a corner, the brighter of its two faces
        BlockPos middle = BrickStructure.at(furnace.getBlockPos(), front, 0, 0, 1);
        Direction back = front.getOpposite();
        Direction left = front.getClockWise();
        Direction right = front.getCounterClockWise();
        for (int course = 0; course < structure.height; course++) {
            BlockPos at = middle.above(course);
            int f = light(level, at.relative(front, 2));
            int b = light(level, at.relative(back, 2));
            int l = light(level, at.relative(left, 2));
            int r = light(level, at.relative(right, 2));
            int[] row = {f, b, l, r, LightCoordsUtil.max(f, l), LightCoordsUtil.max(f, r), LightCoordsUtil.max(b, l), LightCoordsUtil.max(b, r)};
            System.arraycopy(row, 0, state.light, course * sides, sides);
        }
        state.hidden = this.hidden(furnace, level, structure, front);
        BlockPos overRoof = middle.above(structure.height);
        state.topLight = light(level, overRoof);
        state.lid = level.getBlockState(overRoof).isAir();
        state.pusher = 0;
        state.doors = 0;
        state.ram = 0;
        if (furnace instanceof CokeOvenBlockEntity oven) {
            state.pusher = FurnacePorts.pusherSide(level, furnace.getBlockPos(), front);
            float t = level.getGameTime() - oven.doorsAt() + partialTicks;
            if (state.pusher != 0 && state.pusher == oven.doorsSide()) {
                state.doors = doorsOpen(t);
                state.ram = CokePusherRenderer.stroke(t);
            }
        }
    }

    /** Each face's two corners, faces in {@link Side}'s order (front, back, left, right). */
    private static final Side[][] CORNERS = {{Side.FRONT_LEFT, Side.FRONT_RIGHT}, {Side.BACK_LEFT, Side.BACK_RIGHT},
            {Side.FRONT_LEFT, Side.BACK_LEFT}, {Side.FRONT_RIGHT, Side.BACK_RIGHT}};

    /**
     * The models of {@code furnace} left out for want of room, a bit each by course then {@link Side}: worked out again at
     * most once a game tick (what stands round it changes no faster, and a block set shows on the next), or when it is
     * turned.
     */
    private long hidden(BrickFurnaceBlockEntity furnace, Level level, BrickStructure structure, Direction front) {
        long tick = level.getGameTime();
        LeftOut known = this.leftOut.get(furnace);
        if (known != null && known.tick() == tick && known.front() == front) {
            return known.hidden();
        }
        // the faces in Side's order: front, back, left, right
        Direction[] faces = {front, front.getOpposite(), front.getClockWise(), front.getCounterClockWise()};
        int sides = SIDES.length;
        long hidden = 0;
        for (int course = 0; course < structure.height; course++) {
            for (int face = 0; face < faces.length; face++) {
                BrickStructure.Room room = BrickStructure.room(level, furnace.getBlockPos(), front, faces[face], course);
                if (room == BrickStructure.Room.OPEN) {
                    continue;
                }
                hidden |= 1L << course * sides + face;
                if (room == BrickStructure.Room.FURNACE) {
                    for (Side corner : CORNERS[face]) {
                        hidden |= 1L << course * sides + corner.ordinal();
                    }
                }
            }
        }
        this.leftOut.put(furnace, new LeftOut(tick, front, hidden));
        return hidden;
    }

    /** Whether the model at {@code side} on course {@code course} is left out. */
    private static boolean hidden(State state, int course, Side side) {
        return (state.hidden & 1L << course * SIDES.length + side.ordinal()) != 0;
    }

    private static int light(Level level, BlockPos pos) {
        return LightCoordsUtil.getLightCoords(level, pos);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.structure == null) {
            return;
        }
        Steelwork work = STEELWORK.get(state.structure);
        var models = Minecraft.getInstance().getModelManager();
        pose.pushPose();
        // drawn facing south in the structure's own pixels: turned with the controller about its middle, then from the
        // controller's block to the structure's corner - a block to its left, two behind it
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-Facing.yaw(state.facing)));
        pose.translate(-1.5F, 0.0F, -2.5F);
        for (int course = 0; course < work.courses().size(); course++) {
            List<StandaloneModelKey<BlockStateModelPart>> row = work.courses().get(course);
            for (Side side : SIDES) {
                if (!hidden(state, course, side)) {
                    part(models.getStandaloneModel(row.get(side.ordinal())), state.light[course * SIDES.length + side.ordinal()], pose, collector);
                }
            }
        }
        if (work.cokeSides() != null) {
            this.cokeSides(work.cokeSides(), state, models, pose, collector);
        }
        part(models.getStandaloneModel(work.top()), state.topLight, pose, collector);
        if (work.lid() != null && state.lid) {
            part(models.getStandaloneModel(work.lid()), state.topLight, pose, collector);
        }
        if (state.running) {
            for (int i = 0; i < work.glows().size(); i++) {
                // a face's glow (after the roof's) goes with the steelwork it is set in: no sight lit where its stock is not
                if (i > 0 && hidden(state, GLOW_COURSE, SIDES[i - 1])) {
                    continue;
                }
                part(models.getStandaloneModel(work.glows().get(i)), LightCoordsUtil.FULL_BRIGHT, pose, collector);
            }
        }
        pose.popPose();
    }

    /**
     * A Coke Oven's sides: each its middle buckstay while no pusher works it; with one, each its doorway, the side opposite
     * the pusher its door - drawn out and lifted while a push has it open - and behind an open door, or the ram's head gone
     * in, the chamber glowing at full light. Course by course, each left out as its course's steelwork is.
     */
    private void cokeSides(List<CokeSide> sides, State state, net.minecraft.client.resources.model.ModelManager models, PoseStack pose,
            SubmitNodeCollector collector) {
        int chamber = FurnacePorts.CHAMBER;
        for (CokeSide side : sides) {
            for (int course = 0; course < side.stay().size(); course++) {
                if (hidden(state, course, side.side())) {
                    continue;
                }
                int light = state.light[course * SIDES.length + side.side().ordinal()];
                part(models.getStandaloneModel((state.pusher == 0 ? side.stay() : side.doorway()).get(course)), light, pose, collector);
                if (state.pusher == 0 || course != chamber) {
                    continue;
                }
                boolean doorSide = side.x() == -state.pusher;
                if (doorSide) {
                    pose.pushPose();
                    // out from the brick, then up: the left side's out is toward -x in the structure's pixels
                    float out = Math.min(1, state.doors * 4) * DOOR_OUT * (side.side() == Side.LEFT ? -1 : 1);
                    float up = Math.clamp((state.doors - 0.25F) / 0.75F, 0, 1) * DOOR_LIFT;
                    pose.translate(out / 16.0F, up / 16.0F, 0.0F);
                    part(models.getStandaloneModel(side.door()), light, pose, collector);
                    pose.popPose();
                }
                if (doorSide ? state.doors > 0.2F : state.ram > 0.05F) {
                    part(models.getStandaloneModel(side.opening()), LightCoordsUtil.FULL_BRIGHT, pose, collector);
                }
            }
        }
    }

    private static void part(@Nullable BlockStateModelPart part, int light, PoseStack pose, SubmitNodeCollector collector) {
        if (part != null) {
            collector.submitMultiLayerBlockModel(pose, List.of(part), false, NO_TINTS, light, OverlayTexture.NO_OVERLAY, 0);
        }
    }

    /** The whole furnace and its steelwork, so it is drawn wherever any of it is in view; one block while it is not built. */
    @Override
    public AABB getRenderBoundingBox(BrickFurnaceBlockEntity furnace) {
        BlockState block = furnace.getBlockState();
        if (!block.hasProperty(BrickFurnaceBlock.FORMED) || !block.getValue(BrickFurnaceBlock.FORMED)) {
            return new AABB(furnace.getBlockPos());
        }
        return furnace.structure().bounds(furnace.getBlockPos(), TecMachineBlock.front(block));
    }

    /**
     * Drawn whatever section its own block is in: the game files a block entity in its block's section and draws it only
     * while that section is in view, the box above tested only after - so the whole steelwork went while its controller's
     * section was culled, the rest in plain view (U8-1). Drawn so, it is still culled by the box.
     */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** Seen from as far as a big build is worth seeing. */
    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRender(BrickFurnaceBlockEntity furnace, Vec3 camera) {
        return this.getRenderBoundingBox(furnace).getCenter().closerThan(camera, this.getViewDistance());
    }
}
