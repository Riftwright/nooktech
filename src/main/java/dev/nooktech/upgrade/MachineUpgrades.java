package dev.nooktech.upgrade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.ItemStack;

/**
 * What one of Nookworks' machines is fitted with: a speed gear or an electrode ({@link #part}), its power setting
 * ({@link #power}, 0 for x1), and whether a Planter tills ({@link #till}: {@link PlanterTilling}). An attachment of ours on the machine's block entity (TecAttachments.UPGRADES), saved with it
 * under our name: Nookworks keeps nothing of it. Given back when the machine is broken (UpgradeEvents).
 */
public final class MachineUpgrades {
    public static final MapCodec<MachineUpgrades> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("part", ItemStack.EMPTY).forGetter(MachineUpgrades::part),
            Codec.intRange(0, 4).optionalFieldOf("power", 0).forGetter(MachineUpgrades::power),
            Codec.BOOL.optionalFieldOf("till", false).forGetter(MachineUpgrades::till)).apply(i, MachineUpgrades::new));

    private ItemStack part;
    private int power;
    private boolean till;

    public MachineUpgrades() {
        this(ItemStack.EMPTY, 0, false);
    }

    private MachineUpgrades(ItemStack part, int power, boolean till) {
        this.part = part;
        this.power = power;
        this.till = till;
    }

    public boolean till() {
        return this.till;
    }

    public void setTill(boolean till) {
        this.till = till;
    }

    public ItemStack part() {
        return this.part;
    }

    public void setPart(ItemStack part) {
        this.part = part;
    }

    public int power() {
        return this.power;
    }

    public void setPower(int power) {
        this.power = Math.clamp(power, 0, Upgrades.POWER_SPEED.length - 1);
    }

    /** Whether there is nothing to keep: nothing fitted, x1 and no tilling. */
    public boolean isEmpty() {
        return this.part.isEmpty() && this.power == 0 && !this.till;
    }
}
