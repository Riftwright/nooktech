package dev.nooktech.client;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.quench.SteelQuenching;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * How steel being quenched looks (dev.nooktech.quench): a red-hot Steel Ingot as it cools where nothing touches it - in a
 * chest or a hopper the server does not look at it, so the client works it out from Nookworks' stamp, as Nookworks' own
 * red-hot ingot does - glowing while hot (items/red_hot_steel_ingot.json's {@code nooktech:still_hot}), a plain ingot's
 * look once cool, and the seconds of heat left under its name in Nookworks' own words; and brine in its cauldron, vanilla's
 * water tinted the pale grey-green of salt water (tint index 0 of the cauldron's content).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class RedHotSteelLook {
    /** Brine's tint: water whitened with salt, a little grey-green. */
    public static final int BRINE = 0xFF9CC4C0;

    public record StillHot() implements ConditionalItemModelProperty {
        public static final MapCodec<StillHot> MAP_CODEC = MapCodec.unit(new StillHot());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            ClientLevel world = level != null ? level : Minecraft.getInstance().level;
            return world == null || SteelQuenching.isHot(stack, world.getGameTime());
        }

        @Override
        public MapCodec<StillHot> type() {
            return MAP_CODEC;
        }
    }

    @EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent
        static void properties(RegisterEvent event) {
            event.register(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, NookTech.id("still_hot"), () -> StillHot.MAP_CODEC);
        }

        @SubscribeEvent
        static void tints(RegisterColorHandlersEvent.BlockTintSources event) {
            event.register(List.of(new BlockTintSource() {
                @Override
                public int color(BlockState state) {
                    return BRINE;
                }

                @Override
                public Set<Property<?>> relevantProperties() {
                    return Set.of();
                }
            }), TecBlocks.BRINE_CAULDRON.get());
        }

        private Registration() {}
    }

    @SubscribeEvent
    static void tooltip(ItemTooltipEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !event.getItemStack().is(TecItems.RED_HOT_STEEL_INGOT.get())) {
            return;
        }
        long left = SteelQuenching.heatLeft(event.getItemStack(), level.getGameTime());
        event.getToolTip().add(left > 0
                ? Component.translatable("tooltip.nookworks.red_hot.hot", (left + 19) / 20).withStyle(ChatFormatting.GOLD)
                : Component.translatable("tooltip.nookworks.red_hot.cooled").withStyle(ChatFormatting.GRAY));
    }

    private RedHotSteelLook() {}
}
