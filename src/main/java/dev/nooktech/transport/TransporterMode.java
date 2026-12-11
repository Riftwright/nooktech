package dev.nooktech.transport;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What a Coordinate Transporter sends to its coordinates (the user's five, 2026-12-09): power and liquid, out of each exit
 * into the cable, pipe or machine there; a block, set in the exit's own cell; what a dispenser would do with an item,
 * done at the exit toward its facing, one a redstone pulse; and items, at once into the container the exit faces (or out
 * of the exit, with none there). Each colours its exits.
 */
public enum TransporterMode implements StringRepresentable {
    // energy red, the dispenser amber (the user, 2026-12-10: 「エネルギーは赤のイメージ」, 「色はディスペンサー入れ替えていいよ」)
    ENERGY("energy", 0xFFE0533F),
    LIQUID("liquid", 0xFF3F8FE0),
    BLOCK("block", 0xFF5CC46A),
    DISPENSER("dispenser", 0xFFE8B23A),
    DROPPER("dropper", 0xFFA66BE0);

    public static final Codec<TransporterMode> CODEC = StringRepresentable.fromEnum(TransporterMode::values);

    private final String name;
    private final int colour;

    TransporterMode(String name, int colour) {
        this.name = name;
        this.colour = colour;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    /** Its colour on its screen's button, as its exits are drawn. */
    public int colour() {
        return this.colour;
    }

    /** What its button shows. */
    public Item icon() {
        return switch (this) {
            case ENERGY -> Items.REDSTONE;
            case LIQUID -> Items.WATER_BUCKET;
            case BLOCK -> Items.STONE_BRICKS;
            case DISPENSER -> Items.DISPENSER;
            case DROPPER -> Items.DROPPER;
        };
    }

    /** Whether its exits take items from its slots: block, dispenser and dropper. */
    public boolean usesItems() {
        return this == BLOCK || this == DISPENSER || this == DROPPER;
    }

    public static TransporterMode byId(int id) {
        TransporterMode[] all = values();
        return all[Math.floorMod(id, all.length)];
    }
}
