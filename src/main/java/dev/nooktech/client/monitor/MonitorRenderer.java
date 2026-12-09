package dev.nooktech.client.monitor;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.nooktech.NookTech;
import dev.nooktech.client.TecRenderers;
import dev.nooktech.monitor.MonitorControllerBlockEntity;
import dev.nooktech.monitor.MonitorLayout;
import dev.nooktech.monitor.MonitorPalette;
import dev.nooktech.monitor.MonitorScreenBlock;
import dev.nooktech.monitor.MonitorSettings;
import dev.nooktech.monitor.MonitorSymbols;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.client.PhotoTextures;
import dev.nookworks.photo.Photo;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What a Monitor shows, drawn by its controller across its whole screen while it is on: a photo fitted whole with dark
 * bars beside it (or filling the screen, cropped), each fading in over the last; the text and sign on their
 * background; the stock lines - each item's icon, name, count and bar (MonitorStockLayout), red under its threshold; or
 * the visualizer - the sound of the jukebox and note blocks joined to it, as bars, lines, a disc (VisualizerDraw). At full light, as a lit screen is - it reads in the dark - just in front of the panels' white, inside their
 * frame (a pixel in from each edge the frame runs along), under the controller's box. Off, nothing is drawn and the
 * panels are their plain white.
 * <p>
 * Facing any of the four ways: drawn in the screen's own frame - x to the right of one looking at it, y up, z out of it -
 * from the bottom-left corner of its rectangle on the panels' face.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class MonitorRenderer implements BlockEntityRenderer<MonitorControllerBlockEntity, MonitorRenderer.State> {
    public static final Identifier SYMBOLS = NookTech.id("textures/monitor/symbols.png");
    public static final Identifier BLANK = NookTech.id("textures/monitor/blank.png");
    /** The panels' face, from the back of the block: a pixel deep. */
    private static final float FACE = 1.0F / 16.0F;
    /** The frame's width, where it runs along an edge. */
    private static final float FRAME = 1.0F / 16.0F;
    /**
     * How far in front of the panels' face each layer is drawn, from up close: clear of it and of each other. Farther off
     * they are spread by {@link #spread}, as the depth buffer's steps grow: under a shader pack (the user's, 2026-11-12) a
     * screen some forty blocks away flickered, its layers 2 mm apart swapping places.
     */
    private static final float Z_BACK = 0.004F;
    private static final float Z_PHOTO_UNDER = 0.006F;
    private static final float Z_PHOTO = 0.008F;
    private static final float Z_SIGN = 0.010F;
    private static final float Z_TEXT = 0.012F;
    /**
     * The stock lines' icons: in front of the text's plane, squashed flat - a hundredth of their size deep, and never
     * deeper than {@link #MOST_ICON_DEPTH} - so a block's icon stands clear of the text's plane however large the screen
     * (its depth by its size alone, a line's icon three blocks across on a wide screen sank back through the ground).
     */
    private static final float Z_ICON = 0.016F;
    private static final float ICON_DEPTH = 0.01F;
    private static final float MOST_ICON_DEPTH = 0.004F;
    /** Within this many blocks the layers keep their gaps; past it the gaps grow with the square of the distance. */
    private static final double SPREAD_FROM = 24.0;
    /** How long a photo takes to fade in over the last, in ticks. */
    public static final float FADE = 12.0F;
    /** A screen on with nothing to show: near black, a touch of blue, as a projector's empty picture. */
    public static final int EMPTY = 0xFF0D1014;
    public static final int EMPTY_TEXT = 0xFF5C6672;
    public static final int LETTERBOX = 0xFF050607;

    private final Font font;
    private final ItemModelResolver items;

    /** The resources loaded again: a record's sound may be another pack's now, so each is worked out anew. */
    @SubscribeEvent
    static void reloads(net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) {
        event.addListener(NookTech.id("visualizer"),
                (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> VisualizerClient.resourcesChanged());
    }

    @SubscribeEvent
    static void renderers(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER,
                renderers -> TecRenderers.blockEntity(renderers, TecBlockEntities.MONITOR_CONTROLLER.get(), MonitorRenderer::new));
    }

    public static final class State extends BlockEntityRenderState {
        boolean on;
        Direction facing = Direction.NORTH;
        int width;
        int height;
        /** The content's edges, in blocks from the rectangle's bottom-left: inside the frame where it runs. */
        float x0;
        float y0;
        float x1;
        float y1;
        MonitorSettings settings = MonitorSettings.DEFAULT;
        int photoCount;
        @Nullable Identifier photo;
        @Nullable Identifier previous;
        float fade = 1;
        MonitorTextLayout.@Nullable Placed placed;
        MonitorTextLayout.@Nullable Line hint;
        MonitorStockLayout.@Nullable Placed stock;
        /** The visualizer page's shapes, laid out for this frame. */
        final VisualizerDraw.Quads quads = new VisualizerDraw.Quads();
        /** How many times their gaps up close the layers stand apart, at this frame's distance ({@link #spread}). */
        float spread = 1;
        final ItemStackRenderState[] icons = new ItemStackRenderState[dev.nooktech.monitor.MonitorSettings.STOCK_LINES];

        {
            for (int i = 0; i < this.icons.length; i++) {
                this.icons[i] = new ItemStackRenderState();
            }
        }
    }

    MonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MonitorControllerBlockEntity controller, State state, float partialTicks, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(controller, state, partialTicks, camera, breakProgress);
        MonitorLayout.Rect rect = controller.rect();
        state.on = controller.isOn() && !rect.isNone();
        state.photo = null;
        state.previous = null;
        state.placed = null;
        state.hint = null;
        state.stock = null;
        if (!state.on) {
            return;
        }
        state.facing = controller.facing();
        state.width = rect.width();
        state.height = rect.height();
        state.settings = controller.settings();
        // its farthest part about the middle's distance and half its longer side again
        state.spread = spread(this.getRenderBoundingBox(controller).getCenter().distanceTo(camera) + Math.max(state.width, state.height) / 2.0);
        this.edges(controller, state);
        float w = state.x1 - state.x0;
        float h = state.y1 - state.y0;
        if (state.settings.mode() == MonitorSettings.PHOTOS) {
            int[] photos = controller.photos();
            state.photoCount = photos.length;
            if (photos.length == 0) {
                state.hint = MonitorTextLayout.centred(this.font, Component.translatable("gui.nooktech.monitor.screen.no_photos"), w, h,
                        Math.min(0.32F, h * 0.16F));
                return;
            }
            state.photo = picture(controller.currentPhoto());
            Level level = controller.getLevel();
            // in whole ticks first: a float of the whole game time loses the partial tick in a long-lived world (r21 review)
            float since = level == null ? FADE : level.getGameTime() - controller.slideChangedAt() + partialTicks;
            state.fade = Math.clamp(since / FADE, 0.0F, 1.0F);
            if (state.fade < 1 && controller.previousPhoto() > 0) {
                state.previous = picture(controller.previousPhoto());
            }
        } else if (state.settings.mode() == MonitorSettings.STOCK) {
            java.util.List<MonitorControllerBlockEntity.StockLine> lines = controller.stockLines();
            String hint = !controller.stockJoined() ? "gui.nooktech.monitor.screen.stock_not_joined"
                    : lines.isEmpty() ? "gui.nooktech.monitor.screen.no_stock" : null;
            if (hint != null) {
                state.hint = MonitorTextLayout.centred(this.font, Component.translatable(hint), w, h, Math.min(0.32F, h * 0.16F));
                return;
            }
            state.stock = MonitorStockLayout.layout(this.font, lines, w, h);
            for (int i = 0; i < state.icons.length; i++) {
                if (i < state.stock.icons().size()) {
                    this.items.updateForTopItem(state.icons[i], state.stock.icons().get(i).item(), ItemDisplayContext.GUI, controller.getLevel(), null,
                            (int) controller.getBlockPos().asLong() + i);
                } else {
                    state.icons[i].clear();
                }
            }
        } else if (state.settings.mode() == MonitorSettings.VISUALIZER) {
            state.quads.clear();
            if (controller.jukeboxCount() + controller.noteCount() == 0) {
                // nothing joined: its ground alone, and what is missing
                state.hint = MonitorTextLayout.centred(this.font, Component.translatable("gui.nooktech.monitor.screen.no_sources"), w, h,
                        Math.min(0.32F, h * 0.16F));
                return;
            }
            Level level = controller.getLevel();
            // a clock for the falling type: within the hour, so the partial tick is not lost in a long-lived world's time
            double seconds = level == null ? 0 : (level.getGameTime() % 72000L + partialTicks) / 20.0;
            VisualizerDraw.layout(state.quads, state.settings.visualizer(), w, h,
                    VisualizerClient.levelsOf(controller, partialTicks), seconds);
        } else {
            state.placed = MonitorTextLayout.layout(this.font, state.settings, w, h);
        }
    }

    /** Photo {@code photo}'s whole picture, as Nookworks makes it for its largest print; null while it is not here. */
    static @Nullable Identifier picture(int photo) {
        return photo > 0 ? PhotoTextures.texture(photo, Photo.SIZES.getFirst()) : null;
    }

    /** Where the content goes: a frame's width in from each edge of the rectangle the frame runs along. */
    private void edges(MonitorControllerBlockEntity controller, State state) {
        Level level = controller.getLevel();
        BlockPos pos = controller.getBlockPos();
        Direction facing = state.facing;
        BlockState corner = level == null ? null : level.getBlockState(MonitorLayout.panel(pos, facing, 0, 0));
        BlockState farLeft = level == null ? null : level.getBlockState(MonitorLayout.panel(pos, facing, state.width - 1, 0));
        BlockState top = level == null ? null : level.getBlockState(MonitorLayout.panel(pos, facing, 0, state.height - 1));
        state.x0 = framed(farLeft, MonitorScreenBlock.LEFT) ? FRAME : 0;
        state.x1 = state.width - (framed(corner, MonitorScreenBlock.RIGHT) ? FRAME : 0);
        state.y0 = framed(corner, MonitorScreenBlock.DOWN) ? FRAME : 0;
        state.y1 = state.height - (framed(top, MonitorScreenBlock.UP) ? FRAME : 0);
    }

    private static boolean framed(@Nullable BlockState panel, net.minecraft.world.level.block.state.properties.BooleanProperty side) {
        return panel == null || !panel.hasProperty(side) || !panel.getValue(side);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.on) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.rotate(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        // to the bottom-left corner of the rectangle, on the panels' face: the corner panel is the one above, the rest
        // run to the left
        pose.translate(0.5F - state.width, 0.5F, -0.5F + FACE);
        float x0 = state.x0;
        float y0 = state.y0;
        float x1 = state.x1;
        float y1 = state.y1;
        int light = LightCoordsUtil.FULL_BRIGHT;
        MonitorSettings settings = state.settings;
        float spread = state.spread;
        if (settings.mode() == MonitorSettings.PHOTOS) {
            int back = state.photoCount == 0 ? EMPTY : LETTERBOX;
            quad(pose, collector, BLANK, x0, y0, x1, y1, Z_BACK * spread, 0, 0, 1, 1, back, light);
            if (state.hint != null) {
                text(pose, collector, state.hint, x0, y1, EMPTY_TEXT, light, spread);
            }
            if (state.photo != null) {
                if (state.previous != null) {
                    photo(pose, collector, state.previous, settings.fill(), x0, y0, x1, y1, Z_PHOTO_UNDER * spread, 0xFFFFFFFF, light);
                }
                int alpha = Math.max(26, Math.round(state.fade * 255));
                photo(pose, collector, state.photo, settings.fill(), x0, y0, x1, y1, Z_PHOTO * spread, alpha << 24 | 0xFFFFFF, light);
            }
        } else if (settings.mode() == MonitorSettings.STOCK) {
            quad(pose, collector, BLANK, x0, y0, x1, y1, Z_BACK * spread, 0, 0, 1, 1, MonitorStockLayout.BACK, light);
            if (state.hint != null) {
                text(pose, collector, state.hint, x0, y1, EMPTY_TEXT, light, spread);
            }
            MonitorStockLayout.Placed stock = state.stock;
            if (stock != null) {
                // the layout's y runs down from the content's top; the screen's frame runs up from its bottom. The bars'
                // pieces never overlap (MonitorStockLayout#bar), so all are drawn in the one plane
                for (MonitorStockLayout.Box box : stock.boxes()) {
                    quad(pose, collector, BLANK, x0 + box.x0(), y1 - box.y1(), x0 + box.x1(), y1 - box.y0(), Z_SIGN * spread, 0, 0, 1, 1, box.colour(), light);
                }
                for (int i = 0; i < stock.lines().size(); i++) {
                    text(pose, collector, stock.lines().get(i), x0, y1, stock.colours().get(i), light, spread);
                }
                for (int i = 0; i < stock.icons().size() && i < state.icons.length; i++) {
                    MonitorStockLayout.Icon icon = stock.icons().get(i);
                    pose.pushPose();
                    pose.translate(x0 + icon.x(), y1 - icon.y(), Z_ICON * spread);
                    pose.scale(icon.size(), icon.size(), Math.min(icon.size() * ICON_DEPTH, MOST_ICON_DEPTH) * spread);
                    state.icons[i].submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
                    pose.popPose();
                }
            }
        } else if (settings.mode() == MonitorSettings.VISUALIZER) {
            if (state.hint != null) {
                quad(pose, collector, BLANK, x0, y0, x1, y1, Z_BACK * spread, 0, 0, 1, 1,
                        dev.nooktech.monitor.MonitorVisualizer.backArgb(settings.visualizer().back()), light);
                text(pose, collector, state.hint, x0, y1, EMPTY_TEXT, light, spread);
            } else {
                shapes(pose, collector, state.quads, x0, y0, spread, light);
            }
        } else {
            quad(pose, collector, BLANK, x0, y0, x1, y1, Z_BACK * spread, 0, 0, 1, 1, MonitorPalette.argb(settings.backColour()), light);
            MonitorTextLayout.Placed placed = state.placed;
            if (placed != null) {
                int colour = MonitorPalette.argb(settings.textColour());
                if (placed.symbolSize() > 0) {
                    float sheet = MonitorSymbols.SHEET;
                    float u0 = MonitorSymbols.u(placed.symbol()) / sheet;
                    float v0 = MonitorSymbols.v(placed.symbol()) / sheet;
                    float cell = MonitorSymbols.CELL / sheet;
                    float sx = x0 + placed.symbolX();
                    float sy = y1 - placed.symbolY() - placed.symbolSize();
                    quad(pose, collector, SYMBOLS, sx, sy, sx + placed.symbolSize(), sy + placed.symbolSize(), Z_SIGN * spread, u0, v0, u0 + cell, v0 + cell,
                            colour, light);
                }
                for (MonitorTextLayout.Line line : placed.lines()) {
                    text(pose, collector, line, x0, y1, colour, light, spread);
                }
            }
        }
        pose.popPose();
    }

    /**
     * The planes the stock page is drawn in, back to front, at {@code spread}: its ground, the bars, the text, and the back
     * of the deepest icon (half its most depth behind its plane), for tests: each must stand clear of the one behind it.
     */
    public static float[] stockPlanes(float spread) {
        return new float[] {Z_BACK * spread, Z_SIGN * spread, Z_TEXT * spread, (Z_ICON - MOST_ICON_DEPTH / 2) * spread};
    }

    /**
     * How many times their gaps up close the layers stand apart, {@code distance} blocks off: 1 within {@link #SPREAD_FROM},
     * then as the square of the distance, as the depth buffer's steps grow (a pack's, 24 bits from a near plane of 0.05,
     * about 0.0007 there - the 2 mm gaps nearly three of them, and so at every distance). From the screen's front the
     * spread cannot be seen; from the side, at the farthest it is drawn (128), the frontmost layer about half a block out.
     */
    public static float spread(double distance) {
        return distance <= SPREAD_FROM ? 1.0F : (float) (distance / SPREAD_FROM * (distance / SPREAD_FROM));
    }

    /** A photo over the content: fitted whole at four by three, centred with bars beside it, or filling it, cropped. */
    private static void photo(PoseStack pose, SubmitNodeCollector collector, Identifier texture, boolean fill, float x0, float y0, float x1,
            float y1, float z, int colour, int light) {
        float w = x1 - x0;
        float h = y1 - y0;
        float aspect = (float) Photo.WIDTH / Photo.HEIGHT;
        if (fill) {
            float u = 0;
            float v = 0;
            if (w / h > aspect) {
                v = (1 - (h / w) * aspect) / 2; // wider than the photo: its top and bottom cut
            } else {
                u = (1 - (w / h) / aspect) / 2;
            }
            quad(pose, collector, texture, x0, y0, x1, y1, z, u, v, 1 - u, 1 - v, colour, light);
            return;
        }
        float pw = Math.min(w, h * aspect);
        float ph = pw / aspect;
        float px = x0 + (w - pw) / 2;
        float py = y0 + (h - ph) / 2;
        quad(pose, collector, texture, px, py, px + pw, py + ph, z, 0, 0, 1, 1, colour, light);
    }

    /**
     * A quad facing out of the screen, from ({@code x0}, {@code y0}) at its bottom left to ({@code x1}, {@code y1}), of
     * {@code texture} from ({@code u0}, {@code v0}) at its top left to ({@code u1}, {@code v1}), tinted {@code colour}.
     */
    private static void quad(PoseStack pose, SubmitNodeCollector collector, Identifier texture, float x0, float y0, float x1, float y1, float z,
            float u0, float v0, float u1, float v1, int colour, int light) {
        collector.submitCustomGeometry(pose, RenderTypes.text(texture), (at, buffer) -> {
            vertex(at, buffer, x0, y0, z, u0, v1, colour, light);
            vertex(at, buffer, x1, y0, z, u1, v1, colour, light);
            vertex(at, buffer, x1, y1, z, u1, v0, colour, light);
            vertex(at, buffer, x0, y1, z, u0, v0, colour, light);
        });
    }

    /**
     * The visualizer page's shapes, all in one piece of geometry: each quad in its plane - the ground at the back, the
     * shapes, the cuts across the bars in front - from the content's bottom-left corner ({@code left}, {@code foot}).
     */
    private static void shapes(PoseStack pose, SubmitNodeCollector collector, VisualizerDraw.Quads quads, float left, float foot, float spread,
            int light) {
        float[] planes = {Z_BACK * spread, Z_SIGN * spread, Z_TEXT * spread};
        collector.submitCustomGeometry(pose, RenderTypes.text(BLANK), (at, buffer) -> {
            for (int quad = 0; quad < quads.count(); quad++) {
                float z = planes[quads.plane(quad)];
                for (int corner = 0; corner < 4; corner++) {
                    vertex(at, buffer, left + quads.x(quad, corner), foot + quads.y(quad, corner), z, 0.5F, 0.5F, quads.colour(quad, corner), light);
                }
            }
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int colour, int light) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setLight(light);
    }

    /** A line of text, its place given from the content's top-left corner ({@code left}, {@code top}). */
    private void text(PoseStack pose, SubmitNodeCollector collector, MonitorTextLayout.Line line, float left, float top, int colour, int light,
            float spread) {
        pose.pushPose();
        pose.translate(left + line.x(), top - line.y(), Z_TEXT * spread);
        pose.scale(line.scale(), -line.scale(), line.scale());
        collector.submitText(pose, 0, 0, line.text(), false, Font.DisplayMode.POLYGON_OFFSET, light, colour, 0, 0);
        pose.popPose();
    }

    /** Its whole screen, so it is drawn wherever any of the screen is in view. */
    @Override
    public AABB getRenderBoundingBox(MonitorControllerBlockEntity controller) {
        MonitorLayout.Rect rect = controller.rect();
        BlockPos pos = controller.getBlockPos();
        if (rect.isNone()) {
            return new AABB(pos);
        }
        return AABB.encapsulatingFullBlocks(pos, MonitorLayout.panel(pos, controller.facing(), rect.width() - 1, rect.height() - 1));
    }

    /**
     * Drawn whatever section its own block is in: the game files a block entity in its block's section and draws it only
     * while that section is in view, the box above tested only after - so the whole screen went while its controller's
     * section was culled, the rest in plain view (U8-1). Drawn so, it is still culled by the box.
     */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** Seen from as far as a large screen is worth seeing. */
    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public boolean shouldRender(MonitorControllerBlockEntity controller, Vec3 camera) {
        return this.getRenderBoundingBox(controller).getCenter().closerThan(camera, this.getViewDistance());
    }
}
