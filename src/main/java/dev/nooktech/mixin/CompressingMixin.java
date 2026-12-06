package dev.nooktech.mixin;

import java.util.LinkedHashSet;
import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import dev.nooktech.machine.Renewables;
import dev.nookworks.recycling.Compressing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Nookworks' Compressor presses what a crafting table packs nine into one of; the add-on adds what no crafting recipe
 * should make by hand ({@link Renewables#pressed}): cobblestone pressed into cobbled deepslate. Both what a press makes
 * and the list its clients are told of, so the slot takes it.
 */
@Mixin(Compressing.class)
abstract class CompressingMixin {
    @ModifyReturnValue(method = "result(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"))
    private static ItemStack nooktech$pressed(ItemStack out, ServerLevel level, ItemStack one) {
        return out.isEmpty() ? Renewables.pressed(one) : out;
    }

    @ModifyReturnValue(method = "compressible(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/Set;", at = @At("RETURN"))
    private static Set<Item> nooktech$alsoPressed(Set<Item> presses) {
        Set<Item> all = new LinkedHashSet<>(presses);
        all.addAll(Renewables.pressed().keySet());
        return Set.copyOf(all);
    }
}
