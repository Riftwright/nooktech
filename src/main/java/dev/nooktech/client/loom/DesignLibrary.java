package dev.nooktech.client.loom;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonParseException;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.loom.BannerDesign;
import dev.nooktech.loom.SavedDesigns;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The player's "My designs" ({@link SavedDesigns}), kept by their game in {@code config/nooktech/banner_designs.json}:
 * read once when first wanted, written each time they change. A file that cannot be read whole is left alone (and
 * nothing written over it) until the game starts again, what of it could be read shown meanwhile.
 */
final class DesignLibrary {
    private static @Nullable List<BannerDesign> designs;
    private static boolean unreadable;

    private DesignLibrary() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(NookTech.MODID).resolve("banner_designs.json");
    }

    static List<BannerDesign> designs() {
        if (designs == null) {
            designs = List.of();
            Path file = file();
            if (Files.isRegularFile(file)) {
                try {
                    SavedDesigns.Read read = SavedDesigns.read(file, problem -> NookTech.LOGGER.warn(
                            "Saved banner designs in {} not all read, the file left as it is: {}", file, problem));
                    designs = read.designs();
                    unreadable = !read.whole();
                } catch (IOException | JsonParseException e) {
                    NookTech.LOGGER.warn("Saved banner designs could not be read from {}", file, e);
                    unreadable = true;
                }
            }
        }
        return designs;
    }

    static void save(BannerDesign design) {
        designs = SavedDesigns.saved(designs(), design);
        write();
    }

    static void remove(int at) {
        designs = SavedDesigns.removed(designs(), at);
        write();
    }

    private static void write() {
        if (unreadable) {
            return;
        }
        Path file = file();
        try {
            SavedDesigns.write(file, designs());
        } catch (IOException | IllegalStateException e) {
            NookTech.LOGGER.warn("Saved banner designs could not be written to {}", file, e);
        }
    }
}
