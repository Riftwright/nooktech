package dev.nooktech.client;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.MapCodec;

import dev.nooktech.NookTech;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryItem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;

/**
 * How full a battery's item shows its gauge: the segments the battery would light set down (BatteryBlock#segments),
 * from the charge its item keeps - none for one fresh from the bench, six for a full one - so its icon, in a hand, an
 * item frame or on the ground, says what the bar under it says. Read by its items' range dispatch
 * ({@code items/battery.json}, written by tools/gen_models.py) as {@code nooktech:charge}.
 */
public record BatteryCharge() implements RangeSelectItemModelProperty {
    public static final Identifier TYPE = NookTech.id("charge");
    public static final MapCodec<BatteryCharge> MAP_CODEC = MapCodec.unit(new BatteryCharge());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return stack.getItem() instanceof BatteryItem battery ? BatteryBlock.segments(BatteryItem.charge(stack), battery.capacity()) : 0;
    }

    @Override
    public MapCodec<BatteryCharge> type() {
        return MAP_CODEC;
    }
}
