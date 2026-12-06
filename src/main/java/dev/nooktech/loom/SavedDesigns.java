package dev.nooktech.loom;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The banner designs a player keeps for the Powered Loom's design screen, its "My designs": newest first, none twice,
 * at most {@link #MOST}. They are the player's own, kept by their game rather than by a world - as the game keeps a
 * player's saved hotbars - so a design saved at one loom is there at every loom, in every world (the client's
 * DesignLibrary writes them). Here only what is done to the list, and how it is written.
 */
public final class SavedDesigns {
    public static final int MOST = 32;
    /** The file's shape: {"designs": [design, ...]}, each as a loom saves its own ({@link BannerDesign#CODEC}). */
    public static final Codec<List<BannerDesign>> CODEC = RecordCodecBuilder.create(i -> i.group(
            BannerDesign.CODEC.listOf().optionalFieldOf("designs", List.of()).forGetter(designs -> designs)).apply(i, SavedDesigns::kept));

    private SavedDesigns() {}

    /** {@code all} with {@code design} first, kept once only, the oldest let go past {@link #MOST}. */
    public static List<BannerDesign> saved(List<BannerDesign> all, BannerDesign design) {
        List<BannerDesign> next = new ArrayList<>();
        next.add(design);
        for (BannerDesign kept : all) {
            if (!kept.equals(design)) {
                next.add(kept);
            }
        }
        return kept(next);
    }

    /** {@code all} without the one at {@code at}. */
    public static List<BannerDesign> removed(List<BannerDesign> all, int at) {
        if (at < 0 || at >= all.size()) {
            return all;
        }
        List<BannerDesign> next = new ArrayList<>(all);
        next.remove(at);
        return List.copyOf(next);
    }

    /** What a file of them held: what of it could be read, and whether that was all of it. */
    public record Read(List<BannerDesign> designs, boolean whole) {}

    /**
     * Reads {@code file}, telling {@code problem} what it could not read: a design it cannot read (written by hand, or by
     * a later version) leaves the file not read whole, and so not to be written over (the review of 2026-12-05: it was
     * dropped from it at the next save).
     */
    public static Read read(Path file, Consumer<String> problem) throws IOException, JsonParseException {
        JsonElement json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
        DataResult<List<BannerDesign>> read = CODEC.parse(JsonOps.INSTANCE, json);
        if (read.isSuccess()) {
            return new Read(read.getOrThrow(), true);
        }
        read.error().ifPresent(error -> problem.accept(error.message()));
        List<BannerDesign> designs = new ArrayList<>(); // each read by itself, only those read whole: no blank in place of one not
        if (json.isJsonObject() && json.getAsJsonObject().get("designs") instanceof JsonArray each) {
            for (JsonElement one : each) {
                BannerDesign.CODEC.parse(JsonOps.INSTANCE, one).result().ifPresent(designs::add);
            }
        }
        return new Read(kept(designs), false);
    }

    /** Writes {@code designs} to {@code file}: to a file beside it first, then moved over it, so a write cut short leaves the one before. */
    public static void write(Path file, List<BannerDesign> designs) throws IOException {
        Files.createDirectories(file.getParent());
        String json = new GsonBuilder().setPrettyPrinting().create().toJson(CODEC.encodeStart(JsonOps.INSTANCE, designs).getOrThrow());
        Path next = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(next, json, StandardCharsets.UTF_8);
        try {
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** At most {@link #MOST}, each once, in the order given: a file edited by hand is read so too. */
    private static List<BannerDesign> kept(List<BannerDesign> all) {
        List<BannerDesign> once = new ArrayList<>();
        for (BannerDesign design : all) {
            if (once.size() < MOST && !once.contains(design)) {
                once.add(design);
            }
        }
        return List.copyOf(once);
    }
}
