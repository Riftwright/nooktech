package dev.nooktech.client.loom;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

import org.jspecify.annotations.Nullable;

import dev.nooktech.loom.BannerDesign;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.CommonColors;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;

/**
 * A banner design drawn flat, as the game's own textures have it: a banner's cloth (its front, 20 x 40 of the texture)
 * or a shield's face (12 x 22), {@code scale} screen pixels to a texture's one. Each pattern's texture is white where
 * the pattern is, so it is drawn tinted with its layer's colour; a layer may be drawn faint ({@code alpha}), which is
 * how the design screen shows which layer the pointer is on, or not at all (0), as a hidden one is.
 */
public final class BannerArt {
    public static final int FLAG_W = 20;
    public static final int FLAG_H = 40;
    public static final int SHIELD_W = 12;
    public static final int SHIELD_H = 22;
    private static final IntUnaryOperator SOLID = layer -> 0xFF;
    private static final Map<DyeColor, Item> DYES = new EnumMap<>(DyeColor.class);

    private BannerArt() {}

    /** The pattern of id {@code id}, as the client's world knows it; null for one it does not. */
    public static @Nullable Holder<BannerPattern> pattern(Identifier id) {
        var level = Minecraft.getInstance().level;
        return level == null ? null
                : level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, id)).orElse(null);
    }

    /** The dye of {@code colour}: the first item of the game's that is that dye (another mod's dyes after the game's). */
    public static Item dye(DyeColor colour) {
        if (DYES.isEmpty()) {
            for (Item item : BuiltInRegistries.ITEM) {
                DyeColor of = new ItemStack(item).get(DataComponents.DYE);
                if (of != null) {
                    DYES.putIfAbsent(of, item);
                }
            }
        }
        return DYES.getOrDefault(colour, Items.AIR);
    }

    public static void cloth(GuiGraphicsExtractor g, int x, int y, float scale, DyeColor base, List<BannerDesign.Layer> layers) {
        cloth(g, x, y, scale, base, layers, SOLID);
    }

    /** The banner's cloth at ({@code x}, {@code y}), each layer {@code i} drawn at {@code alpha(i)} of 255. */
    public static void cloth(GuiGraphicsExtractor g, int x, int y, float scale, DyeColor base, List<BannerDesign.Layer> layers, IntUnaryOperator alpha) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.fill(0, 0, FLAG_W, FLAG_H, 0xFF000000 | CommonColors.TEXTURE_TINT_COLORS.pick(base));
        g.enableScissor(0, 0, FLAG_W, FLAG_H);
        for (int i = 0; i < layers.size(); i++) {
            Holder<BannerPattern> pattern = pattern(layers.get(i).pattern());
            int a = alpha.applyAsInt(i);
            if (pattern != null && a > 0) {
                layer(g, Sheets.getBannerSprite(pattern), layers.get(i).colour(), a);
            }
        }
        g.disableScissor();
        g.pose().popMatrix();
    }

    /** A shield's face at ({@code x}, {@code y}) bearing the design, as a shield crafted with the banner does. */
    public static void shield(GuiGraphicsExtractor g, int x, int y, float scale, DyeColor base, List<BannerDesign.Layer> layers, IntUnaryOperator alpha) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.enableScissor(0, 0, SHIELD_W, SHIELD_H);
        g.blitSprite(GuiPipeline.TEXTURED, g.getSprite(Sheets.SHIELD_BASE), -1, -1, 64, 64);
        layer(g, Sheets.SHIELD_PATTERN_BASE, base, 0xFF);
        for (int i = 0; i < layers.size(); i++) {
            Holder<BannerPattern> pattern = pattern(layers.get(i).pattern());
            int a = alpha.applyAsInt(i);
            if (pattern != null && a > 0) {
                layer(g, Sheets.getShieldSprite(pattern), layers.get(i).colour(), a);
            }
        }
        g.disableScissor();
        g.pose().popMatrix();
    }

    /** One pattern's texture, its face at the origin (a texture's face starts a pixel in, past the model's edge). */
    private static void layer(GuiGraphicsExtractor g, SpriteId sprite, DyeColor colour, int alpha) {
        g.blitSprite(GuiPipeline.TEXTURED, g.getSprite(sprite), -1, -1, 64, 64, (alpha & 0xFF) << 24 | CommonColors.TEXTURE_TINT_COLORS.pick(colour) & 0xFFFFFF);
    }
}
