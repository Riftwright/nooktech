package dev.nooktech.packing;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.carry.CarriedBlock;
import dev.nookworks.registry.ModDataComponents;
import dev.nookworks.storage.StorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A packed Storage Barrel set down: the barrel it holds, everything in it (Nookworks' carried block), until it is opened
 * ({@link PackedBarrelBlock#open}) or broken - when its loot table gives back the packed item with this inside, spared as
 * Nookworks' whole barrel item is spared (its components, {@link #collectImplicitComponents}).
 */
public class PackedBarrelBlockEntity extends BlockEntity {
    private @Nullable CarriedBlock carried;
    /** Where it was packed; null for one packed before this was kept, or made by a command. */
    private net.minecraft.core.@Nullable GlobalPos packedAt;

    public PackedBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.PACKED_STORAGE_BARREL.get(), pos, state);
    }

    /** The barrel inside, or null for none (a packed block made by a command). */
    public @Nullable CarriedBlock carried() {
        return this.carried;
    }

    public void setCarried(@Nullable CarriedBlock carried) {
        this.carried = carried;
        this.setChanged();
    }

    /** Where it was packed, or null where that is not known. */
    public net.minecraft.core.@Nullable GlobalPos packedAt() {
        return this.packedAt;
    }

    public void setPackedAt(net.minecraft.core.@Nullable GlobalPos packedAt) {
        this.packedAt = packedAt;
        this.setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.carried != null) {
            output.store("carried", CarriedBlock.CODEC, this.carried);
        }
        output.storeNullable("packed_at", net.minecraft.core.GlobalPos.CODEC, this.packedAt);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.carried = input.read("carried", CarriedBlock.CODEC).orElse(null);
        this.packedAt = input.read("packed_at", net.minecraft.core.GlobalPos.CODEC).orElse(null);
    }

    /** The barrel inside, and the damage resistance of Nookworks' whole barrel item, for the item it is broken into. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (this.carried != null) {
            components.set(ModDataComponents.CARRIED_BLOCK.get(), this.carried);
            if (this.packedAt != null) {
                components.set(dev.nooktech.registry.TecComponents.PACKED_AT.get(), this.packedAt);
            }
            if (this.level != null) {
                this.level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).get(StorageBlockEntity.WHOLE_RESISTS)
                        .ifPresent(types -> components.set(DataComponents.DAMAGE_RESISTANT, new DamageResistant(types)));
            }
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        this.carried = components.get(ModDataComponents.CARRIED_BLOCK.get());
        this.packedAt = components.get(dev.nooktech.registry.TecComponents.PACKED_AT.get());
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("carried");
        output.discard("packed_at");
    }
}
