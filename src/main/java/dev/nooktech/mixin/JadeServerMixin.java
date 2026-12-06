package dev.nooktech.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import dev.nooktech.upgrade.MachineContext;
import dev.nooktech.upgrade.Upgrades;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;

/**
 * Nookworks' Jade lines are worked out on the server as the machine looked at (MachineContext), as its tick and its
 * screen's numbers are: a geared Crusher's job is read against its geared length, not Nookworks' own (a gold gear's
 * Crusher read 0 to 48% and was done; a velarium one's 0 to 5%). Its status() and the Printing Press's jade() are both
 * read here, outside any tick. Under them, what the machine is fitted with or its power setting (Upgrades.jadeLine), as
 * its screen shows. Loaded only with Jade, as Nookworks' plugin is; nothing without it.
 */
@Pseudo
@Mixin(targets = "dev.nookworks.compat.jade.NookworksJadePlugin$Server")
abstract class JadeServerMixin {
    /** Where Nookworks' provider puts its lines, as its client reads them. */
    @Unique
    private static final String LINES = "NookworksLines";

    @WrapMethod(method = "appendServerData(Lnet/minecraft/nbt/CompoundTag;Lsnownee/jade/api/BlockAccessor;)V")
    private void nooktech$asTheMachine(CompoundTag data, BlockAccessor accessor, Operation<Void> original) {
        BlockEntity machine = accessor.getBlockEntity();
        if (machine == null || Upgrades.kindOf(machine) == null) {
            original.call(data, accessor);
            return;
        }
        MachineContext.run(machine, () -> original.call(data, accessor));
        // under the status, what it is fitted with or set to: the screen shows it, Jade did not
        Component line = Upgrades.jadeLine(machine);
        if (line != null) {
            var ops = accessor.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ListTag lines = data.getList(LINES).orElseGet(ListTag::new);
            ComponentSerialization.CODEC.encodeStart(ops, line).result().ifPresent(lines::add);
            data.put(LINES, lines);
        }
    }
}
