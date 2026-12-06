package dev.nooktech.power;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/** What a battery's face does: takes power in, gives it out, or neither. Set with Nookworks' Wrench, sneaking. */
public enum FaceMode implements StringRepresentable {
    INPUT, OUTPUT, OFF;

    public FaceMode next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Its words, said of a face named as their argument (BatteryBlock.Side#displayName): "Back: gives power out". */
    public String translationKey() {
        return "message.nooktech.battery.face." + this.getSerializedName();
    }
}
