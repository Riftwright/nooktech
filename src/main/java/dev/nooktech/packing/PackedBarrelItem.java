package dev.nooktech.packing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecText;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.storage.StorageContents;
import dev.nookworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * A Packed Storage Barrel (梱包された大容量樽, {@link Packing}): a Nookworks Storage Barrel and everything in it, in
 * Nookworks' carried-block component. Named after the barrel; its tooltip says what it holds, as Nookworks words it. Set
 * down - by hand, or by a Block Placer - it stands packed ({@link PackedBarrelBlock}), opened by a hand.
 * It keeps as Nookworks' whole barrel item keeps: one to a slot, into no container item, never despawning (its damage
 * resistance is set when it is packed).
 */
public class PackedBarrelItem extends BlockItem {
    public PackedBarrelItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    /** Named after the barrel: its own name if it was given one ("Packed Ore"), else its kind ("Packed Iron Storage Barrel"). */
    @Override
    public Component getName(ItemStack stack) {
        CarriedBlock carried = stack.get(ModDataComponents.CARRIED_BLOCK.get());
        if (carried == null) {
            return super.getName(stack);
        }
        Component named = customName(carried);
        return Component.translatable("item.nooktech.packed_storage_barrel.of", named != null ? named : carried.name());
    }

    /** The kinds its tooltip names, the most held first. */
    private static final int SHOWN = 3;

    /** What the barrel holds, read from its saved data as Nookworks saves it ("Storage", "contents"); null for none. */
    static @Nullable StorageContents contents(CarriedBlock carried, HolderLookup.@Nullable Provider registries) {
        CompoundTag data = carried.parts().getFirst().data();
        if (data == null || registries == null) {
            return null;
        }
        Tag saved = data.getCompoundOrEmpty("Storage").get("contents");
        return saved == null ? null : StorageContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), saved).result().orElse(null);
    }

    /** The name the barrel was given (an anvil's, kept in its data as "CustomName"), or null. */
    static @Nullable Component customName(CarriedBlock carried) {
        CompoundTag data = carried.parts().getFirst().data();
        if (data == null || !data.contains("CustomName")) {
            return null;
        }
        return ComponentSerialization.CODEC.parse(NbtOps.INSTANCE, data.get("CustomName")).result().orElse(null);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        CarriedBlock carried = stack.get(ModDataComponents.CARRIED_BLOCK.get());
        if (carried == null) {
            lines.accept(Component.translatable("tooltip.nooktech.packed_storage_barrel.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (customName(carried) != null) {
            lines.accept(carried.name().copy().withStyle(ChatFormatting.GRAY)); // its kind, under the name it was given
        }
        StorageContents contents = contents(carried, context.registries());
        if (contents != null && !contents.isEmpty()) {
            // Nookworks' own words for a barrel item's contents, then what it holds most of
            lines.accept(Component.translatable("tooltip.nookworks.storage.contents", TecText.number(contents.totalItems()),
                    contents.entries().size()).withStyle(ChatFormatting.GRAY));
            List<ItemStack> kinds = new ArrayList<>();
            for (StorageContents.Entry entry : contents.entries()) {
                ItemStack same = kinds.stream().filter(kind -> ItemStack.isSameItemSameComponents(kind, entry.item())).findFirst().orElse(null);
                if (same != null) {
                    same.setCount((int) Math.min(Integer.MAX_VALUE, (long) same.getCount() + entry.count()));
                } else {
                    kinds.add(entry.item().copyWithCount(entry.count()));
                }
            }
            kinds.sort(Comparator.comparingInt(ItemStack::getCount).reversed());
            for (ItemStack kind : kinds.subList(0, Math.min(SHOWN, kinds.size()))) {
                lines.accept(Component.translatable("tooltip.nooktech.packed_storage_barrel.line", kind.getHoverName(),
                        TecText.number(kind.getCount())).withStyle(ChatFormatting.GRAY));
            }
            if (kinds.size() > SHOWN) {
                lines.accept(Component.translatable("tooltip.nooktech.packed_storage_barrel.more", kinds.size() - SHOWN)
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        lines.accept(Component.translatable("tooltip.nooktech.packed_storage_barrel.unpack").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    /** It may hold a world's worth of things: on the ground it waits, as Nookworks' whole barrel does. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    /** A packed item with nothing in it (the creative tab's) sets nothing down. */
    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getItemInHand().get(ModDataComponents.CARRIED_BLOCK.get()) == null) {
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }
}
