package dev.nooktech.compat.jade;

import java.util.ArrayList;
import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.cart.HandTruck;
import dev.nookworks.carry.CarriedBlock;
import dev.nooktech.machine.TecMachineBlock;
import dev.nooktech.machine.TecText;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.FaceMode;
import dev.nooktech.ropeway.Gondola;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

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
 * taken down. A Long Hopper Pipe shows its name
 * only: what passes through it is hidden by design. Loaded by Jade only: nothing here is touched without it.
 */
@WailaPlugin(NookTech.MODID)
public final class TecJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(HandTruckData.INSTANCE, HandTruck.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(BatteryFace.INSTANCE, BatteryBlock.class);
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
