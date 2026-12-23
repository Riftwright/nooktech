package dev.nooktech.compat.jade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nookworks.carry.CarriedBlock;
import dev.nooktech.machine.TankReadout;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.FaceMode;
import dev.nooktech.ropeway.Gondola;
import dev.nooktech.storage.StorageCableBlock;
import dev.nooktech.storage.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.config.IWailaConfig;
import snownee.jade.api.fluid.JadeFluidObject;
import snownee.jade.api.theme.IThemeHelper;
import snownee.jade.api.ui.IDisplayHelper;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.FluidView;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

/**
 * Jade, when installed, on every block of the add-on, in Nookworks' style. The lines themselves come from the blocks:
 * each block entity of the add-on that is a whole of its own is a Nookworks {@code Readout} (its machines through
 * Nookworks' machine base), so Nookworks' Jade plugin prints them - a machine's status in its screen's words and tone
 * colour with how far a job is along, an intake's line, an outlet's priority and what keeps items from it, a pole's
 * wires, an anchor's cables, a belt running, idle, backed up or still - and Jade's own bars show the power, liquids and
 * items. What this plugin adds is what only the looking can tell: a part of a bigger whole reads as the whole (a Large
 * Battery's upper half as the battery, a Zipline Anchor's post as its foot, a built structure's casing and ports as its
 * controller - the machine they are drawn as -, a Monitor's panels as the controller driving them), the battery face
 * looked at says what it does, a structure's piece not built into one says so, and a gondola says how it is used and
 * taken down, and a Storage Cable says whether its network reaches a terminal. A Long Hopper Pipe shows its name
 * only: what passes through it is hidden by design. Loaded by Jade only: nothing here is touched without it.
 */
@WailaPlugin(NookTech.MODID)
public final class TecJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(HandTruckData.INSTANCE, HandTruck.class);
        registration.registerBlockDataProvider(StorageCableData.INSTANCE, StorageCableBlock.class);
        registration.registerFluidStorage(Tanks.INSTANCE, BlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(BatteryFace.INSTANCE, BatteryBlock.class);
        registration.registerBlockComponent(StorageCableReach.INSTANCE, StorageCableBlock.class);
        registration.registerFluidStorageClient(Tanks.INSTANCE);
        registration.registerEntityComponent(GondolaUse.INSTANCE, Gondola.class);
        registration.registerEntityComponent(HandTruckLoad.INSTANCE, HandTruck.class);
        registration.addRayTraceCallback((hit, accessor, original) -> {
            // a tunnel's hood above its own block, which Jade's own look goes through (TunnelLook)
            var hood = TunnelLook.hood(registration, accessor);
            if (hood != null) {
                return hood;
            }
            if (!(accessor instanceof BlockAccessor block)) {
                return accessor;
            }
            BlockPos body = JadeTargets.body(block.getLevel(), block.getBlockState(), block.getPosition());
            if (body == null || body.equals(block.getPosition())) {
                return accessor;
            }
            BlockState there = block.getLevel().getBlockState(body);
            return registration.blockAccessor().from(block).blockState(there).blockEntity(() -> block.getLevel().getBlockEntity(body))
                    .hit(block.getHitResult().withPosition(body)).build();
        });
    }

    /**
     * The tanks of the add-on's machines, in place of Jade's own reading of them (machine.TankReadout says which and why):
     * each by its liquid's name, with nothing in it too - then with how much it takes, as the nameless bar it replaces
     * said. Asked before Jade's own (its priority is last); null hands a block back to it.
     */
    enum Tanks implements IServerExtensionProvider<FluidView.Data>, IClientExtensionProvider<FluidView.Data, FluidView> {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.TANKS;
        }

        @Override
        public boolean shouldRequestData(Accessor<?> accessor) {
            return TankReadout.of(entity(accessor)) != null;
        }

        @Override
        public @Nullable List<ViewGroup<FluidView.Data>> getGroups(Accessor<?> accessor) {
            List<TankReadout.Tank> tanks = TankReadout.of(entity(accessor));
            if (tanks == null || tanks.isEmpty()) {
                return tanks == null ? null : List.of();
            }
            List<FluidView.Data> views = new ArrayList<>();
            for (TankReadout.Tank tank : tanks) {
                views.add(new FluidView.Data(JadeFluidObject.of(tank.fluid(), tank.amount()), tank.capacity()));
            }
            return List.of(new ViewGroup<>(views));
        }

        @Override
        public List<ClientViewGroup<FluidView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<FluidView.Data>> groups) {
            return ClientViewGroup.map(groups, Tanks::view, null);
        }

        private static @Nullable BlockEntity entity(Accessor<?> accessor) {
            return accessor instanceof BlockAccessor block ? block.getBlockEntity() : null;
        }

        private static @Nullable FluidView view(FluidView.Data data) {
            FluidView view = FluidView.readDefault(data);
            if (view != null && data.fluids().size() == 1 && data.fluids().getFirst().getAmount() == 0
                    && data.fluids().getFirst().typeHolder().value() != Fluids.EMPTY) {
                // Jade names a liquid by a stack of it, and a stack of none is "Air" (seen in the game, 2026-12-22): named
                // here by one of a millibucket, as Nookworks' own lines name a tank's liquid
                Component name = new FluidStack(data.fluids().getFirst().typeHolder().value(), 1).getHoverName();
                IWailaConfig.HandlerDisplayStyle style = IWailaConfig.get().plugin().getEnum(JadeIds.UNIVERSAL_FLUID_STORAGE_STYLE);
                view.fluidName = name;
                view.overrideText = Component.translatable(style == IWailaConfig.HandlerDisplayStyle.PLAIN_TEXT ? "jade.fluid.text" : "jade.fluid",
                        IDisplayHelper.get().stripColor(name),
                        Component.translatable("jade.fluid.with_capacity", IThemeHelper.get().info(view.current), view.max));
            }
            return view;
        }
    }

    /**
     * A gondola looked at: at a station or stopped, how to step in, open its cargo and take it down - a hit, as its taking
     * down was found by nobody (the user, 2026-11-05); running, that it is out of reach till it stops.
     */
    enum GondolaUse implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!(accessor.getEntity() instanceof Gondola gondola)) {
                return;
            }
            tooltip.add(Component.translatable(gondola.stopped() ? "gui.nooktech.gondola.use" : "gui.nooktech.gondola.moving").withColor(TecText.QUIET));
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.GONDOLA;
        }
    }

    /** A Hand Truck's load as the server alone holds it: Nookworks' CarriedBlock#summary lines, for {@link HandTruckLoad}. */
    enum HandTruckData implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        static final String LINES = "nooktech_load";

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (!(accessor.getEntity() instanceof HandTruck truck) || truck.carried() == null) {
                return;
            }
            CarriedBlock carried = truck.carried();
            List<Component> lines = new ArrayList<>();
            carried.summary(accessor.getLevel().registryAccess(), lines::add);
            var ops = accessor.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ListTag list = new ListTag();
            for (Component line : lines) {
                ComponentSerialization.CODEC.encodeStart(ops, line).result().ifPresent(list::add);
            }
            data.put(LINES, list);
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.HAND_TRUCK;
        }
    }

    /** A Hand Truck looked at: what it carries and how full that is (sent by {@link HandTruckData}), else how it is used. */
    enum HandTruckLoad implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!(accessor.getEntity() instanceof HandTruck truck)) {
                return;
            }
            if (!truck.loaded()) {
                tooltip.add(Component.translatable("gui.nooktech.hand_truck.use").withColor(TecText.QUIET));
                return;
            }
            List<Component> lines = new ArrayList<>();
            var ops = accessor.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            for (Tag tag : accessor.getServerData().getListOrEmpty(HandTruckData.LINES)) {
                ComponentSerialization.CODEC.parse(ops, tag).result().ifPresent(lines::add);
            }
            Component what = lines.isEmpty() ? truck.look().state().getBlock().getName() : lines.get(0);
            tooltip.add(Component.translatable("gui.nooktech.hand_truck.carrying", what));
            for (int i = 1; i < lines.size(); i++) {
                tooltip.add(lines.get(i).copy().withColor(TecText.QUIET));
            }
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.HAND_TRUCK;
        }
    }

    /**
     * A Storage Cable looked at: that its network reaches no Storage Terminal, or that it does and how many containers it
     * joins (the user, 2026-12-22: chests joined by cable alone showed nowhere, and nothing said what was missing). The
     * server walks the network, at most once a second for each cable looked at ({@link StorageCableData}: Jade takes no
     * provider that is both the server's and the client's). Where the walk saw no terminal and not all of the network -
     * it ran long, or goes on into a chunk not loaded - nothing is said: one may stand further on.
     */
    enum StorageCableData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        static final String TERMINAL = "nooktech_cable_terminal";
        static final String CONTAINERS = "nooktech_cable_containers";
        private static final int EVERY = 20;
        private static final int KEPT = 16;
        /** The last walk for each cable looked at of late: two players' cables each keep theirs. */
        private static final Map<GlobalPos, Walked> WALKED = new HashMap<>();

        private record Walked(long on, StorageNetwork.Reach reach) {
            boolean stale(long now) {
                return now < this.on || now - this.on >= EVERY;
            }
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            StorageNetwork.Reach reach = reach(accessor.getLevel(), accessor.getPosition());
            if (reach.sure()) {
                data.putBoolean(TERMINAL, reach.terminal());
                data.putInt(CONTAINERS, reach.containers());
            }
        }

        private static synchronized StorageNetwork.Reach reach(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
            GlobalPos at = GlobalPos.of(level.dimension(), pos);
            long now = level.getGameTime();
            Walked last = WALKED.get(at);
            if (last == null || last.stale(now)) {
                if (WALKED.size() >= KEPT) {
                    WALKED.values().removeIf(walked -> walked.stale(now));
                    if (WALKED.size() >= KEPT) {
                        WALKED.clear();
                    }
                }
                last = new Walked(now, StorageNetwork.reach(level, pos));
                WALKED.put(at, last);
            }
            return last.reach();
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.STORAGE_CABLE;
        }
    }

    /** What {@link StorageCableData} found, as the cable's line. */
    enum StorageCableReach implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(StorageCableData.TERMINAL)) {
                return;
            }
            tooltip.add(line(data.getBooleanOr(StorageCableData.TERMINAL, false), data.getIntOr(StorageCableData.CONTAINERS, 0)));
        }

        /** The line itself: in the warning tone where it reaches none, a thing to mend; in the good one where it does. */
        static Component line(boolean terminal, int containers) {
            return terminal ? Component.translatable("gui.nooktech.jade.storage_cable.joined", containers).withColor(TecText.GOOD)
                    : Component.translatable("gui.nooktech.jade.storage_cable.none").withColor(TecText.WARN);
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.STORAGE_CABLE;
        }
    }

    /** The battery face under the crosshair: which it is and what it does, or that it is the gauge, as the Wrench says them. */
    enum BatteryFace implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Direction face = accessor.getSide();
            if (face == null) {
                return;
            }
            // a Large Battery's upper half is read as its lower (JadeTargets.body), but its sides are its own
            BlockState state = JadeTargets.lookedAt(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState(),
                    accessor.getHitResult().getLocation(), face);
            if (!state.hasProperty(TecMachineBlock.FACING)) {
                return;
            }
            BatteryBlock.Side side = BatteryBlock.Side.of(state.getValue(TecMachineBlock.FACING), face);
            if (side == null) {
                tooltip.add(Component.translatable("message.nooktech.battery.gauge").withColor(TecText.QUIET));
                return;
            }
            FaceMode mode = BatteryBlock.mode(state, face);
            Component name = state.getBlock() instanceof BatteryBlock battery ? battery.faceName(state, side) : side.displayName();
            tooltip.add(Component.translatable(mode.translationKey(), name).withColor(mode == FaceMode.OFF ? TecText.QUIET : TecText.GOOD));
        }

        @Override
        public Identifier getUid() {
            return TecJadeConfigs.BATTERY_FACE;
        }
    }
}
