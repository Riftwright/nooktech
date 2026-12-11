package dev.nooktech.pump;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineInfo;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nookworks.fluid.WaterPumpBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;

/**
 * The screen the add-on gives Nookworks' Water Pump (the user, 2026-12-06: 「揚水ポンプもGUI作って、ヴェラリウムのギアが入るように
 * してほしいな」), as it gives the Motor one: the add-on's machine screen on {@link TecLayout#WATER_PUMP} - its power down
 * the left, the water source under it in a window, the arrow of its bucket, its water at the right; its status in
 * Nookworks' words; on its right edge the machine tabs, Settings with its redstone mode, Liquid to draw its water into a
 * bucket or bottle, Add-on with its speed gear's fitting. Read through {@link PumpInfo}, the pump being Nookworks'.
 * Opened only with machine upgrades on ({@link WaterPumpScreens}): with them off, the pump is Nookworks' alone.
 */
public class WaterPumpMenu extends TecMachineMenu {
    private final @Nullable PumpInfo info;

    public static WaterPumpMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new WaterPumpMenu(containerId, inventory, clientSlots(TecLayout.WATER_PUMP, inventory.player.level().recipeAccess()),
                clientData(), null, pos);
    }

    /** The server's menu, on the pump itself (public for the GameTests, which work it as a player would). */
    public WaterPumpMenu(int containerId, Inventory inventory, PumpInfo info) {
        this(containerId, inventory, info.slots(), data(info), info, info.pump().getBlockPos());
    }

    private WaterPumpMenu(int containerId, Inventory inventory, Container slots, ContainerData data, @Nullable PumpInfo info, BlockPos pos) {
        super(TecMenus.WATER_PUMP.get(), containerId, inventory, TecLayout.WATER_PUMP, slots, data, info == null ? null : info.pump(), pos,
                List.of());
        this.info = info;
    }

    /** The pump, as its screen reads it: Nookworks' block entity says nothing of itself to one. */
    @Override
    public @Nullable TecMachineInfo info() {
        return this.info;
    }

    /** Opens {@code pump}'s screen for {@code player} (on the server). */
    public static void open(Player player, WaterPumpBlockEntity pump) {
        PumpInfo info = new PumpInfo(pump);
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new WaterPumpMenu(id, inventory, info),
                pump.getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(pump.getBlockPos()));
    }
}
