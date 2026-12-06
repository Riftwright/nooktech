package dev.nooktech.upgrade;

/**
 * A generator's fuel as it was lit: the fuel factor of the gear it was lit under, so a gear changed while it burns
 * rescales what is left of it. A Generator's fire (mixin.GeneratorMixin) - fitting a fast gear into a fire lit slow made
 * a coal block's sixteen thousand ticks at sixteen times the power - and the gulp a Diesel Generator has taken in and
 * not burned yet (mixin.DieselGeneratorMixin) - one taken plain, then burned under a velarium gear, made some 300,000 FE
 * of fifteen mB, worth 19,200.
 */
public interface GeneratorFuel {
    /** Rescales the fuel burning now from the factor it was lit under to {@code fuel}. */
    void nooktech$regear(double fuel);
}
