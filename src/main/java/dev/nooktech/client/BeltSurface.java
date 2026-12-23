package dev.nooktech.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.BeltSlide;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;

/**
 * A running belt's moving textures drawn again every frame, slid as far as the part of the tick gone by
 * ({@link BeltSlide}): the belt goes under what it carries as smoothly as the cargo does, where the game alone steps an
 * animated texture with the client's ticks.
 * <p>
 * The textures stay the game's own animated ones, in the block atlas, and the belts' models are not touched: before each
 * frame is drawn, the texture of every motion a belt is running at is written into its place in the atlas - after the
 * game's own step of that tick, so only this is ever seen. It costs the same however many belts stand, and what draws
 * the world - the game, or another renderer in its place - reads the atlas as it always does. While the game is paused
 * the belt stands as its cargo does.
 * <p>
 * Left to the game's own steps: a motion no belt runs at; a texture a resource pack has drawn to move some other way;
 * and, should anything here fail, every one of them until the atlas is next made.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class BeltSurface {
    /** Atlas pixels round a frame written with it at the least, at each mip level: what a filter reaching past its edge reads. */
    private static final int RING = 2;
    /** Ticks a motion no belt runs at keeps its drawn frames. */
    private static final int KEPT = 600;

    private static List<Slide> slides = List.of();
    private static @Nullable GpuTexture atlas;
    /** What a frame is handed to the atlas in: room for the largest. */
    private static @Nullable ByteBuffer upload;
    /** The client's ticks so far: the game may step its animated textures before a frame's first, paused or not. */
    private static int ticks;
    /**
     * Those of them the world ran in: the clock the belts slide by. Not the world's own time, which the server sets back
     * whenever it has fallen behind - the belts would jump back with it.
     */
    private static long ran;

    private BeltSurface() {}

    /** One moving texture at one motion: where it lies in the atlas, and its frames at each place of its slide, made as first shown. */
    private static final class Slide {
        final BeltSlide.Kind kind;
        final int index;
        final int[] base;
        final int @Nullable [] joint;
        /** Its frame's corner in the atlas (inside its padding), the padding round it, and how much of that a frame is written with. */
        final int x, y, padding, reach;
        /** Its frames by place and mip level, each with its ring, as the atlas takes them (red, green, blue, alpha): null until that place is first shown. */
        final byte[] @Nullable [][] frames;
        int shown = -1;
        /** The place each mip level was last written at: a smaller level is not written again for every place (see {@link #frame}). */
        final int[] written = new int[Integer.numberOfTrailingZeros(BeltSlide.SIZE) + 1];
        /** The client tick it was last written in, and the game time a belt last ran at it. */
        int shownIn = -1;
        long ranAt = Long.MIN_VALUE;

        Slide(BeltSlide.Kind kind, int index, int[] base, int @Nullable [] joint, int x, int y, int padding, int reach) {
            this.kind = kind;
            this.index = index;
            this.base = base;
            this.joint = joint;
            this.x = x;
            this.y = y;
            this.padding = padding;
            this.reach = reach;
            this.frames = new byte[BeltSlide.places(kind)][][];
            Arrays.fill(this.written, -1);
        }

        /** Atlas pixels round the frame written with it at a mip level: never past the sprite's own padding there. */
        int ring(int level) {
            return Math.min(this.padding >> level, this.reach);
        }

        /** The frame slid {@code slid}, at each of {@code levels} mip levels: the picture and the ring round it, its edge's pixels drawn on. */
        byte[][] frame(int slid, int levels) {
            byte[][] made = this.frames[slid];
            if (made != null) {
                return made;
            }
            made = new byte[levels][];
            int[] image = new int[BeltSlide.SIZE * BeltSlide.SIZE];
            BeltSlide.draw(this.kind, BeltSlide.back(this.index), slid, this.base, this.joint, image);
            int size = BeltSlide.SIZE;
            for (int level = 0; level < levels; level++) {
                int ring = ring(level);
                int side = size + 2 * ring;
                byte[] bytes = new byte[side * side * 4];
                int at = 0;
                for (int row = 0; row < side; row++) {
                    int from = Math.min(size - 1, Math.max(0, row - ring)) * size;
                    for (int column = 0; column < side; column++) {
                        int argb = image[from + Math.min(size - 1, Math.max(0, column - ring))];
                        bytes[at++] = (byte) (argb >> 16);
                        bytes[at++] = (byte) (argb >> 8);
                        bytes[at++] = (byte) argb;
                        bytes[at++] = (byte) (argb >>> 24);
                    }
                }
                made[level] = bytes;
                if (level + 1 < levels) {
                    image = BeltSlide.halved(image, size);
                    size /= 2;
                }
            }
            this.frames[slid] = made;
            return made;
        }

        void forget() {
            Arrays.fill(this.frames, null);
            Arrays.fill(this.written, -1);
            this.shown = -1;
        }
    }

    /** The block atlas made anew (at the start, and whenever resources or the texture options change): where each moving texture lies in it now. */
    @SubscribeEvent
    static void stitched(TextureAtlasStitchedEvent event) {
        TextureAtlas made = event.getAtlas();
        if (!made.location().equals(TextureAtlas.LOCATION_BLOCKS)) {
            return;
        }
        off();
        try {
            GpuTexture texture = made.getTexture().texture();
            List<Slide> found = new ArrayList<>();
            int largest = 0;
            for (BeltSlide.Kind kind : BeltSlide.Kind.values()) {
                List<String> names = BeltSlide.motionNames(kind.texture);
                List<String> belts = BeltSlide.motionNames(BeltSlide.Kind.BELT.texture);
                for (int index = 0; index < names.size(); index++) {
                    TextureAtlasSprite sprite = sprite(made, names.get(index));
                    // one that stands still - a belt so fast it is drawn as a smear - is the game's alone
                    if (sprite == null) {
                        continue;
                    }
                    int[] own = first(sprite);
                    int[] base = own;
                    int[] joint = null;
                    if (kind == BeltSlide.Kind.CORNER) {
                        TextureAtlasSprite belt = sprite(made, belts.get(index));
                        if (belt == null) {
                            continue;
                        }
                        base = first(belt);
                        joint = own;
                    }
                    int padding = Math.round(sprite.getU0() * texture.getWidth(0)) - sprite.getX();
                    if (padding < 0 || !slides(sprite, kind, index, base, joint)) {
                        continue;
                    }
                    // as far out as the game pads a sprite at its smallest level, for the widest filter the options ask for
                    int reach = Math.max(RING, padding >> (texture.getMipLevels() - 1));
                    Slide slide = new Slide(kind, index, base, joint, sprite.getX() + padding, sprite.getY() + padding, padding, reach);
                    int side = BeltSlide.SIZE + 2 * slide.ring(0);
                    largest = Math.max(largest, side * side * 4);
                    found.add(slide);
                }
            }
            if (!found.isEmpty()) {
                upload = ByteBuffer.allocateDirect(largest);
                slides = List.copyOf(found);
                atlas = texture;
            }
        } catch (RuntimeException e) {
            off();
            NookTech.LOGGER.warn("The belts' moving textures are left to the game's own steps", e);
        }
    }

    private static void off() {
        slides = List.of();
        atlas = null;
        upload = null;
    }

    /** A moving texture's sprite if the game animates it with frames of the size this slides, else null. */
    private static @Nullable TextureAtlasSprite sprite(TextureAtlas atlas, String name) {
        TextureAtlasSprite sprite = atlas.getTextures().get(NookTech.id("block/" + name));
        return sprite != null && sprite.isAnimated() && sprite.contents().width() == BeltSlide.SIZE && sprite.contents().height() == BeltSlide.SIZE
                ? sprite : null;
    }

    /** A sprite's first frame, row after row. */
    private static int[] first(TextureAtlasSprite sprite) {
        int[] pixels = new int[BeltSlide.SIZE * BeltSlide.SIZE];
        for (int y = 0; y < BeltSlide.SIZE; y++) {
            for (int x = 0; x < BeltSlide.SIZE; x++) {
                pixels[y * BeltSlide.SIZE + x] = sprite.getPixelARGB(0, x, y);
            }
        }
        return pixels;
    }

    /**
     * Whether the sprite's frames are its first slid on a tick's way each, as this draws them: the add-on's own are (a test
     * holds them to it); a resource pack's may move some other way, and are then not this class's to draw.
     */
    private static boolean slides(TextureAtlasSprite sprite, BeltSlide.Kind kind, int index, int[] base, int @Nullable [] joint) {
        IntList frames = sprite.contents().getUniqueFrames();
        int count = frames.size();
        if (count * BeltSlide.step(kind, index) % BeltSlide.period(kind) != 0) {
            return false;
        }
        int[] drawn = new int[BeltSlide.SIZE * BeltSlide.SIZE];
        for (int frame = 0; frame < count; frame++) {
            if (!frames.contains(frame)) {
                return false;
            }
            BeltSlide.draw(kind, BeltSlide.back(index), BeltSlide.slid(kind, index, frame, 0.0F), base, joint, drawn);
            for (int y = 0; y < BeltSlide.SIZE; y++) {
                for (int x = 0; x < BeltSlide.SIZE; x++) {
                    if (sprite.getPixelARGB(frame, x, y) != drawn[y * BeltSlide.SIZE + x]) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    @SubscribeEvent
    static void ticked(ClientTickEvent.Pre event) {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.isPaused() && mc.level.tickRateManager().runsNormally()) {
            ran++;
        }
    }

    /** Before a frame is drawn: each motion a belt runs at, slid to this moment. */
    @SubscribeEvent
    static void frame(RenderFrameEvent.Pre event) {
        GpuTexture texture = atlas;
        ByteBuffer bytes = upload;
        if (texture == null || bytes == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            for (Slide slide : slides) {
                if (slide.shown >= 0) {
                    slide.forget();
                }
            }
            return;
        }
        long time = mc.level.getGameTime();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        try {
            if (texture.isClosed()) {
                off();
                return;
            }
            int levels = Math.min(texture.getMipLevels(), Integer.numberOfTrailingZeros(BeltSlide.SIZE) + 1);
            CommandEncoder encoder = null;
            for (Slide slide : slides) {
                if (!BeltSlide.running(slide.kind, slide.index, time)) {
                    if (slide.shown >= 0 && Math.abs(time - slide.ranAt) > KEPT) {
                        slide.forget();
                    }
                    continue;
                }
                slide.ranAt = time;
                int slid = BeltSlide.slid(slide.kind, slide.index, ran, partial);
                // a tick has passed: the game may have stepped the texture since, at every level
                boolean stepped = ticks != slide.shownIn;
                if (slid == slide.shown && !stepped) {
                    continue; // as it stands
                }
                byte[][] frame = slide.frame(slid, levels);
                if (encoder == null) {
                    encoder = RenderSystem.getDevice().createCommandEncoder();
                }
                for (int level = 0; level < levels; level++) {
                    // a smaller level's pixel is many places wide: written again each half of one the slide has gone, which
                    // keeps every level within half a pixel of its own of the others - a write is what this costs
                    int coarse = Math.max(0, level - 1);
                    if (!stepped && slid >> coarse == slide.written[level] >> coarse) {
                        continue;
                    }
                    int ring = slide.ring(level);
                    int side = (BeltSlide.SIZE >> level) + 2 * ring;
                    bytes.clear().put(frame[level]).flip();
                    encoder.writeToTexture(texture, bytes, level, 0, (slide.x >> level) - ring, (slide.y >> level) - ring, side, side);
                    slide.written[level] = slid;
                }
                slide.shown = slid;
                slide.shownIn = ticks;
            }
        } catch (RuntimeException e) {
            off();
            NookTech.LOGGER.warn("The belts' moving textures are left to the game's own steps", e);
        }
    }
}
