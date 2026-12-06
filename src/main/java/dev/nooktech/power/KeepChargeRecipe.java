package dev.nooktech.power;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.nooktech.NookTech;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A shaped recipe whose result keeps the charge of the batteries it is made from: two Batteries made into a Large
 * Battery bring their power with them, added up and held to what the result holds - a vanilla shaped recipe's result
 * came out empty, and up to two billion FE went with no word. Otherwise it is vanilla's shaped recipe (its grid, its
 * matching, the recipe book's display and filling the grid from it, JEI's page), so it works the same in a crafting
 * table, by a shift-click and in vanilla's Crafter. Written as {@code nooktech:keep_charge}, with a shaped recipe's
 * fields.
 */
public class KeepChargeRecipe extends ShapedRecipe {
    private static final MapCodec<KeepChargeRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> o.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(o -> o.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> o.made)).apply(i, KeepChargeRecipe::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, KeepChargeRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, o -> o.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, o -> o.bookInfo,
            ShapedRecipePattern.STREAM_CODEC, o -> o.pattern,
            ItemStackTemplate.STREAM_CODEC, o -> o.made,
            KeepChargeRecipe::new);

    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, NookTech.MODID);
    /** Typed as a shaped recipe's serializer, which its getSerializer must return (as Nookworks' BlastHeatingRecipe's). */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedRecipe>> SERIALIZER = SERIALIZERS.register("keep_charge",
            () -> new RecipeSerializer<>(MAP_CODEC.xmap(recipe -> (ShapedRecipe) recipe, recipe -> (KeepChargeRecipe) recipe),
                    STREAM_CODEC.map(recipe -> (ShapedRecipe) recipe, recipe -> (KeepChargeRecipe) recipe)));

    /** Its result, as written (ShapedRecipe keeps its own to itself). */
    private final ItemStackTemplate made;

    public KeepChargeRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, ShapedRecipePattern pattern,
            ItemStackTemplate result) {
        super(commonInfo, bookInfo, pattern, result);
        this.made = result;
    }

    /** The result, holding what the batteries in the grid held between them, up to what it holds itself. */
    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack made = super.assemble(input);
        long charge = 0;
        for (int slot = 0; slot < input.size(); slot++) {
            charge += BatteryItem.charge(input.getItem(slot));
        }
        long room = made.getItem() instanceof BatteryItem battery ? battery.capacity() : Integer.MAX_VALUE;
        int kept = (int) Math.min(charge, room);
        if (kept > 0) {
            made.set(ModDataComponents.HELD_ENERGY.get(), kept);
        }
        return made;
    }

    @Override
    public RecipeSerializer<ShapedRecipe> getSerializer() {
        return SERIALIZER.get();
    }
}
