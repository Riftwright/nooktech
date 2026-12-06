package dev.nooktech.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import dev.nooktech.shaft.ShaftLine;
import dev.nookworks.machine.Drive;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;

/**
 * A line of Shafts ending against a Nookworks hand-worked machine counts as its drive's side for its look, as a Motor's
 * shaft does (the user, 2026-10-31: 「搾油機にシャフトをちゃんとつながるようにしてほしいな…見た目の問題ね」): the machine draws
 * its axle (a quern its coupling or plate) to the line, turning with it, its handle off where the line stands in its way.
 * Only where no Motor or Drive Wheel drives it: those come first, as Nookworks finds them. Nookworks alone: as it was.
 */
@Mixin(Drive.class)
abstract class DriveMixin {
    @ModifyReturnValue(method = "at(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Ldev/nookworks/machine/Drive;", at = @At("RETURN"))
    private static Drive nooktech$shaft(Drive found, @Local(argsOnly = true) LevelReader level, @Local(argsOnly = true) BlockPos pos,
            @Local(argsOnly = true) boolean vertical) {
        return found != Drive.NONE ? found : ShaftLine.driveAt(level, pos, vertical);
    }
}
