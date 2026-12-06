package dev.nooktech.machine;

/**
 * What one of the add-on's machine tanks holds, for its screen: its name (Nookworks' own for the liquids its machines
 * hold too), and - on the client, by the kind and never by where the tank sits - its icon and colour (TecIcons).
 */
public enum TankKind {
    WATER("gui.nookworks.tank.water"),
    /** Nookworks' liquid experience. */
    EXPERIENCE("gui.nookworks.tank.experience"),
    COAL_TAR("block.nooktech.coal_tar"),
    CREOSOTE_OIL("block.nooktech.creosote_oil"),
    BENZENE("block.nooktech.benzene"),
    /** Nookworks' vegetable oil (the Centrifuge's, out of Oil Cake). */
    VEGETABLE_OIL("gui.nookworks.tank.vegetable_oil"),
    /** Nookworks' methanol (the Dye Works', dev.nooktech.dye.MethanolStore). */
    METHANOL("gui.nookworks.tank.methanol");

    private final String key;

    TankKind(String key) {
        this.key = key;
    }

    public String translationKey() {
        return this.key;
    }

    public static TankKind byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : WATER;
    }
}
