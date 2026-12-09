package dev.nooktech.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mojang.brigadier.CommandDispatcher;

import dev.nooktech.NookTech;
import dev.nooktech.quarry.Quarries;
import dev.nooktech.quarry.QuarryBlockEntity;
import dev.nooktech.ropeway.Ropeways;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * The server operator's view of what the add-on keeps loaded (the user, 2026-11-06, D12-4: there was no way to see which
 * chunks Chunk Loaders and Quarries held, nor to free them): {@code /nooktech chunks} lists every Chunk Loader and
 * Quarry keeping chunks, in every level, with its owner and how many, and the ropeway lines keeping theirs while their
 * gondolas run; {@code /nooktech chunks release <pos>} frees what the Chunk Loader or Quarry there keeps - a loader lets
 * go of its choice and its owner (it keeps none until a player chooses its chunks again), a quarry is stopped. A line
 * keeps its chunks only while its gondolas run, so it is listed, not released. Operators only (gamemasters' level).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class ChunkCommands {
    private ChunkCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /**
     * The commands, on {@code dispatcher}. Public for tests: 26.4 builds its command tree of 26.4's own argument types,
     * and stops the server at start on any other, so a test builds it from here as the server would.
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(NookTech.MODID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("chunks").executes(c -> list(c.getSource()))
                        .then(Commands.literal("release").then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> release(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))));
    }

    /** The lines of what keeps chunks loaded now, in every level. Public for tests. */
    public static List<Component> lines(MinecraftServer server) {
        List<Component> lines = new ArrayList<>();
        for (ChunkLoaderBlockEntity loader : ChunkLoaders.loaded()) {
            if (!loader.isRemoved() && loader.getLevel() instanceof ServerLevel level && loader.keptCount() > 0) {
                lines.add(Component.translatable("commands.nooktech.chunks.loader", level.dimension().identifier().toString(),
                        where(loader.getBlockPos()), name(server, loader.owner()), loader.keptCount()));
            }
        }
        for (QuarryBlockEntity quarry : Quarries.loaded()) {
            if (!quarry.isRemoved() && quarry.getLevel() instanceof ServerLevel level && quarry.keptCount() > 0) {
                lines.add(Component.translatable("commands.nooktech.chunks.quarry", level.dimension().identifier().toString(),
                        where(quarry.getBlockPos()), name(server, quarry.owner()), quarry.keptCount()));
            }
        }
        for (dev.nooktech.quarry.LargeQuarryBlockEntity quarry : Quarries.largeLoaded()) {
            if (!quarry.isRemoved() && quarry.getLevel() instanceof ServerLevel level && quarry.keptCount() > 0) {
                lines.add(Component.translatable("commands.nooktech.chunks.large_quarry", level.dimension().identifier().toString(),
                        where(quarry.getBlockPos()), name(server, quarry.owner()), quarry.keptCount()));
            }
        }
        for (ServerLevel level : server.getAllLevels()) {
            Ropeways.lines(level).forEach((station, count) -> lines.add(Component.translatable("commands.nooktech.chunks.ropeway",
                    level.dimension().identifier().toString(), where(station), count)));
        }
        return lines;
    }

    private static int list(CommandSourceStack source) {
        List<Component> lines = lines(source.getServer());
        if (lines.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.nooktech.chunks.none"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.nooktech.chunks.header", lines.size()), false);
        lines.forEach(line -> source.sendSuccess(() -> line, false));
        return lines.size();
    }

    /**
     * Frees what the Chunk Loader, Quarry or Large Quarry at {@code pos} keeps; whether there was one. Public for tests.
     * (The Large Quarry was listed but not let go until the 2026-12-04 review: "not here".)
     */
    public static boolean release(ServerLevel level, BlockPos pos) {
        BlockEntity there = level.getBlockEntity(pos);
        if (there instanceof ChunkLoaderBlockEntity loader) {
            loader.release();
            return true;
        }
        if (there instanceof QuarryBlockEntity quarry) {
            quarry.halt();
            return true;
        }
        if (there instanceof dev.nooktech.quarry.LargeQuarryBlockEntity quarry) {
            quarry.release(level);
            return true;
        }
        return false;
    }

    private static int release(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        BlockEntity there = level.getBlockEntity(pos);
        String key = there instanceof ChunkLoaderBlockEntity ? "commands.nooktech.chunks.released_loader"
                : there instanceof QuarryBlockEntity ? "commands.nooktech.chunks.released_quarry"
                : there instanceof dev.nooktech.quarry.LargeQuarryBlockEntity ? "commands.nooktech.chunks.released_large_quarry" : null;
        if (key == null || !release(level, pos)) {
            source.sendFailure(Component.translatable("commands.nooktech.chunks.not_here", where(pos)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(key, where(pos)), true);
        return 1;
    }

    private static String where(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** A player's name as the server knows it, "?" for one it does not, "-" for none. */
    private static String name(MinecraftServer server, @Nullable UUID id) {
        if (id == null) {
            return "-";
        }
        Player online = server.getPlayerList().getPlayer(id);
        return online != null ? online.getGameProfile().name() : server.services().nameToIdCache().get(id).map(NameAndId::name).orElse("?");
    }
}
