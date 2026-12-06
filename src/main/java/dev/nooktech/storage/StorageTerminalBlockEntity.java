package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineBlockEntity;
import dev.nooktech.machine.TecStatus;
import dev.nooktech.machine.TecText;
import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.NookworksConfig;
import dev.nookworks.machine.MachineTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Storage Terminal (倉庫端末): one screen onto every container its network joins (StorageNetwork) - the containers
 * listed at the left, their items together in the middle, taken out and put in from there, a crafting table at its side
 * that crafts from them. It draws {@link #DRAW} FE a tick (the server's energy setting on it: {@link #cost}), light as
 * Nookworks' lamps; without it, or stopped by redstone, its screen says so and reaches nothing.
 * <p>
 * It keeps, for each container by its key, how its screen routes items through it ({@link StorageSettings}): whether it
 * is locked, and its priorities. Two terminals on one network keep their own.
 */
public class StorageTerminalBlockEntity extends TecMachineBlockEntity {
    public static final int DRAW = 2;
    public static final int CAPACITY = 20_000;
    public static final int MAX_INSERT = 200;
    /** The settings kept at most: those of containers no longer joined are let go past it. */
    private static final int MOST_SETTINGS = 512;
    /** How often, in ticks, it walks its network for Jade's count when no screen is open on it. */
    private static final int COUNT_EVERY = 100;
    /** No layout of the add-on's machine screens: its screen is its own (StorageMenu). Its name keys its Jade lines. */
    public static final TecLayout LAYOUT = new TecLayout("storage_terminal", TecLayout.Gauge.NONE, 0, 0, -1, -1, List.of(), List.of(), false, false);

    private final Map<Long, StorageSettings> settings = new HashMap<>();
    private boolean powered;
    private int joined;
    private int age;

    public StorageTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.STORAGE_TERMINAL.get(), pos, state, 0, CAPACITY, MAX_INSERT, 0);
    }

    @Override
    public TecLayout layout() {
        return LAYOUT;
    }

    /**
     * What it draws a tick, the server's energy setting on it: the figure its screen, JEI and Jade show. Its
     * standing draws follow Nookworks' energy use alone, as the Data Bank's does: divided by its work time as a job's
     * share is, they grew cheaper as machines were set slower (r21 review, T08-3, D10-6).
     */
    public static int cost() {
        return (int) Math.ceil(DRAW * MachineTuning.factor(NookworksConfig.MACHINE_ENERGY));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StorageTerminalBlockEntity terminal) {
        terminal.tick(level, pos);
    }

    private void tick(Level level, BlockPos pos) {
        if (!this.redstoneAllows()) {
            this.powered = false;
            this.setStatus(TecStatus.REDSTONE);
        } else if (this.energyStored() >= cost()) {
            this.addEnergy(-cost());
            this.powered = true;
            this.setStatus(TecStatus.RUNNING);
        } else {
            this.powered = false;
            this.setStatus(TecStatus.NO_POWER);
        }
        if (++this.age % COUNT_EVERY == 1) {
            this.joined = this.powered ? StorageNetwork.scan(level, pos).members().size() : 0;
        }
        this.showLamp(level, pos);
    }

    /** Whether it has power this tick and redstone lets it work: only then does its screen reach the network. */
    public boolean powered() {
        return this.powered;
    }

    /** The containers its network joined when it last looked, for Jade. */
    public void counted(int containers) {
        this.joined = containers;
    }

    @Override
    public int guiEnergyRate() {
        return cost();
    }

    /** How it routes items through the container of {@code key}. */
    public StorageSettings settings(long key) {
        return this.settings.getOrDefault(key, StorageSettings.DEFAULT);
    }

    /** Sets how it routes items through the container of {@code key}. */
    public void setSettings(long key, StorageSettings value) {
        if (value.isDefault()) {
            if (this.settings.remove(key) == null) {
                return;
            }
        } else if (value.equals(this.settings.put(key, value))) {
            return;
        }
        this.setChanged();
    }

    /** Lets go of the settings of containers the network no longer joins, past what it keeps at most. */
    public void forgetBut(java.util.Set<Long> joinedKeys) {
        if (this.settings.size() > MOST_SETTINGS && this.settings.keySet().removeIf(key -> !joinedKeys.contains(key))) {
            this.setChanged();
        }
    }

    @Override
    public void openScreen(Player player) {
        StorageMenu.open(player, this);
    }

    /** Its screen's words, as Jade shows them: how many containers it joins, or why it reaches none. */
    @Override
    public Component status() {
        Component line = switch (this.tecStatus) {
            case RUNNING -> Component.translatable("gui.nooktech.storage.status.joined", this.joined);
            case REDSTONE -> Component.translatable("gui.nooktech.storage.status.redstone");
            default -> Component.translatable("gui.nooktech.storage.status.no_power");
        };
        return line.copy().withColor(this.tecStatus.colour());
    }

    @Override
    public void readout(Consumer<Component> lines) {
        super.readout(lines);
        lines.accept(Component.translatable("gui.nooktech.storage.jade.draw", TecText.number(cost())).withColor(TecText.QUIET));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (!this.settings.isEmpty()) {
            List<StorageSettings.Saved> saved = new ArrayList<>();
            this.settings.forEach((key, value) -> saved.add(new StorageSettings.Saved(key, value)));
            output.store("storage_settings", StorageSettings.Saved.CODEC.listOf(), saved);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.settings.clear();
        input.read("storage_settings", StorageSettings.Saved.CODEC.listOf())
                .ifPresent(list -> list.forEach(saved -> {
                    if (!saved.settings().isDefault()) {
                        this.settings.put(saved.key(), saved.settings());
                    }
                }));
    }
}
