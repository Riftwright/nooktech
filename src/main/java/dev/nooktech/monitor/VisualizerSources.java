package dev.nooktech.monitor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import dev.nooktech.NookTech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.NoteBlockEvent;

/**
 * What a Monitor Controller's visualizer listens to: the jukeboxes and note blocks joined to it - touching it, or at the
 * end of Audio Cable run from it (the user, 2026-11-20: joined by touching or by a line, a note block no differently from
 * a jukebox; nothing is picked up by range). A cable carries as far as {@link #MAX_CABLE} blocks of it from the
 * controller, branching freely; a source counts once however many ways lead to it.
 * <p>
 * The controllers that are loaded are kept here by level, so a note block sounding (NeoForge's NoteBlockEvent.Play, on
 * the server) is handed to each that it is joined to, and a cable laid or taken up has those near it look again at once.
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class VisualizerSources {
    /** The longest run of Audio Cable between a controller and a source, in blocks of cable. */
    public static final int MAX_CABLE = 64;
    /** The most note blocks one controller listens to. */
    public static final int MAX_NOTES = 128;
    /** The most jukeboxes one controller looks at for one that is playing. */
    public static final int MAX_JUKEBOXES = 8;
    /**
     * The most blocks of cable one look walks (the review of 2026-12-05: the run was kept to 64, but a lump of cable laid
     * round a controller had it walk hundreds of thousands each time a cable was laid near, and each second its sound page
     * showed); far more than any wiring of 64-block runs to its 128 note blocks needs.
     */
    public static final int MAX_WALKED = 4096;

    /** The sources joined to a controller: its jukeboxes nearest first (by cable), its note blocks. */
    public record Found(List<BlockPos> jukeboxes, Set<BlockPos> notes) {
        public static final Found NONE = new Found(List.of(), Set.of());
    }

    /**
     * The server's controllers come into its worlds: touched on the server's thread alone (the review of 2026-12-05: a
     * controller unloaded on the client, and a cable laid there, read it from the client's thread in a world on this
     * computer - and a WeakHashMap's get changes it).
     */
    private static final Map<Level, Set<MonitorControllerBlockEntity>> LIVE = new WeakHashMap<>();

    /** Walks from the controller at {@code controller}: what touches it, and what the Audio Cable beside it leads to. */
    public static Found walk(Level level, BlockPos controller) {
        return walk(level, controller, MAX_WALKED);
    }

    /** {@link #walk}, walking no more than {@code most} blocks of cable. Public for tests. */
    public static Found walk(Level level, BlockPos controller, int most) {
        List<BlockPos> jukeboxes = new ArrayList<>();
        Set<BlockPos> notes = new HashSet<>();
        Map<BlockPos, Integer> depth = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        for (Direction dir : Direction.values()) {
            BlockPos next = controller.relative(dir);
            if (!level.isLoaded(next)) {
                continue;
            }
            BlockState there = level.getBlockState(next);
            if (there.getBlock() instanceof AudioCableBlock) {
                if (depth.putIfAbsent(next, 1) == null) {
                    queue.add(next);
                }
            } else {
                add(there, next, jukeboxes, notes);
            }
        }
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            int far = depth.get(pos);
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof AudioCableBlock)) {
                continue;
            }
            for (Direction dir : Direction.values()) {
                if (!AudioCableBlock.openTowards(state, dir)) {
                    continue;
                }
                BlockPos next = pos.relative(dir);
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState there = level.getBlockState(next);
                if (there.getBlock() instanceof AudioCableBlock) {
                    if (far < MAX_CABLE && depth.size() < most && depth.putIfAbsent(next, far + 1) == null) {
                        queue.add(next);
                    }
                } else {
                    add(there, next, jukeboxes, notes);
                }
            }
        }
        return jukeboxes.isEmpty() && notes.isEmpty() ? Found.NONE : new Found(List.copyOf(jukeboxes), Set.copyOf(notes));
    }

    private static void add(BlockState there, BlockPos pos, List<BlockPos> jukeboxes, Set<BlockPos> notes) {
        if (!AudioCableBlock.isSource(there)) {
            return;
        }
        BlockPos at = pos.immutable();
        if (there.getBlock() instanceof JukeboxBlock || AudioCableBlock.isDeck(there)) {
            if (jukeboxes.size() < MAX_JUKEBOXES && !jukeboxes.contains(at)) {
                jukeboxes.add(at);
            }
        } else if (notes.size() < MAX_NOTES) {
            notes.add(at);
        }
    }

    /** A controller come into the world (its first tick), or gone from it. */
    static void loaded(MonitorControllerBlockEntity controller) {
        Level level = controller.getLevel();
        if (level != null && !level.isClientSide()) {
            LIVE.computeIfAbsent(level, key -> new HashSet<>()).add(controller);
        }
    }

    static void unloaded(MonitorControllerBlockEntity controller) {
        Level level = controller.getLevel();
        Set<MonitorControllerBlockEntity> live = level == null || level.isClientSide() ? null : LIVE.get(level);
        if (live != null) {
            live.remove(controller);
        }
    }

    /** A cable laid or taken up at {@code pos}: every controller a cable from there could reach looks again at once. */
    public static void changedAt(Level level, BlockPos pos) {
        Set<MonitorControllerBlockEntity> live = level.isClientSide() ? null : LIVE.get(level);
        if (live == null) {
            return;
        }
        for (MonitorControllerBlockEntity controller : live) {
            if (controller.getBlockPos().distManhattan(pos) <= MAX_CABLE + 2) {
                controller.sourcesSoon();
            }
        }
    }

    /** A note block sounded: each controller it is joined to shows the note. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void notePlayed(NoteBlockEvent.Play event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Set<MonitorControllerBlockEntity> live = LIVE.get(level);
        if (live == null || live.isEmpty()) {
            return;
        }
        BlockPos pos = event.getPos();
        for (MonitorControllerBlockEntity controller : live) {
            if (!controller.isRemoved() && controller.listensTo(pos)) {
                controller.noteHeard(level, event.getInstrument(), event.getVanillaNoteId());
            }
        }
    }

    private VisualizerSources() {}
}
