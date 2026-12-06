package dev.nooktech.upgrade;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * An upgradable Nookworks machine's energy, as cables and generators see it: its own store, taking in as much more a
 * tick as its upgrade makes it draw (a Crusher takes 200 FE a tick; a Velarium gear has it draw 640). The store caps
 * each insert at its own limit, so the rest is put in as further inserts within the same transaction. Ungeared, one
 * insert, as before. A geared generator gives out the same way: its store caps each extract at what it sent plain
 * (a Generator 200 FE a call, which Nookworks' share asks twice of a lone receiver - a velarium gear's 640 FE a tick
 * stopped at 400, the 2026-11-01 video), so the rest comes as further extracts, up to that limit times its speed.
 * Everything else is the store's own. One for each machine, kept, so a capability cache that holds it
 * follows the upgrade as it changes. A SimpleEnergyHandler only because Nookworks' {@code energy()} returns one: none of
 * its own state is used.
 */
public final class BoostedEnergy extends SimpleEnergyHandler {
    private final BlockEntity machine;
    private final SimpleEnergyHandler store;

    private BoostedEnergy(BlockEntity machine, SimpleEnergyHandler store) {
        super(0, 0, 0);
        this.machine = machine;
        this.store = store;
    }

    /** {@code store}, the energy of {@code machine}, taking in by its upgrade. */
    public static BoostedEnergy over(BlockEntity machine, SimpleEnergyHandler store) {
        return new BoostedEnergy(machine, store);
    }

    @Override
    public long getAmountAsLong() {
        return this.store.getAmountAsLong();
    }

    @Override
    public long getCapacityAsLong() {
        return this.store.getCapacityAsLong();
    }

    @Override
    public void set(int amount) {
        this.store.set(amount);
    }

    @Override
    public void serialize(ValueOutput output) {
        this.store.serialize(output);
    }

    @Override
    public void deserialize(ValueInput input) {
        this.store.deserialize(input);
    }

    /**
     * The store's own insert, then - when that stopped at its limit and the upgrade draws more - further inserts up to
     * that limit times the upgrade's energy (a gold gear: 2.4 times what one insert takes).
     */
    @Override
    public int insert(int amount, TransactionContext transaction) {
        int first = this.store.insert(amount, transaction);
        double factor = Upgrades.factor(this.machine).energy();
        if (first <= 0 || first >= amount || factor <= 1.0) {
            return first;
        }
        int most = Math.min(amount, (int) Math.round(first * factor));
        int accepted = first;
        while (accepted < most) {
            int put = this.store.insert(most - accepted, transaction);
            if (put <= 0) {
                break;
            }
            accepted += put;
        }
        return accepted;
    }

    /**
     * The store's own extract, then - for a geared generator, when that stopped at its limit - further extracts up to
     * that limit times its speed (a velarium gear: sixteen times, as it makes sixteen times the power).
     */
    @Override
    public int extract(int amount, TransactionContext transaction) {
        int first = this.store.extract(amount, transaction);
        if (first <= 0 || first >= amount || !Upgrades.generator(this.machine)) {
            return first;
        }
        double speed = Upgrades.factor(this.machine).speed();
        if (speed <= 1.0) {
            return first;
        }
        int most = Math.min(amount, (int) Math.round(first * speed));
        int taken = first;
        while (taken < most) {
            int more = this.store.extract(most - taken, transaction);
            if (more <= 0) {
                break;
            }
            taken += more;
        }
        return taken;
    }
}
