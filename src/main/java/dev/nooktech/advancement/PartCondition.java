package dev.nooktech.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * {@code nooktech:part}: true while the part of the add-on it names is on (TecParts). On a recipe or an advancement of
 * that part's things, so a part switched off is made by nothing and earns nothing.
 */
public record PartCondition(String part) implements ICondition {
    public static final MapCodec<PartCondition> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("part").forGetter(PartCondition::part)).apply(i, PartCondition::new));
    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, NookTech.MODID);

    static {
        CONDITIONS.register("part", () -> CODEC);
    }

    @Override
    public boolean test(IContext context) {
        return TecParts.enabled(this.part);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
