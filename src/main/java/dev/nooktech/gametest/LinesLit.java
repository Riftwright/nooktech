package dev.nooktech.gametest;

import static dev.nooktech.gametest.TecGameTests.check;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.nooktech.client.LineLight;
import dev.nooktech.client.RopewayRenderer;
import dev.nooktech.client.WireRenderer;
import dev.nooktech.client.ZiplineRenderer;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.ropeway.RopewayTowerBlockEntity;
import dev.nooktech.wire.UtilityPoleBlockEntity;
import dev.nooktech.zipline.ZiplineAnchorBlockEntity;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * LineLightTests' bodies: a line drawn by its own renderer, a lamp set beside its middle and taken away again, and each
 * time, once the level's light has followed, the line lit as the level is. The light is looked up again by the clock, not
 * the game's ticks: waited for here by the clock too, within one tick, so light kept for ticks fails however fast they run.
 */
final class LinesLit {
    private static final int LAMP = 14; // a glowstone's light, one block from it

    /** A line as drawn: what it was worked out into once (kept while its ends stay), its points' blocks, the light there. */
    private record Line(Object shape, long[] blocks, int[] lights) {}

    static void wires(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 4, 3);
        BlockPos b = new BlockPos(6, 4, 3);
        TecGameTests.place(helper, a, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        TecGameTests.place(helper, b, TecBlocks.UTILITY_POLE.get().defaultBlockState());
        UtilityPoleBlockEntity pole = helper.getBlockEntity(a, UtilityPoleBlockEntity.class);
        check(helper, pole.connect(helper.getBlockEntity(b, UtilityPoleBlockEntity.class)) == UtilityPoleBlockEntity.Tie.TIED, "the wire tied");
        follows(helper, new WireRenderer(null), pole, true,
                state -> state.strands.stream().map(strand -> new Line(strand.corners(), strand.blocks(), strand.lights())).toList());
    }

    static void zipline(GameTestHelper helper) {
        BlockPos a = new BlockPos(0, 1, 3);
        BlockPos b = new BlockPos(6, 1, 3);
        ZiplineTests.anchor(helper, a);
        ZiplineTests.anchor(helper, b);
        ZiplineAnchorBlockEntity anchor = ZiplineTests.anchorAt(helper, a);
        check(helper, anchor.connect(ZiplineTests.anchorAt(helper, b)) == ZiplineAnchorBlockEntity.Tie.TIED, "the cable tied");
        follows(helper, new ZiplineRenderer(null), anchor, true, state -> lines(state.strands));
    }

    /** A tower's ropes, to the station each side of it: worked out again once a second as well, so their shape is not kept. */
    static void ropeway(GameTestHelper helper) {
        RopewayTests.line(helper);
        RopewayTowerBlockEntity tower = RopewayTests.towerAt(helper, RopewayTests.TOWER_TOP);
        follows(helper, new RopewayRenderer<RopewayTowerBlockEntity>(null), tower, false, state -> lines(state.strands));
    }

    private static List<Line> lines(List<ZiplineRenderer.Strand> strands) {
        return strands.stream().map(strand -> new Line(strand.points(), strand.blocks(), strand.lights())).toList();
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void follows(GameTestHelper helper, BlockEntityRenderer<T, S> renderer,
            T end, boolean kept, Function<S, List<Line>> lines) {
        ServerLevel level = helper.getLevel();
        S state = renderer.createRenderState();
        Supplier<List<Line>> draw = () -> {
            renderer.extractRenderState(end, state, 0, Vec3.ZERO, null);
            return lines.apply(state);
        };
        List<Line> first = draw.get();
        check(helper, !first.isEmpty(), "the line is drawn");
        long[] blocks = first.getFirst().blocks();
        BlockPos middle = BlockPos.of(blocks[blocks.length - 1]); // each end draws its half, to the middle
        BlockPos lamp = middle.above();
        check(helper, level.getBlockState(lamp).isAir() && level.getBrightness(LightLayer.BLOCK, middle) < LAMP, "a dark line, room for a lamp over it");
        level.setBlock(lamp, Blocks.GLOWSTONE.defaultBlockState(), Block.UPDATE_ALL);
        TecGameTests.lightSettles(helper, () -> level.getBrightness(LightLayer.BLOCK, middle) == LAMP);
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, level.getBrightness(LightLayer.BLOCK, middle) == LAMP, "the lamp should light the line's middle"))
                .thenExecute(() -> {
                    List<Line> lit = asTheLevel(helper, draw, "lit");
                    int[] lights = lit.getFirst().lights();
                    check(helper, LightCoordsUtil.block(lights[lights.length - 1]) == LAMP, "the line's middle drawn lit by the lamp");
                    for (int i = 0; kept && i < lit.size(); i++) {
                        check(helper, lit.get(i).shape() == first.get(i).shape(), "line " + i + "'s shape kept, not worked out again");
                    }
                    level.setBlock(lamp, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    TecGameTests.lightSettles(helper, () -> level.getBrightness(LightLayer.BLOCK, middle) < LAMP);
                })
                .thenWaitUntil(() -> check(helper, level.getBrightness(LightLayer.BLOCK, middle) < LAMP, "the line's middle should go dark with the lamp"))
                .thenExecute(() -> asTheLevel(helper, draw, "dark"))
                .thenSucceed();
    }

    /**
     * The line drawn now, its light checked to be the level's at each of its points. The level works its light out off
     * this thread, and lamps of the tests beside this one may reach here: held against it only where it stood still meanwhile.
     */
    private static List<Line> asTheLevel(GameTestHelper helper, Supplier<List<Line>> draw, String when) {
        ServerLevel level = helper.getLevel();
        List<long[]> blocks = draw.get().stream().map(Line::blocks).toList();
        for (int tries = 0;; tries++) {
            try {
                Thread.sleep(LineLight.RELIGHT_MILLIS + 10);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            List<int[]> now = blocks.stream().map(at -> light(level, at)).toList();
            List<Line> drawn = draw.get();
            boolean still = true;
            for (int i = 0; i < now.size(); i++) {
                still &= Arrays.equals(now.get(i), light(level, blocks.get(i)));
            }
            if (still || tries >= 20) {
                for (int i = 0; i < drawn.size(); i++) {
                    check(helper, Arrays.equals(drawn.get(i).lights(), now.get(i)), "line " + i + " drawn as " + when + " as the room is: "
                            + Arrays.toString(drawn.get(i).lights()) + ", not " + Arrays.toString(now.get(i)));
                }
                return drawn;
            }
        }
    }

    private static int[] light(ServerLevel level, long[] blocks) {
        return Arrays.stream(blocks).mapToObj(BlockPos::of)
                .mapToInt(at -> LightCoordsUtil.pack(level.getBrightness(LightLayer.BLOCK, at), level.getBrightness(LightLayer.SKY, at))).toArray();
    }
}
