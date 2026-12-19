package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.afterTest;
import static dev.nooktech.gametest.TecGameTests.check;
import static dev.nooktech.gametest.TecGameTests.countIn;
import static dev.nooktech.gametest.TecGameTests.place;
import static dev.nooktech.gametest.TecGameTests.test;
import static dev.nooktech.gametest.TecGameTests.testAlone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import dev.nooktech.NookTech;
import dev.nooktech.TecServerConfig;
import dev.nooktech.conveyor.ConveyorBeltBlock;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.deco.SteelLadderBlock;
import dev.nooktech.kinetic.KineticHooks;
import dev.nooktech.kinetic.MotorDrive;
import dev.nooktech.kinetic.Motors;
import dev.nooktech.kinetic.Spin;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.FaceMode;
import dev.nooktech.power.LargeBatteryBlock;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nookworks.block.MotorBlock;
import dev.nookworks.drive.BeltKind;
import dev.nookworks.drive.Belts;
import dev.nookworks.drive.DriveWheelBlock;
import dev.nookworks.drive.DriveWheelBlockEntity;
import dev.nookworks.machine.MotorBlockEntity;
import dev.nookworks.oil.OilPressBlockEntity;
import dev.nookworks.registry.ModBlocks;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What the user's test run of 2026-11-08 found, fixed or built, each held here: an Electric Sifter set into the ground
 * hides no face of the ground round it (and no add-on block hides a face its model leaves open); the Reinforced Machine
 * Chassis set down as a block; a Drive Wheel on a running belt's drum turning with it; the Large Battery's terminals where
 * a cable meets them; the Steel Ladder's top at a catwalk and over a roof's edge; a Conveyor Belt run longer than 64 by
 * the server's setting; Dispensers pouring and drawing the add-on's liquids.
 */
final class PlayFixTests {
    static void register() {
        test("an_electric_sifter_set_into_the_ground_hides_none_of_it", PlayFixTests::buriedSifter);
        test("no_block_hides_a_neighbours_face_its_model_leaves_open", PlayFixTests::occludingFacesClosed);
        test("the_reinforced_machine_chassis_is_set_down_as_its_open_frame", PlayFixTests::chassis);
        test("kinetic_a_drive_wheel_on_a_running_belts_drum_turns_with_it", 300, PlayFixTests::wheelOnDrum);
        test("a_large_batterys_terminals_are_where_its_cables_meet_it", PlayFixTests::largeBatteryTerminals);
        test("a_steel_ladders_top_reaches_a_catwalk_and_hooks_over_a_roof", PlayFixTests::ladderTops);
        testAlone("conveyor_a_run_past_64_turns_with_the_longest_run_raised", 400, PlayFixTests::longRun);
        test("dispensers_pour_and_draw_up_the_add_on_liquids", 200, PlayFixTests::dispensers);
    }

    // ---- 1. occlusion

    /**
     * The user's sifter in the ground (「電動ふるい機を埋めると、なぜか周りのブロックのテクスチャが消えて、地面が透ける」): with
     * dirt on every side and under it, each dirt face toward it is drawn - its lower cabinet's sides stand in from the
     * block's edge and its lid lies under its top - but for the one under it, which its foot closes; the sifter still a
     * solid block to stand on and to keep a chest under it shut.
     */
    static void buriedSifter(GameTestHelper helper) {
        BlockState sifter = TecBlocks.ELECTRIC_SIFTER.get().defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        for (Direction toward : Direction.values()) {
            // a dirt block on the sifter's side `toward`: its face toward the sifter is its toward.getOpposite()
            boolean drawn = Block.shouldRenderFace(dirt, sifter, toward.getOpposite());
            check(helper, drawn == (toward != Direction.DOWN), "the dirt " + toward + " of the sifter draws its face toward it: " + drawn);
        }
        check(helper, !sifter.isSolidRender(), "it is not taken for a whole opaque block");
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, sifter);
        BlockPos at = helper.absolutePos(pos);
        check(helper, sifter.isCollisionShapeFullBlock(helper.getLevel(), at) && sifter.isRedstoneConductor(helper.getLevel(), at),
                "solid to stand on, and a chest under it stays shut");
        helper.succeed();
    }

    /**
     * Every add-on block that hides a face of the block beside it (its face's occlusion shape) closes that face in its model:
     * nothing seen through the model reaches the block's face there - from any of its other faces, as any might be open
     * to the air. Each state's models as its blockstate applies them (variants or multipart, turned as it turns them),
     * their elements filled in a sixteenth grid (turned elements left out), and the open cells walked from the other faces.
     */
    static void occludingFacesClosed(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(NookTech.MODID) || block instanceof LiquidBlock) {
                continue;
            }
            JsonObject blockstate = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/" + id.getPath() + ".json");
            Set<String> seen = new HashSet<>();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                List<Direction> hides = new ArrayList<>();
                for (Direction face : Direction.values()) {
                    if (!state.getFaceOcclusionShape(face).isEmpty()) {
                        hides.add(face);
                    }
                }
                if (hides.isEmpty()) {
                    continue;
                }
                if (blockstate == null) {
                    wrong.add(id + " has no blockstate to read");
                    break;
                }
                List<String> models = applied(blockstate, state);
                if (!seen.add(models + " " + hides)) {
                    continue;
                }
                boolean[][][] solid = new boolean[16][16][16];
                for (String model : models) {
                    String[] parts = model.split(" ");
                    fill(solid, parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), wrong);
                }
                for (Direction face : hides) {
                    VoxelShape hidden = state.getFaceOcclusionShape(face);
                    if (open(solid, face, hidden)) {
                        wrong.add(state + " hides the " + face + " block's face, but its model is open there " + models);
                    }
                }
                checked++;
            }
        }
        check(helper, checked > 0, "some block hides a face");
        check(helper, wrong.isEmpty(), String.join(" | ", wrong.subList(0, Math.min(wrong.size(), 6))));
        helper.succeed();
    }

    /** The models {@code blockstate} applies to {@code state}, each "model x y" (its turns). */
    private static List<String> applied(JsonObject blockstate, BlockState state) {
        List<String> out = new ArrayList<>();
        if (blockstate.has("variants")) {
            for (var entry : blockstate.getAsJsonObject("variants").entrySet()) {
                if (variantMatches(entry.getKey(), state)) {
                    out.add(model(entry.getValue()));
                    break;
                }
            }
        } else {
            for (JsonElement e : blockstate.getAsJsonArray("multipart")) {
                JsonObject part = e.getAsJsonObject();
                if (!part.has("when") || when(part.getAsJsonObject("when"), state)) {
                    out.add(model(part.get("apply")));
                }
            }
        }
        return out;
    }

    private static String model(JsonElement apply) {
        JsonObject one = apply.isJsonArray() ? apply.getAsJsonArray().get(0).getAsJsonObject() : apply.getAsJsonObject();
        return one.get("model").getAsString() + " " + (one.has("x") ? one.get("x").getAsInt() : 0) + " " + (one.has("y") ? one.get("y").getAsInt() : 0);
    }

    private static boolean variantMatches(String key, BlockState state) {
        if (key.isEmpty()) {
            return true;
        }
        for (String pair : key.split(",")) {
            String[] kv = pair.split("=");
            if (!value(state, kv[0]).equals(kv[1])) {
                return false;
            }
        }
        return true;
    }

    private static boolean when(JsonObject when, BlockState state) {
        if (when.has("OR")) {
            for (JsonElement e : when.getAsJsonArray("OR")) {
                if (when(e.getAsJsonObject(), state)) {
                    return true;
                }
            }
            return false;
        }
        if (when.has("AND")) {
            for (JsonElement e : when.getAsJsonArray("AND")) {
                if (!when(e.getAsJsonObject(), state)) {
                    return false;
                }
            }
            return true;
        }
        for (var entry : when.entrySet()) {
            String has = value(state, entry.getKey());
            boolean any = false;
            for (String wanted : entry.getValue().getAsString().split("\\|")) {
                any |= wanted.equals(has);
            }
            if (!any) {
                return false;
            }
        }
        return true;
    }

    private static String value(BlockState state, String name) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? "" : name(state, property);
    }

    private static <T extends Comparable<T>> String name(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    /** Fills {@code solid} with {@code ref}'s elements (its parents' where it has none), turned {@code x} then {@code y}. */
    private static void fill(boolean[][][] solid, String ref, int x, int y, List<String> wrong) {
        JsonArray elements = elements(ref, 0);
        if (elements == null) {
            wrong.add("could not read " + ref);
            return;
        }
        for (JsonElement e : elements) {
            JsonObject element = e.getAsJsonObject();
            if (element.has("rotation") && element.getAsJsonObject("rotation").get("angle").getAsFloat() != 0) {
                continue;
            }
            JsonArray from = element.getAsJsonArray("from");
            JsonArray to = element.getAsJsonArray("to");
            int[] lo = new int[3];
            int[] hi = new int[3];
            for (int a = 0; a < 3; a++) {
                lo[a] = Math.max(0, (int) Math.round(Math.min(from.get(a).getAsDouble(), to.get(a).getAsDouble())));
                hi[a] = Math.min(16, (int) Math.round(Math.max(from.get(a).getAsDouble(), to.get(a).getAsDouble())));
            }
            for (int i = lo[0]; i < hi[0]; i++) {
                for (int j = lo[1]; j < hi[1]; j++) {
                    for (int k = lo[2]; k < hi[2]; k++) {
                        int[] cell = turned(i, j, k, x, y);
                        solid[cell[0]][cell[1]][cell[2]] = true;
                    }
                }
            }
        }
    }

    /**
     * A cell of a model turned as a blockstate turns it: x first, a quarter turn taking its north face down; then y, a
     * quarter turn taking its north face east.
     */
    private static int[] turned(int i, int j, int k, int x, int y) {
        for (int n = 0; n < Math.floorMod(x, 360) / 90; n++) {
            int nj = k;
            int nk = 15 - j;
            j = nj;
            k = nk;
        }
        for (int n = 0; n < Math.floorMod(y, 360) / 90; n++) {
            int ni = 15 - k;
            int nk = i;
            i = ni;
            k = nk;
        }
        return new int[] {i, j, k};
    }

    /** A model's elements, from it or its nearest parent that has them; a vanilla cube a whole block; null if unread. */
    private static @Nullable JsonArray elements(String ref, int depth) {
        String ns = ref.contains(":") ? ref.substring(0, ref.indexOf(':')) : "minecraft";
        String path = ref.contains(":") ? ref.substring(ref.indexOf(':') + 1) : ref;
        if (ns.equals("minecraft")) {
            if (path.startsWith("block/cube") || path.startsWith("block/orientable")) {
                JsonArray cube = new JsonArray();
                JsonObject whole = new JsonObject();
                JsonArray from = new JsonArray();
                JsonArray to = new JsonArray();
                for (int a = 0; a < 3; a++) {
                    from.add(0);
                    to.add(16);
                }
                whole.add("from", from);
                whole.add("to", to);
                cube.add(whole);
                return cube;
            }
            return path.equals("block/block") ? new JsonArray() : null;
        }
        JsonObject model = DataTests.read("/assets/" + ns + "/models/" + path + ".json");
        if (model == null || depth > 8) {
            return null;
        }
        if (model.has("elements")) {
            return model.getAsJsonArray("elements");
        }
        return model.has("parent") ? elements(model.get("parent").getAsString(), depth + 1) : new JsonArray();
    }

    /**
     * Whether the face {@code face} is open where it hides its neighbour ({@code hidden}, its occlusion shape's face): a
     * cell on that face, in the hidden part, open and reached from another face through open cells.
     */
    private static boolean open(boolean[][][] solid, Direction face, VoxelShape hidden) {
        boolean[][][] reached = new boolean[16][16][16];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (Direction other : Direction.values()) {
            if (other == face) {
                continue;
            }
            for (int[] cell : layer(other)) {
                if (!solid[cell[0]][cell[1]][cell[2]] && !reached[cell[0]][cell[1]][cell[2]]) {
                    reached[cell[0]][cell[1]][cell[2]] = true;
                    queue.add(cell);
                }
            }
        }
        int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int[] s : steps) {
                int a = c[0] + s[0];
                int b = c[1] + s[1];
                int d = c[2] + s[2];
                if (a >= 0 && a < 16 && b >= 0 && b < 16 && d >= 0 && d < 16 && !solid[a][b][d] && !reached[a][b][d]) {
                    reached[a][b][d] = true;
                    queue.add(new int[] {a, b, d});
                }
            }
        }
        for (int[] cell : layer(face)) {
            if (reached[cell[0]][cell[1]][cell[2]] && inside(hidden, cell)) {
                return true;
            }
        }
        return false;
    }

    /** The cells along a block's face. */
    private static List<int[]> layer(Direction face) {
        List<int[]> cells = new ArrayList<>();
        int axis = face.getAxis().ordinal();
        int at = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 15 : 0;
        for (int u = 0; u < 16; u++) {
            for (int v = 0; v < 16; v++) {
                int[] cell = new int[3];
                cell[axis] = at;
                cell[(axis + 1) % 3] = u;
                cell[(axis + 2) % 3] = v;
                cells.add(cell);
            }
        }
        return cells;
    }

    /** Whether the middle of {@code cell}, brought onto the face's plane, lies in the face shape {@code hidden}. */
    private static boolean inside(VoxelShape hidden, int[] cell) {
        double x = (cell[0] + 0.5) / 16;
        double y = (cell[1] + 0.5) / 16;
        double z = (cell[2] + 0.5) / 16;
        for (AABB box : hidden.toAabbs()) {
            // a face shape is flat across its own axis: only the other two are asked
            boolean inX = box.getXsize() == 0 || box.minX <= x && x <= box.maxX;
            boolean inY = box.getYsize() == 0 || box.minY <= y && y <= box.maxY;
            boolean inZ = box.getZsize() == 0 || box.minZ <= z && z <= box.maxZ;
            if (inX && inY && inZ) {
                return true;
            }
        }
        return false;
    }

    // ---- 2. the Reinforced Machine Chassis

    /**
     * Set down by hand, as Nookworks' Machine Chassis is (the user, 2026-11-08: 「機械シャーシは置けるので、強化機械シャーシも
     * 置けたら嬉しい」): its item the block's, its id kept; the block an open frame that hides nothing beside it, solid to
     * stand on, mined with a pickaxe and giving itself back, its model the one its item shows, sounding of metal. And still
     * a crafting part: its own recipes make it, the add-on's machines take it.
     */
    static void chassis(GameTestHelper helper) {
        Item item = TecItems.REINFORCED_MACHINE_CHASSIS.get();
        Block block = TecBlocks.REINFORCED_MACHINE_CHASSIS.get();
        check(helper, item instanceof BlockItem blockItem && blockItem.getBlock() == block, "its item sets the block down");
        check(helper, BuiltInRegistries.ITEM.getKey(item).equals(NookTech.id("reinforced_machine_chassis")), "its id is kept");
        ServerPlayer player = TecGameTests.serverPlayer(helper);
        BlockPos floor = new BlockPos(2, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(floor);
        Vec3 hit = Vec3.atCenterOf(at).add(0, 0.5, 0);
        check(helper, stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, at, false)))
                .consumesAction(), "it is set down");
        BlockPos pos = floor.above();
        BlockState state = helper.getBlockState(pos);
        check(helper, state.is(block), "the chassis stands there: " + state);
        check(helper, !state.canOcclude() && Block.shouldRenderFace(Blocks.STONE.defaultBlockState(), state, Direction.EAST),
                "an open frame hides no face beside it");
        check(helper, state.isCollisionShapeFullBlock(helper.getLevel(), helper.absolutePos(pos)) && state.is(BlockTags.BLOCKS_MOTION),
                "solid to stand on, as Nookworks' chassis");
        check(helper, state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.requiresCorrectToolForDrops(), "mined with a pickaxe");
        check(helper, state.getSounds().equals(java.util.Optional.of(BlockSoundSets.METAL)), "it sounds of metal");
        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(pos), null, null, ItemStack.EMPTY);
        check(helper, drops.size() == 1 && drops.getFirst().is(item), "it gives itself back: " + drops);
        JsonObject blockstate = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/reinforced_machine_chassis.json");
        JsonObject itemDef = DataTests.read("/assets/" + NookTech.MODID + "/items/reinforced_machine_chassis.json");
        check(helper, blockstate != null && itemDef != null && blockstate.toString().contains("\"" + NookTech.MODID + ":block/reinforced_machine_chassis\"")
                && itemDef.toString().contains("\"" + NookTech.MODID + ":block/reinforced_machine_chassis\""), "the block is drawn as its item shows it");
        check(helper, DataTests.read("/data/" + NookTech.MODID + "/loot_table/blocks/reinforced_machine_chassis.json") != null, "its loot table");
        JsonObject recipe = DataTests.read("/data/" + NookTech.MODID + "/recipe/reinforced_machine_chassis.json");
        check(helper, recipe != null && recipe.getAsJsonObject("result").get("id").getAsString().equals(NookTech.MODID + ":reinforced_machine_chassis"),
                "its recipe still makes it");
        JsonObject machine = DataTests.read("/data/" + NookTech.MODID + "/recipe/electric_sifter.json");
        check(helper, machine != null && machine.toString().contains(NookTech.MODID + ":reinforced_machine_chassis"), "a machine still takes it");
        helper.succeed();
    }

    // ---- 3. a Drive Wheel on a running belt's drum

    /**
     * The user's row (2026-11-08: 「モーター→コンベア→歯車　とつないだ時に歯車が回ったほうがよい。シャフトは回るわけですし」): a
     * Motor, a Conveyor Belt, and a Drive Wheel on the belt's far drum axle. The belt runs and the wheel goes round with
     * it, at the number a Shaft there turns at (the run's, through the belt's drums: Spin#belt) - its way and its speed -
     * reversed with the Motor; a rope from it to a second wheel turns that one and an Oil Press on it, the Motor paying.
     */
    static void wheelOnDrum(GameTestHelper helper) {
        MotorBlockEntity motor = motor(helper, new BlockPos(1, 1, 3), Direction.EAST);
        Motors.setTurn(motor, MotorDrive.Turn.FORWARD);
        place(helper, new BlockPos(2, 1, 3), TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, Direction.NORTH));
        ConveyorBeltBlockEntity belt = helper.getBlockEntity(new BlockPos(2, 1, 3), ConveyorBeltBlockEntity.class);
        DriveWheelBlockEntity onDrum = wheel(helper, new BlockPos(3, 1, 3));
        DriveWheelBlockEntity far = wheel(helper, new BlockPos(3, 4, 3));
        check(helper, Belts.tie(helper.getLevel(), onDrum, far, BeltKind.ROPE, null, new ItemStack(ModItems.ROPE.get())) == null,
                "the wheels are belted together");
        helper.setBlock(new BlockPos(4, 4, 3), ModOil.OIL_PRESS.get());
        OilPressBlockEntity press = helper.getBlockEntity(new BlockPos(4, 4, 3), OilPressBlockEntity.class);
        press.setItem(OilPressBlockEntity.INPUT, new ItemStack(Items.PUMPKIN_SEEDS, 4));
        int[] forward = new int[2];
        int at = motor.energyStored();
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, belt.running() && turning(onDrum) && turning(far), "the belt runs, and both wheels go round"))
                .thenExecute(() -> {
                    int spin = KineticHooks.wheelSpin(onDrum);
                    int shaft = Spin.belt(belt.facing(), Direction.EAST) * belt.speed();
                    check(helper, spin != 0 && spin == shaft && KineticHooks.wheelSpin(far) == spin,
                            "the wheels turn as a Shaft on the drum would: " + spin + " / " + KineticHooks.wheelSpin(far) + ", the shaft's " + shaft);
                    check(helper, Math.abs(spin) == Motors.speed(motor), "at the Motor's speed: " + spin);
                    forward[0] = spin;
                    forward[1] = belt.speed();
                })
                .thenWaitUntil(() -> check(helper, press.stored() == 200, "the press beyond the second wheel is turned: " + press.stored() + " mB"))
                .thenExecute(() -> {
                    check(helper, motor.energyStored() < at, "the Motor paid");
                    Motors.setTurn(motor, MotorDrive.Turn.REVERSE);
                })
                .thenWaitUntil(() -> check(helper, KineticHooks.wheelSpin(onDrum) == -forward[0] && belt.speed() == -forward[1] && turning(onDrum),
                        "the Motor reversed, the belt and the wheel turn back: " + KineticHooks.wheelSpin(onDrum) + ", the belt " + belt.speed()))
                .thenExecute(() -> helper.setBlock(new BlockPos(1, 1, 3), Blocks.AIR))
                .thenWaitUntil(() -> check(helper, !turning(onDrum) && !belt.running(), "the Motor gone, the wheel stands with the belt"))
                .thenSucceed();
    }

    private static MotorBlockEntity motor(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModOil.MOTOR.get().defaultBlockState().setValue(MotorBlock.FACING, facing));
        MotorBlockEntity motor = helper.getBlockEntity(pos, MotorBlockEntity.class);
        motor.energy().set((int) motor.energy().getCapacityAsLong());
        return motor;
    }

    private static DriveWheelBlockEntity wheel(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModOil.DRIVE_WHEEL.get().defaultBlockState().setValue(DriveWheelBlock.FACING, Direction.EAST));
        return helper.getBlockEntity(pos, DriveWheelBlockEntity.class);
    }

    private static boolean turning(DriveWheelBlockEntity wheel) {
        return wheel.getBlockState().getValue(DriveWheelBlock.TURNING);
    }

    // ---- 4. the Large Battery's terminals

    /**
     * An Energy Cable meets a Large Battery at the middle of the face of the half it is beside, and a terminal is there for
     * it on each half and each face that takes or gives power (the user, 2026-11-08: one a side on the seam of its blocks,
     * 「電気ケーブルと絶対に繋がらない」): cables beside both halves join it, and each half wears its face's terminal, its
     * copper post in the face's middle.
     */
    static void largeBatteryTerminals(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 1, 3);
        BlockState state = TecBlocks.LARGE_BATTERY.get().defaultBlockState().setValue(TecMachineBlock.FACING, Direction.SOUTH);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(LargeBatteryBlock.HALF, DoubleBlockHalf.UPPER));
        JsonObject blockstate = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/large_battery.json");
        JsonObject terminal = DataTests.read("/assets/" + NookTech.MODID + "/models/block/battery_terminal_input.json");
        JsonObject post = null;
        for (JsonElement e : terminal.getAsJsonArray("elements")) {
            if (e.getAsJsonObject().get("name").getAsString().equals("post")) {
                post = e.getAsJsonObject();
            }
        }
        check(helper, post != null && post.getAsJsonArray("from").get(1).getAsDouble() == 7 && post.getAsJsonArray("to").get(1).getAsDouble() == 9,
                "a terminal's post stands in its face's middle, where a cable meets it");
        for (Direction side : List.of(Direction.EAST, Direction.WEST, Direction.NORTH)) {
            for (BlockPos half : List.of(lower, lower.above())) {
                BlockPos cable = half.relative(side);
                place(helper, cable, ModBlocks.ENERGY_CABLE.get().defaultBlockState());
                BlockState cableState = helper.getBlockState(cable);
                check(helper, cableState.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite())),
                        "a cable " + side + " of the " + helper.getBlockState(half).getValue(LargeBatteryBlock.HALF) + " half joins it");
                BlockState there = helper.getBlockState(half);
                FaceMode mode = BatteryBlock.mode(there, side);
                List<String> models = applied(blockstate, there);
                String wanted = NookTech.MODID + ":block/battery_terminal_" + mode.getSerializedName() + " 0 " + yFor(side);
                check(helper, models.contains(wanted), there.getValue(LargeBatteryBlock.HALF) + " half, " + side + ": its terminal there ("
                        + wanted + "), among " + models);
            }
        }
        helper.succeed();
    }

    /** The blockstate's y turn that takes a model's north face to {@code side}. */
    private static int yFor(Direction side) {
        return switch (side) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    // ---- 5. the Steel Ladder's top

    /**
     * Up the side of three stacked blocks (the user's sketch), the topmost ladder hooks over the roof's edge; the ladders
     * under it are plain. A catwalk set on the roof turns its top to reach the catwalk's deck; taken away, the hook again.
     * The wall going on up, or a block over the ladder, and it is plain. Whatever its top, its shape is the plain ladder's,
     * so nothing of the hook is in a climber's way; and the hook and the reach are drawn as such (its models): the hook six
     * pixels over the roof (the user, 2026-11-12: at ten and three quarters too large), every corner of its bends inside a
     * straight piece or on its edge, so the outline turns at each bend without a step or a gap.
     */
    static void ladderTops(GameTestHelper helper) {
        BlockState ladder = TecBlocks.STEEL_LADDER.get().defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(new BlockPos(3, y, 4), Blocks.STONE);
        }
        for (int y = 1; y <= 3; y++) {
            place(helper, new BlockPos(3, y, 3), ladder);
        }
        BlockPos top = new BlockPos(3, 3, 3);
        check(helper, top(helper, top) == SteelLadderBlock.Top.HOOK, "the top ladder hooks over the roof: " + top(helper, top));
        check(helper, top(helper, top.below()) == SteelLadderBlock.Top.NONE && top(helper, top.below(2)) == SteelLadderBlock.Top.NONE,
                "the ladders under it are plain");
        VoxelShape plain = ladder.getShape(helper.getLevel(), helper.absolutePos(top));
        check(helper, !Shapes.joinIsNotEmpty(plain, helper.getBlockState(top).getCollisionShape(helper.getLevel(), helper.absolutePos(top),
                CollisionContext.empty()), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), "its body is the plain ladder's");
        helper.startSequence()
                .thenExecute(() -> helper.setBlock(new BlockPos(3, 4, 4), TecBlocks.CATWALK.get().defaultBlockState()))
                .thenExecuteAfter(1, () -> check(helper, top(helper, top) == SteelLadderBlock.Top.CATWALK,
                        "a catwalk on the roof: its stiles reach the deck: " + top(helper, top)))
                .thenExecute(() -> helper.setBlock(new BlockPos(3, 4, 4), Blocks.AIR))
                .thenExecuteAfter(1, () -> check(helper, top(helper, top) == SteelLadderBlock.Top.HOOK, "the catwalk taken away, hooked again"))
                .thenExecute(() -> helper.setBlock(new BlockPos(3, 4, 4), Blocks.STONE))
                .thenExecuteAfter(1, () -> check(helper, top(helper, top) == SteelLadderBlock.Top.NONE, "the wall going on up: plain"))
                .thenExecute(() -> {
                    helper.setBlock(new BlockPos(3, 4, 4), Blocks.AIR);
                    helper.setBlock(new BlockPos(2, 4, 3), TecBlocks.CATWALK.get().defaultBlockState());
                })
                .thenExecuteAfter(1, () -> check(helper, top(helper, top) == SteelLadderBlock.Top.CATWALK,
                        "a catwalk beside the step off reaches too: " + top(helper, top)))
                .thenExecute(() -> helper.setBlock(new BlockPos(3, 4, 3), Blocks.STONE))
                .thenExecuteAfter(1, () -> check(helper, top(helper, top) == SteelLadderBlock.Top.NONE, "a block over it: plain"))
                .thenExecute(() -> {
                    JsonObject reach = DataTests.read("/assets/" + NookTech.MODID + "/models/block/steel_ladder_top_catwalk.json");
                    JsonObject hook = DataTests.read("/assets/" + NookTech.MODID + "/models/block/steel_ladder_top_hook.json");
                    check(helper, reach != null && hook != null, "both tops are drawn");
                    for (JsonElement e : reach.getAsJsonArray("elements")) {
                        check(helper, e.getAsJsonObject().getAsJsonArray("to").get(1).getAsDouble() == 18, "the reach ends at a catwalk deck's top (18)");
                    }
                    double highest = 0;
                    double farthest = 0;
                    for (JsonElement e : hook.getAsJsonArray("elements")) {
                        JsonObject element = e.getAsJsonObject();
                        highest = Math.max(highest, element.getAsJsonArray("to").get(1).getAsDouble());
                        farthest = Math.max(farthest, element.getAsJsonArray("to").get(2).getAsDouble());
                        double x0 = element.getAsJsonArray("from").get(0).getAsDouble();
                        double x1 = element.getAsJsonArray("to").get(0).getAsDouble();
                        check(helper, x1 <= 3.5 || x0 >= 12.5, "the hook keeps to its rails, the step off between them clear: " + x0 + ".." + x1);
                    }
                    check(helper, highest == 22 && farthest > 18, "it rises six pixels over the top and reaches back over the edge: " + highest + ", " + farthest);
                    List<JsonObject> straight = new java.util.ArrayList<>();
                    for (JsonElement e : hook.getAsJsonArray("elements")) {
                        JsonObject element = e.getAsJsonObject();
                        if (!element.has("rotation") && !"hook foot".equals(element.get("name").getAsString())) {
                            straight.add(element);
                        }
                    }
                    int bends = 0;
                    for (JsonElement e : hook.getAsJsonArray("elements")) {
                        JsonObject bend = e.getAsJsonObject();
                        if (!bend.has("rotation")) {
                            continue;
                        }
                        bends++;
                        JsonObject rotation = bend.getAsJsonObject("rotation");
                        double angle = Math.toRadians(rotation.get("angle").getAsDouble());
                        double oy = rotation.getAsJsonArray("origin").get(1).getAsDouble();
                        double oz = rotation.getAsJsonArray("origin").get(2).getAsDouble();
                        double x0 = bend.getAsJsonArray("from").get(0).getAsDouble();
                        for (String yEnd : new String[] {"from", "to"}) {
                            for (String zEnd : new String[] {"from", "to"}) {
                                double dy = bend.getAsJsonArray(yEnd).get(1).getAsDouble() - oy;
                                double dz = bend.getAsJsonArray(zEnd).get(2).getAsDouble() - oz;
                                // turned about x as the game turns it: y toward z for a turn the right way about x
                                double y = oy + dy * Math.cos(angle) - dz * Math.sin(angle);
                                double z = oz + dy * Math.sin(angle) + dz * Math.cos(angle);
                                boolean covered = straight.stream().anyMatch(piece -> piece.getAsJsonArray("from").get(0).getAsDouble() == x0
                                        && piece.getAsJsonArray("from").get(1).getAsDouble() - 1e-3 <= y && y <= piece.getAsJsonArray("to").get(1).getAsDouble() + 1e-3
                                        && piece.getAsJsonArray("from").get(2).getAsDouble() - 1e-3 <= z && z <= piece.getAsJsonArray("to").get(2).getAsDouble() + 1e-3);
                                check(helper, covered, "a bend's corner inside a straight piece or on its edge, not standing out: y " + y + ", z " + z);
                            }
                        }
                    }
                    check(helper, bends == 4, "two bends on each rail: " + bends);
                    JsonObject blockstate = DataTests.read("/assets/" + NookTech.MODID + "/blockstates/steel_ladder.json");
                    for (SteelLadderBlock.Top kind : SteelLadderBlock.Top.values()) {
                        List<String> models = applied(blockstate, ladder.setValue(SteelLadderBlock.TOP, kind));
                        check(helper, models.contains(NookTech.MODID + ":block/steel_ladder 0 0")
                                && models.size() == (kind == SteelLadderBlock.Top.NONE ? 1 : 2), kind + ": " + models);
                    }
                })
                .thenSucceed();
    }

    private static SteelLadderBlock.Top top(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof SteelLadderBlock ? state.getValue(SteelLadderBlock.TOP) : null;
    }

    // ---- 6. a run longer than 64

    /**
     * A run of 99 belts - three floors of combs, each coming down onto the one under it on a slope - stands with the
     * longest run set to 64 (ConveyorTests#TEST_RUN, the default until 2026-12-17), saying it is too long and how long a
     * run may be; with the server's setting raised to 128 it turns whole, an apple from its upper floor carried into the
     * chest at its end, and says nothing of being too long; set back to 64, it stands again at once.
     */
    static void longRun(GameTestHelper helper) {
        int was = TecServerConfig.longestRun();
        afterTest(helper, () -> TecServerConfig.LONGEST_RUN.set(was));
        TecServerConfig.LONGEST_RUN.set(ConveyorTests.TEST_RUN);
        helper.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        int placed = 0;
        // the lowest floor: a row west into the chest, columns north into it; the column at x 1 comes down a slope at z 3
        for (int x = 1; x <= 6; x++) {
            placed += belt(helper, new BlockPos(x, 1, 0), Direction.WEST, false);
        }
        for (int x = 2; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                placed += belt(helper, new BlockPos(x, 1, z), Direction.NORTH, false);
            }
        }
        placed += belt(helper, new BlockPos(1, 1, 1), Direction.NORTH, false);
        placed += belt(helper, new BlockPos(1, 1, 2), Direction.NORTH, false);
        placed += belt(helper, new BlockPos(1, 1, 3), Direction.NORTH, true);
        // the middle floor: a column at x 1 from z 6 to 4 down onto that slope, rows west into it; the row at z 4 comes
        // down a slope at x 4
        for (int z = 4; z <= 6; z++) {
            placed += belt(helper, new BlockPos(1, 2, z), Direction.NORTH, false);
        }
        placed += belt(helper, new BlockPos(2, 2, 4), Direction.WEST, false);
        placed += belt(helper, new BlockPos(3, 2, 4), Direction.WEST, false);
        placed += belt(helper, new BlockPos(4, 2, 4), Direction.WEST, true);
        for (int z = 5; z <= 6; z++) {
            for (int x = 2; x <= 6; x++) {
                placed += belt(helper, new BlockPos(x, 2, z), Direction.WEST, false);
            }
        }
        // the upper floor: (5, 3, 4) west down onto that slope, fed from behind and from both sides; columns into them,
        // rows east into the columns
        placed += belt(helper, new BlockPos(5, 3, 4), Direction.WEST, false);
        placed += belt(helper, new BlockPos(6, 3, 4), Direction.WEST, false);
        for (int x = 5; x <= 6; x++) {
            for (int z = 0; z <= 3; z++) {
                placed += belt(helper, new BlockPos(x, 3, z), Direction.SOUTH, false);
            }
            for (int z = 5; z <= 6; z++) {
                placed += belt(helper, new BlockPos(x, 3, z), Direction.NORTH, false);
            }
        }
        for (int z : new int[] {0, 1, 2, 3, 5, 6}) {
            for (int x = 0; x <= 4; x++) {
                placed += belt(helper, new BlockPos(x, 3, z), Direction.EAST, false);
            }
        }
        int belts = placed;
        ConveyorBeltBlockEntity end = helper.getBlockEntity(new BlockPos(1, 1, 0), ConveyorBeltBlockEntity.class);
        int walked = end.run(helper.getLevel()).size();
        check(helper, walked == ConveyorTests.TEST_RUN + 1, "at 64 the walk stops one past " + ConveyorTests.TEST_RUN + ": " + walked);
        motor(helper, new BlockPos(0, 1, 1), Direction.EAST);
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(0, 1, 0), ChestBlockEntity.class);
        ItemEntity[] apple = new ItemEntity[1];
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    check(helper, !end.running() && readout(end).equals("gui.nooktech.conveyor_belt.too_long|" + ConveyorTests.TEST_RUN),
                            "at 64 it stands, too long: " + readout(end));
                    TecServerConfig.LONGEST_RUN.set(128);
                    int now = end.run(helper.getLevel()).size();
                    check(helper, now == belts, "raised to 128, the walk takes in all " + belts + " belts: " + now);
                    apple[0] = helper.spawnItem(Items.APPLE, new Vec3(3.5, 1 + ON_BELT, 4.5));
                })
                .thenWaitUntil(() -> check(helper, countIn(chest, Items.APPLE) == 1, "the run of " + belts + " turns: the apple carried into the chest"))
                .thenExecute(() -> {
                    check(helper, !readout(end).contains("too_long"), "and says nothing of being too long: " + readout(end));
                    TecServerConfig.LONGEST_RUN.set(ConveyorTests.TEST_RUN);
                })
                .thenWaitUntil(() -> check(helper, !end.running(), "set back to 64, it stands"))
                .thenSucceed();
    }

    private static final double ON_BELT = 1 + ConveyorBeltBlock.HEIGHT / 16.0 + 0.05;

    /** A belt carrying {@code facing}, coming down a level where {@code down}; returns 1, the belt counted. */
    private static int belt(GameTestHelper helper, BlockPos pos, Direction facing, boolean down) {
        BlockState state = TecBlocks.CONVEYOR_BELT.get().defaultBlockState().setValue(ConveyorBeltBlock.FACING, facing);
        place(helper, pos, down ? state.setValue(ConveyorBeltBlock.SLOPE, ConveyorBeltBlock.Slope.DOWN) : state);
        return 1;
    }

    /** What a belt says to Jade: each line's key, and a too-long line's figure after it. */
    private static String readout(ConveyorBeltBlockEntity belt) {
        List<String> keys = new ArrayList<>();
        belt.readout(line -> {
            if (line.getContents() instanceof TranslatableContents t) {
                keys.add(t.getKey().endsWith("too_long") && t.getArgs().length == 1 ? t.getKey() + "|" + t.getArgs()[0] : t.getKey());
            } else {
                keys.add(line.getString());
            }
        });
        return String.join(",", keys);
    }

    // ---- 7. Dispensers and the add-on's buckets

    /**
     * The user's (2026-11-08: 「ディスペンサーに液体入りバケツ入れたら、レッドストーンで水みたいに出したり戻したりできたら楽しい」):
     * a Dispenser with a bucket of coal tar, creosote oil or benzene pours it out at a pulse, as a water bucket, keeping the
     * empty bucket; at the next pulse the empty bucket draws the source back up, the full bucket back in its slot. Since
     * 2026-11-10 by Nookworks' own dispenser behaviour (LiquidDispensing.bucket, TecFluids.Setup), which also pours into a
     * tank or machine in front (LiquidTests).
     */
    static void dispensers(GameTestHelper helper) {
        List<Item> buckets = List.of(TecFluids.COAL_TAR_BUCKET.get(), TecFluids.CREOSOTE_OIL_BUCKET.get(), TecFluids.BENZENE_BUCKET.get());
        List<Fluid> liquids = List.of(TecFluids.COAL_TAR.get(), TecFluids.CREOSOTE_OIL.get(), TecFluids.BENZENE.get());
        List<DispenserBlockEntity> dispensers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            BlockPos at = new BlockPos(1, 2, 1 + 2 * i);
            helper.setBlock(at.below(), Blocks.STONE);
            helper.setBlock(at.east().below(), Blocks.STONE);
            // a pit for each, so the liquids poured do not run into each other
            helper.setBlock(at.east().north(), Blocks.STONE);
            helper.setBlock(at.east().south(), Blocks.STONE);
            helper.setBlock(at.east().east(), Blocks.STONE);
            helper.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST));
            DispenserBlockEntity dispenser = helper.getBlockEntity(at, DispenserBlockEntity.class);
            dispenser.setItem(0, new ItemStack(buckets.get(i)));
            dispensers.add(dispenser);
        }
        helper.startSequence()
                .thenExecute(() -> pulse(helper, true))
                .thenWaitUntil(() -> {
                    for (int i = 0; i < 3; i++) {
                        FluidState poured = helper.getBlockState(new BlockPos(2, 2, 1 + 2 * i)).getFluidState();
                        check(helper, poured.isSource() && poured.getType() == liquids.get(i), buckets.get(i) + " poured out as its source: " + poured);
                        check(helper, dispensers.get(i).getItem(0).is(Items.BUCKET), "the empty bucket kept: " + dispensers.get(i).getItem(0));
                    }
                })
                .thenExecute(() -> pulse(helper, false))
                .thenIdle(4)
                .thenExecute(() -> pulse(helper, true))
                .thenWaitUntil(() -> {
                    for (int i = 0; i < 3; i++) {
                        check(helper, dispensers.get(i).getItem(0).is(buckets.get(i)), "drawn back up into " + buckets.get(i) + ": "
                                + dispensers.get(i).getItem(0));
                        check(helper, !helper.getBlockState(new BlockPos(2, 2, 1 + 2 * i)).getFluidState().isSource(), "its source gone");
                    }
                })
                .thenSucceed();
    }

    /** Powers the three dispensers (a redstone block over each), or takes it away. */
    private static void pulse(GameTestHelper helper, boolean on) {
        for (int i = 0; i < 3; i++) {
            helper.setBlock(new BlockPos(1, 3, 1 + 2 * i), on ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
        }
    }

    private PlayFixTests() {}
}
