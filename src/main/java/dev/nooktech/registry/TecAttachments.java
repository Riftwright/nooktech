package dev.nooktech.registry;

import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import dev.nooktech.NookTech;
import dev.nooktech.kinetic.MotorDrive;
import dev.nooktech.upgrade.MachineUpgrades;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class TecAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NookTech.MODID);

    /** A chunk's blocks that were there when it was made (chunk.NaturalBlocks): kept with it only while there are some. */
    public static final Supplier<AttachmentType<dev.nooktech.chunk.NaturalBlocks.Marks>> NATURAL_BLOCKS = ATTACHMENT_TYPES.register("natural_blocks",
            () -> AttachmentType.builder(() -> new dev.nooktech.chunk.NaturalBlocks.Marks())
                    .serialize(dev.nooktech.chunk.NaturalBlocks.Marks.CODEC, marks -> !marks.isEmpty()).build());
    /** What a Nookworks machine is fitted with (MachineUpgrades), kept with it only while there is something to keep. */
    public static final Supplier<AttachmentType<MachineUpgrades>> UPGRADES = ATTACHMENT_TYPES.register("machine_upgrades",
            () -> AttachmentType.builder(() -> new MachineUpgrades()).serialize(MachineUpgrades.CODEC, fitted -> !fitted.isEmpty()).build());

    /**
     * Batches the magma cream a Stirring Tank last took still serves, making netherrack (mixin.StirringTankMixin): one
     * cream for {@code NETHERRACK_PER_CREAM} gravel, as a caustic soda serves Nookworks' biodiesel for four.
     */
    public static final Supplier<AttachmentType<Integer>> MAGMA_LEFT = ATTACHMENT_TYPES.register("magma_left",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("magma_left"), left -> left > 0).build());

    /**
     * The carbon dioxide a Stirring Tank has taken in from a Lime Kiln for its calcite, in quicklimes' worth
     * (steel.KilnGas): never saved, as gas is not kept - only what came in from one tick to the next.
     */
    public static final Supplier<AttachmentType<Double>> KILN_GAS = ATTACHMENT_TYPES.register("kiln_gas",
            () -> AttachmentType.builder(() -> 0.0).build());

    /** The End Gravel a sulfur dust already taken into Nookworks' Stirring Tank still serves (mixin.StirringTankMixin). */
    public static final Supplier<AttachmentType<Integer>> SULFUR_LEFT = ATTACHMENT_TYPES.register("sulfur_left",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("sulfur_left"), left -> left > 0).build());

    /**
     * How a Nookworks Motor is set to turn and what it turns now (kinetic.MotorDrive): the setting saved while it is not
     * the default, the whole sent to the client, which draws the Motor's shaft by it.
     */
    public static final Supplier<AttachmentType<MotorDrive>> MOTOR_DRIVE = ATTACHMENT_TYPES.register("motor_drive",
            () -> AttachmentType.builder(() -> new MotorDrive()).serialize(MotorDrive.CODEC, drive -> !drive.isDefault())
                    .sync(MotorDrive.STREAM_CODEC).build());

    /**
     * How a Nookworks Drive Wheel turns now, as the Motors turning its belts have it (kinetic.Spin's number; 0 for not
     * worked out): sent to the client, which draws the wheel and its belts by it. Never saved: worked out each tick.
     */
    public static final Supplier<AttachmentType<Integer>> WHEEL_SPIN = ATTACHMENT_TYPES.register("wheel_spin",
            () -> AttachmentType.builder(() -> 0).sync(ByteBufCodecs.VAR_INT).build());

    private TecAttachments() {}
}
