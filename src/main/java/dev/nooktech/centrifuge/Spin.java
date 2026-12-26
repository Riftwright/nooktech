package dev.nooktech.centrifuge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.registry.TecItems;
import dev.nookworks.feature.Features;
import dev.nookworks.machine.MachineTuning;
import dev.nookworks.registry.ModItems;
import dev.nookworks.registry.ModOil;
import dev.nookworks.registry.ModRecycling;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the Centrifuge spins, one item a job, and what each gives (DECISIONS, "0.3.0's content", Centrifuge as changed
 * the same day): the add-on's Slag and Nookworks' three crushed gravels build up Velarium Dust, as a real concentrator
 * spins crushed ore and gravel for its heavy grains - a Slag a sixth of a dust, a gravel a third ({@link #velarium}, in
 * sixths) - kept as a count in the machine and given whole, so the rate is steady and exact, never a throw of the dice
 * (the user prefers steady build-up for industry). A velarium run takes {@link #VELARIUM_TICKS} ticks, and a speed gear
 * speeds it fully, as it does any run (the user, 2026-11-03: a Centrifuge built and run at sixteen times is to gather
 * velarium fast - no cap). Two of Nookworks' Scrap give an Iron Dust and two copper nuggets - a scrap is half the metal it
 * came of, as the Arc Furnace melts two a steel (the user, 2026-11-06; one a dust, an iron door's steel came back half as
 * much again each time round the Recycler); Crude
 * Salt two Salt, and the calcium the sea left in it as a quarter of a Limestone Powder, built up as the dust is; an Oil
 * Cake the vegetable oil left in it, into the machine's tank.
 * <p>
 * Kept in code, not in a data map: what a run gives is several things at once (items, a share built up, a liquid), and
 * the velarium is Nookworks' material, its figure settled with Nookworks' session - a datapack is not to change it.
 */
public enum Spin {
    SLAG(TecItems.SLAG, 1, 0, 0),
    DEEPSLATE_GRAVEL(ModItems.DEEPSLATE_GRAVEL, 2, 0, 0),
    NETHER_GRIT(ModItems.NETHER_GRIT, 2, 0, 0),
    END_GRAVEL(ModItems.END_GRAVEL, 2, 0, 0),
    SCRAP(ModRecycling.SCRAP, 0, 0, 0, 2),
    CRUDE_SALT(ModItems.CRUDE_SALT, 0, 1, 0),
    OIL_CAKE(ModOil.OIL_CAKE, 0, 0, 50);

    /** A Velarium Dust's worth, in the sixths {@link #velarium} counts. */
    public static final int VELARIUM_WHOLE = 6;
    /** A Limestone Powder's worth, in the quarters {@link #limestone} counts. */
    public static final int LIMESTONE_WHOLE = 4;
    /** The Iron Dust and the Copper Nuggets two Scrap give. */
    public static final int SCRAP_IRON_DUST = 1;
    public static final int SCRAP_COPPER_NUGGETS = 2;
    /** The Salt a Crude Salt gives: more than Nookworks' Sifter's 1.25 on average. */
    public static final int SALT = 2;
    /**
     * A run's length at no gear, in ticks: the velarium runs ten seconds, the rest four. Thirty seconds at first, Nookworks'
     * session's bound; a third of that since (the user, 2026-12-19: 「遠心分離機でヴェラリウム集めるのが遅すぎるかな。さすがに、三倍
     * くらい早くしていいと思う」), the yields and the power as they were.
     */
    public static final int VELARIUM_TICKS = 200;
    public static final int TICKS = 80;

    private final Supplier<? extends Item> input;
    private final int velarium;
    private final int limestone;
    private final int oil;
    private final int takes;

    Spin(Supplier<? extends Item> input, int velarium, int limestone, int oil) {
        this(input, velarium, limestone, oil, 1);
    }

    Spin(Supplier<? extends Item> input, int velarium, int limestone, int oil, int takes) {
        this.input = input;
        this.velarium = velarium;
        this.limestone = limestone;
        this.oil = oil;
        this.takes = takes;
    }

    public Item input() {
        return this.input.get();
    }

    /** How many of its input a run takes: two Scrap, one of the rest. */
    public int takes() {
        return this.takes;
    }

    /** What a run adds to the Velarium Dust built up, in sixths of one; none while velarium cannot be had. */
    public int velarium() {
        return velariumHad() ? this.velarium : 0;
    }

    /** Whether this is a velarium run (Slag or a gravel): ten seconds. */
    public boolean velariumRun() {
        return this.velarium > 0;
    }

    /** A run's length at no gear, at the server's machine time. */
    public int ticks() {
        return Math.max(1, MachineTuning.time(this.made()));
    }

    /** A run's length as made: at no gear, before the server's machine time. */
    public int made() {
        return this.velariumRun() ? VELARIUM_TICKS : TICKS;
    }


    /** What a run adds to the Limestone Powder built up, in quarters of one; none while the powder cannot be had. */
    public int limestone() {
        return this.limestone > 0 && TecParts.enabled(TecItems.LIMESTONE_POWDER.get()) ? this.limestone : 0;
    }

    /** The vegetable oil a run puts in the tank, in mB. */
    public int oil() {
        return this.oil;
    }

    /** The whole things a run gives, each time (the dust and the powder built up are not in it). */
    public List<ItemStack> products() {
        return switch (this) {
            case SLAG, DEEPSLATE_GRAVEL, NETHER_GRIT, END_GRAVEL, OIL_CAKE -> List.of();
            case SCRAP -> List.of(new ItemStack(TecItems.IRON_DUST.get(), SCRAP_IRON_DUST), new ItemStack(Items.COPPER_NUGGET, SCRAP_COPPER_NUGGETS));
            case CRUDE_SALT -> List.of(new ItemStack(ModItems.SALT.get(), SALT));
        };
    }

    /**
     * Whether it spins this now: Slag and the gravels only while velarium can be had - Nookworks' velarium part on, and
     * its nugget not lost to its part graph (Nookworks' session's condition: no dust at all with it off), the dust not of a
     * part switched off - for they give nothing else worth the run; a gravel only while Nookworks' Crusher can be had too
     * (Nookworks' session, 2026-11-03: the gravels are the Crusher's, so with it off they are not to be had in quantity);
     * Scrap while its Iron Dust can be had; an Oil Cake while Nookworks' vegetable oil can (its Oil Press's own test).
     * Crude Salt always: its Salt is had wherever it is.
     */
    public boolean available() {
        return switch (this) {
            case SLAG -> velariumHad();
            case DEEPSLATE_GRAVEL, NETHER_GRIT, END_GRAVEL -> velariumHad() && Features.enabled(ModItems.CRUSHER.get())
                    && Features.enabled(this.input());
            case SCRAP -> TecParts.enabled(TecItems.IRON_DUST.get());
            case CRUDE_SALT -> true;
            case OIL_CAKE -> Features.enabled(ModOil.VEGETABLE_OIL_BUCKET.get());
        };
    }

    /**
     * Whether Velarium Dust can be had: its part on, Nookworks' velarium part on (TecParts' NOOKWORKS_NEEDS) and the
     * Velarium Nugget it makes not taken by Nookworks' switches or its part graph - as the Vacuum Distiller asks before it
     * gives a nugget.
     */
    public static boolean velariumHad() {
        return TecParts.enabled(TecItems.VELARIUM_DUST.get()) && Features.enabled(ModItems.VELARIUM_NUGGET.get());
    }

    /** What {@code stack} spins as, or null for nothing it takes now. */
    public static @Nullable Spin of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (Spin spin : values()) {
            if (stack.is(spin.input()) && spin.available()) {
                return spin;
            }
        }
        return null;
    }

    /** Every spin it does now, for JEI's page. */
    public static List<Spin> shown() {
        List<Spin> shown = new ArrayList<>();
        for (Spin spin : values()) {
            if (spin.available()) {
                shown.add(spin);
            }
        }
        return shown;
    }
}
