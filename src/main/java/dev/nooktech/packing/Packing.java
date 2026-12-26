package dev.nooktech.packing;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecItems;
import dev.nookworks.block.BlockSounds;
import dev.nookworks.block.StorageBlock;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.carry.Carrying;
import dev.nookworks.feature.Permission;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.storage.StorageBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Packing a Nookworks Storage Barrel whole (the user, 2026-11-10, DECISIONS "Baler packing: the spec"): a Packing Wrap
 * used on one packs it where it stands, with everything in it, through Nookworks' carried blocks (its name, its tier,
 * its contents; claims asked as a hand's taking asks them): the barrel is a Packed Storage Barrel block there, the wrap
 * used up, and broken it is the packed item to carry (the user, 2026-11-12: 「まず…梱包された大容量樽に変える（この
 * 時点では、まだワールドにブロックとして存在）→それを壊して拾うとインベントリに入る」; before, the wrap put the packed
 * item straight into the inventory). Set down, by hand or by a Block Placer, it stands packed ({@link PackedBarrelBlock})
 * until a hand opens it: then it is the barrel again, and the wrap is gone.
 * <p>
 * Only Nookworks' Storage Barrels: the wrap is the part cardboard plays, priced for them (「NWの大容量樽専用・使い捨て・
 * それなりのコスト」). Nookworks' rule that barrels are not carried full has this one way round it, earned by the steelworks. A packed barrel keeps as Nookworks keeps a barrel that leaves whole: one to a slot, into no barrel,
 * crate, shulker box or bundle, never despawning, spared by fire, lava, explosions and cactus.
 */
public final class Packing {
    /** Whether {@code state} is a Nookworks Storage Barrel, the one thing a Packing Wrap packs. */
    public static boolean packs(BlockState state) {
        return state.getBlock() instanceof StorageBlock;
    }

    /**
     * Packs the barrel at {@code pos} where it stands (server side), {@code player} having clicked its {@code face}: a
     * Packed Storage Barrel block in its place holding it, facing {@code toward} - its tag toward the one who packed it.
     * Whether it was packed; refused, {@code player} is told why and the barrel stands as it was. Asked both ways a
     * hand's carrying asks: the barrel taken as one who may break it (Carrying), the packing put in its place as one who
     * may place there. Nothing is used up here: the caller takes the wrap.
     */
    public static boolean pack(ServerLevel level, BlockPos pos, Direction face, Direction toward, @Nullable Player player) {
        if (!packs(level.getBlockState(pos))) {
            tell(player, Component.translatable("message.nooktech.packing.only_barrels"));
            return false;
        }
        Carrying.Check check = Carrying.check(level, pos, player);
        if (!check.isOk()) {
            tell(player, reason(check.why(), check.reason()));
            return false;
        }
        BlockState packing = TecBlocks.PACKED_STORAGE_BARREL.get().defaultBlockState()
                .setValue(PackedBarrelBlock.FACING, toward.getAxis().isHorizontal() ? toward : Direction.NORTH);
        if (!Permission.mayPlace(level, pos, face, player != null ? player : Permission.actor(level, null), packing)) {
            tell(player, Component.translatable("message.nooktech.packing.not_yours"));
            return false;
        }
        Optional<CarriedBlock> taken = Carrying.take(level, pos, player);
        if (taken.isEmpty()) {
            tell(player, Carrying.Why.NOT_CARRIABLE.text());
            return false;
        }
        CarriedBlock carried = taken.get();
        level.setBlock(pos, packing.setValue(PackedBarrelBlock.TIER, PackedBarrelBlock.Tier.of(carried)), Block.UPDATE_ALL);
        net.minecraft.core.GlobalPos at = net.minecraft.core.GlobalPos.of(level.dimension(), pos.immutable());
        if (level.getBlockEntity(pos) instanceof PackedBarrelBlockEntity block) {
            block.setCarried(carried);
            block.setPackedAt(at);
        } else { // the cell would not take the packing (another mod's hand in it): the packed item there, never lost
            ItemStack item = packed(level, carried);
            item.set(dev.nooktech.registry.TecComponents.PACKED_AT.get(), at);
            net.minecraft.world.level.block.Block.popResource(level, pos, item);
        }
        level.playSound(null, pos, BlockSounds.event(SoundEvents.WOOL.placeSound()), SoundSource.BLOCKS, 1.0F, 0.8F);
        level.playSound(null, pos, BlockSounds.event(SoundEvents.CHAIN.placeSound()), SoundSource.BLOCKS, 0.8F, 1.1F);
        return true;
    }

    /** A Packed Storage Barrel holding {@code carried}, spared by what spares Nookworks' whole barrel item. */
    public static ItemStack packed(ServerLevel level, CarriedBlock carried) {
        ItemStack packed = new ItemStack(TecItems.PACKED_STORAGE_BARREL.get());
        packed.set(ModDataComponents.CARRIED_BLOCK.get(), carried);
        level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).get(StorageBlockEntity.WHOLE_RESISTS)
                .ifPresent(types -> packed.set(DataComponents.DAMAGE_RESISTANT, new DamageResistant(types)));
        return packed;
    }

    /**
     * Sets the barrel {@code carried} down at {@code at} (server side), facing {@code toward} if it faces sideways: whether
     * it stood. Refused, {@code player} is told why and nothing changes. Only what a wrap packs comes out of one
     * ({@link #unpacks}).
     */
    public static boolean unpack(ServerLevel level, BlockPos at, Direction toward, CarriedBlock carried, @Nullable Player player) {
        if (!unpacks(carried)) {
            tell(player, Carrying.Why.NOT_CARRIABLE.text());
            return false;
        }
        Carrying.Put put = Carrying.put(level, at, turnToFace(carried.state(), toward), carried, player);
        if (!put.placed()) {
            tell(player, put.reason() != null ? put.reason() : Carrying.Why.BLOCKED.text());
            return false;
        }
        BlockSounds.play(level, null, at, carried.state().getSounds(level).placeSound(), SoundSource.BLOCKS, 1.0F, 0.9F);
        level.playSound(null, at, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.7F, 0.9F);
        return true;
    }

    /**
     * Whether {@code carried} is what a wrap packs, as {@link #pack} leaves it: one Storage Barrel, where the packing
     * stands. A packed item made up to hold something else - a creative player's who is no operator - set it down
     * with its data under an empty hand: a command block with its command, or barrels by the dozen at places of its
     * choosing, set as the one who opened it (Nookworks' whole review of 2026-12-24, passed on, and the reading after).
     */
    public static boolean unpacks(CarriedBlock carried) {
        return carried.parts().size() == 1 && carried.parts().get(0).offset().equals(BlockPos.ZERO) && packs(carried.parts().get(0).state());
    }

    /** The turn that sets a block facing sideways facing {@code toward}; none for one facing up or down, or not at all. */
    public static Rotation turnToFace(BlockState state, Direction toward) {
        Direction facing = state.getOptionalValue(BlockStateProperties.FACING)
                .or(() -> state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING)).orElse(null);
        if (facing == null || !facing.getAxis().isHorizontal() || !toward.getAxis().isHorizontal()) {
            return Rotation.NONE;
        }
        for (Rotation turn : Rotation.values()) {
            if (turn.rotate(facing) == toward) {
                return turn;
            }
        }
        return Rotation.NONE;
    }

    /** Why a barrel is not packed: the wrap's own words where a carrier's would read wrong, else Nookworks'. */
    static Component reason(Carrying.@Nullable Why why, @Nullable Component given) {
        if (why == Carrying.Why.TOO_MUCH) {
            return Component.translatable("message.nooktech.packing.too_much");
        }
        if (why == Carrying.Why.NOT_YOURS) {
            return Component.translatable("message.nooktech.packing.not_yours");
        }
        return given != null ? given : Carrying.Why.NOT_CARRIABLE.text();
    }

    static void tell(@Nullable Player player, Component message) {
        if (player != null) {
            player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.RED));
        }
    }

    private Packing() {}
}
