package dev.nooktech.hopper;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecMenus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.menu.tab.MachineTab;
import dev.nookworks.menu.tab.MenuTabs;
import dev.nookworks.menu.tab.TabbedMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * An outlet's screen: its priority (two buttons), its redstone mode in the Settings tab and how it stands (OutletStatus), no slots. The
 * client knows where the outlet is, to name what it fills from the blocks it has.
 */
public class OutletMenu extends AbstractContainerMenu implements TabbedMenu {
    /** The panel's width. */
    public static final int WIDTH = 176;
    public static final int BUTTON_REDSTONE = 0;
    public static final int BUTTON_LOWER = 1;
    public static final int BUTTON_HIGHER = 2;

    private final @Nullable LongHopperOutletBlockEntity outlet;
    private final BlockPos pos;
    private final ContainerData data;
    /** Nookworks' machine tabs: Settings, its redstone mode in it. */
    private final MenuTabs tabs = new MenuTabs(WIDTH);

    /** The client's: the server sends where the outlet is, and its numbers. */
    public static OutletMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new OutletMenu(containerId, null, buf.readBlockPos(), new SimpleContainerData(3));
    }

    OutletMenu(int containerId, LongHopperOutletBlockEntity outlet) {
        this(containerId, outlet, outlet.getBlockPos(), new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> outlet.priority() + LongHopperOutletBlockEntity.MOST_PRIORITY;
                    case 1 -> outlet.redstoneMode().ordinal();
                    default -> outlet.getLevel() instanceof ServerLevel level ? outlet.status(level).ordinal() : 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 3;
            }
        });
    }

    private OutletMenu(int containerId, @Nullable LongHopperOutletBlockEntity outlet, BlockPos pos, ContainerData data) {
        super(TecMenus.OUTLET.get(), containerId);
        this.outlet = outlet;
        this.pos = pos;
        this.data = data;
        this.addDataSlots(data);
        this.tabs.enable(MachineTab.SETTINGS);
    }

    @Override
    public MenuTabs tabs() {
        return this.tabs;
    }

    public int priority() {
        return this.data.get(0) - LongHopperOutletBlockEntity.MOST_PRIORITY;
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(1));
    }

    public OutletStatus status() {
        return OutletStatus.byId(this.data.get(2));
    }

    /** Where the outlet stands. */
    public BlockPos pos() {
        return this.pos;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.tabs.clickMenuButton(player, id)) {
            return true;
        }
        if (this.outlet == null) {
            return false;
        }
        switch (id) {
            case BUTTON_REDSTONE -> this.outlet.setRedstoneMode(this.outlet.redstoneMode().next());
            case BUTTON_LOWER -> this.outlet.setPriority(this.outlet.priority() - 1);
            case BUTTON_HIGHER -> this.outlet.setPriority(this.outlet.priority() + 1);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.outlet == null || Container.stillValidBlockEntity(this.outlet, player);
    }
}
