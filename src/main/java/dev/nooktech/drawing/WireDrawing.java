package dev.nooktech.drawing;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What the Wire Drawer draws an item into: the item data map {@code nooktech:wire_drawing}
 * ({@code data/<namespace>/data_maps/item/wire_drawing.json}), which a datapack can add to or change as it can Nookworks'
 * machine maps (its crushing, its milling): one of the item gives {@code count} of {@code result}. The add-on's own map
 * draws any ingot of {@code #c:ingots/copper} into four Copper Wire and of {@code #c:ingots/iron} into four Iron Wire, so
 * another mod's copper draws as vanilla's does.
 */
public record WireDrawing(Holder<Item> result, int count) {
    public static final Codec<WireDrawing> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("result").forGetter(WireDrawing::result),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(WireDrawing::count)).apply(i, WireDrawing::new));

    /** Synced to the players, so a screen's slot knows what goes in it as the machine does (SlotRules). */
    public static final DataMapType<Item, WireDrawing> MAP = DataMapType.builder(NookTech.id("wire_drawing"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /**
     * What {@code stack} draws into, or null for nothing: nor a result of a part switched off, as Nookworks' Crusher makes
     * no flour with its kitchen off (with the Wire Drawer's part off its wires are made by nothing).
     */
    public static @Nullable WireDrawing of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        WireDrawing drawing = stack.typeHolder().getData(MAP);
        return drawing != null && TecParts.enabled(drawing.result().value()) ? drawing : null;
    }

    /** What one item draws into: no more than a stack of it, whatever a datapack asks. */
    public ItemStack output() {
        return new ItemStack(this.result, Math.min(this.count, new ItemStack(this.result).getMaxStackSize()));
    }

    /** Every item the map draws, one of it, beside what it draws into: JEI's page, in the registry's order. */
    public static List<ItemStack[]> recipes() {
        List<ItemStack[]> recipes = new ArrayList<>();
        BuiltInRegistries.ITEM.listElements().forEach(holder -> {
            ItemStack input = new ItemStack(holder);
            WireDrawing drawing = of(input);
            if (drawing != null && TecParts.enabled(holder.value())) {
                recipes.add(new ItemStack[] {input, drawing.output()});
            }
        });
        return recipes;
    }

    @EventBusSubscriber(modid = NookTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterDataMapTypesEvent event) {
            event.register(MAP);
        }

        private Registration() {}
    }
}
