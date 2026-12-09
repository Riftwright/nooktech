package dev.nooktech.client;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.packing.PackedBarrelBlock;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A packed Storage Barrel's item wears the tag of the barrel inside, as the packed block set down does
 * (items/packed_storage_barrel.json selects on {@code nooktech:packed_tier}: iron, gold, diamond, netherite or velarium;
 * "none" for an item with no barrel in it, which wears a plain tag).
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class PackedTierLook {
    public record PackedTier() implements SelectItemModelProperty<String> {
        public static final SelectItemModelProperty.Type<PackedTier, String> TYPE =
                SelectItemModelProperty.Type.create(MapCodec.unit(new PackedTier()), Codec.STRING);

        @Override
        public String get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
            CarriedBlock carried = stack.get(ModDataComponents.CARRIED_BLOCK.get());
            return carried == null ? "none" : PackedBarrelBlock.Tier.of(carried).getSerializedName();
        }

        @Override
        public Codec<String> valueCodec() {
            return Codec.STRING;
        }

        @Override
        public SelectItemModelProperty.Type<PackedTier, String> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    static void properties(RegisterEvent event) {
        event.register(ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, NookTech.id("packed_tier"), () -> PackedTier.TYPE);
    }

    private PackedTierLook() {}
}
