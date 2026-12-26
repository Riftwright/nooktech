package dev.nooktech.steel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What the Arc Furnace melts into lava: the item data map {@code nooktech:arc_melting}
 * ({@code data/<namespace>/data_maps/item/arc_melting.json}), which a datapack or another mod can add to or change as it
 * can the Wire Drawer's map and Nookworks' machine maps (the user, 2026-12-26: 「アーク炉で溶かせるアイテムはあとから気が変わる
 * かもしれないから、変更とか追加できるような作りにしておいて。他のmodにも対応できるようにしておきたいし。」). One of the item
 * melts into {@code lava} mB. Its time is the lava's: {@link #FE_PER_MB} FE a millibucket at the furnace's own power - more
 * than Nookworks' Generator gets back out of it ({@link dev.nooktech.machine.GeneratorLava#FE_PER_MB}), so stone melted
 * and burnt again never pays for itself at the two mods' settings as made (the user, the same day:
 * 「丸石溶かすのにそこそこエネルギー消費するようにして、ちょっとマイナス収支になるくらいにしよう」) - unless an entry gives
 * {@code ticks} of its own. The add-on's own map melts any
 * {@code #c:cobblestones}, any {@code #c:stones} and its Slag, 40 mB each: 25 of them a bucket.
 */
public record ArcMelting(int lava, Optional<Integer> time) {
    /** What a millibucket of lava costs to melt, in FE, at the Arc Furnace's x1: a million a bucket. */
    public static final int FE_PER_MB = 1_000;
    /** The most one item melts into: a bucket. */
    public static final int MOST = 1_000;

    public static final Codec<ArcMelting> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, MOST).fieldOf("lava").forGetter(ArcMelting::lava),
            Codec.intRange(1, 72_000).optionalFieldOf("ticks").forGetter(ArcMelting::time)).apply(i, ArcMelting::new));

    /** Synced to the players, so a screen's slot knows what goes in it as the machine does (SlotRules). */
    public static final DataMapType<Item, ArcMelting> MAP = DataMapType.builder(NookTech.id("arc_melting"), Registries.ITEM, CODEC)
            .synced(CODEC, false).build();

    /** Melting {@code lava} mB at the usual cost. */
    public ArcMelting(int lava) {
        this(lava, Optional.empty());
    }

    /** What {@code stack} melts into, or null for nothing. */
    public static @Nullable ArcMelting of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.typeHolder().getData(MAP);
    }

    /** Ungeared ticks one item takes: its entry's own, or its lava's at {@link #FE_PER_MB}, rounded up. */
    public int ticks() {
        return this.time.orElseGet(() -> standardTicks(this.lava));
    }

    /** Ungeared ticks {@code lava} mB take at {@link #FE_PER_MB}, rounded up. */
    public static int standardTicks(int lava) {
        return Math.max(1, (lava * FE_PER_MB + ArcFurnaceBlockEntity.FE_PER_TICK - 1) / ArcFurnaceBlockEntity.FE_PER_TICK);
    }

    /**
     * Every item the map melts, one of each, gathered by what it melts into: JEI's and REI's page, an entry a row, its
     * items in the registry's order (the stones of one tag in one slot, turning).
     */
    public static Map<ArcMelting, List<ItemStack>> recipes() {
        Map<ArcMelting, List<ItemStack>> recipes = new LinkedHashMap<>();
        BuiltInRegistries.ITEM.listElements().forEach(holder -> {
            ItemStack input = new ItemStack(holder);
            ArcMelting melting = of(input);
            if (melting != null && ArcFurnaceBlockEntity.melts(input)) {
                recipes.computeIfAbsent(melting, m -> new ArrayList<>()).add(input);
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
