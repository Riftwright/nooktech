package dev.nooktech.woodcutting;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.SpeedGear;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The Woodcutter's screen: the add-on's machine screen ({@link TecLayout#WOODCUTTER}: its wood, what it cuts, its gear)
 * and what logs and planks are each set to make. The client has no crafting recipes, so it is sent the list of what can
 * be made as the screen opens ({@link Woodcutting.Made}, in the order both sides then count by); each kind's setting
 * comes as two numbers - its shape, and the place in that list of the one thing set, its wood chosen. A shape clicked
 * sends {@link #SHAPE_BUTTON} + {@link #PER_SIDE} x the kind + the shape's number (that shape of any wood), a thing in
 * the list {@link #ITEM_BUTTON} + its place (that thing alone, for its kind), {@link #ANY_BUTTON} + the kind back to
 * any wood.
 */
public class WoodcutterMenu extends TecMachineMenu {
    public static final int ANY_BUTTON = 290;
    public static final int SHAPE_BUTTON = 300;
    public static final int PER_SIDE = 50;
    public static final int ITEM_BUTTON = 1000;

    private final List<Woodcutting.Made> made;
    private final @Nullable WoodcutterBlockEntity cutter;
    private final DataSlot[] shapes = new DataSlot[2];
    private final DataSlot[] targets = new DataSlot[2];

    /** Opens the screen of {@code cutter} for {@code player}. */
    public static void open(Player player, WoodcutterBlockEntity cutter) {
        if (!(cutter.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Woodcutting.Made> made = Woodcutting.of(level.getServer()).made();
        Component title = cutter.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new WoodcutterMenu(id, inventory, cutter.slots(),
                TecMachineMenu.data(cutter), cutter, cutter.getBlockPos(), made), title), buf -> {
                    TecMachineMenu.write(buf, TecLayout.WOODCUTTER, cutter.getBlockPos());
                    Woodcutting.Made.write(buf, made);
                });
    }

    /** The client's: stand-ins for the machine's slots, which know what it takes as it is set, so a shift-click lands as the server's. */
    public static WoodcutterMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        List<Woodcutting.Made> made = Woodcutting.Made.read(buf);
        WoodcutterMenu[] menu = new WoodcutterMenu[1];
        Container slots = new SimpleContainer(TecLayout.WOODCUTTER.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return menu[0] != null && menu[0].takes(slot, stack);
            }
        };
        menu[0] = new WoodcutterMenu(containerId, inventory, slots, TecMachineMenu.clientData(), null, pos, made);
        return menu[0];
    }

    public WoodcutterMenu(int containerId, Inventory inventory, Container slots, ContainerData data, @Nullable WoodcutterBlockEntity cutter,
            @Nullable BlockPos pos, List<Woodcutting.Made> made) {
        super(TecMenus.WOODCUTTER.get(), containerId, inventory, TecLayout.WOODCUTTER, slots, data, cutter, pos, List.of());
        this.made = made;
        this.cutter = cutter;
        for (Woodcutting.Side side : Woodcutting.Side.values()) {
            int i = side.ordinal();
            if (cutter == null) {
                this.shapes[i] = DataSlot.standalone();
                this.shapes[i].set(side.standard().ordinal());
                this.targets[i] = DataSlot.standalone();
            } else {
                this.shapes[i] = new DataSlot() {
                    @Override
                    public int get() {
                        return cutter.shape(side).ordinal();
                    }

                    @Override
                    public void set(int value) {}
                };
                this.targets[i] = new DataSlot() {
                    @Override
                    public int get() {
                        return WoodcutterMenu.this.placeOf(side, cutter.target(side)) + 1;
                    }

                    @Override
                    public void set(int value) {}
                };
            }
            this.addDataSlot(this.shapes[i]);
            this.addDataSlot(this.targets[i]);
        }
    }

    /** Where the one thing {@code side} is set to stands in the list; -1 for none, or a thing no longer made. */
    private int placeOf(Woodcutting.Side side, @Nullable Item target) {
        if (target != null) {
            for (int i = 0; i < this.made.size(); i++) {
                if (this.made.get(i).side() == side && this.made.get(i).result() == target) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** Everything it can make, in the screen's order. */
    public List<Woodcutting.Made> made() {
        return this.made;
    }

    /** The shape {@code side}'s wood is set to (of the one thing, if one is set). */
    public Woodcutting.Shape shape(Woodcutting.Side side) {
        Woodcutting.Shape shape = Woodcutting.Shape.byId(this.shapes[side.ordinal()].get());
        return shape == null ? side.standard() : shape;
    }

    /** The one thing {@code side}'s wood is set to, its wood chosen; null for any wood. */
    public Woodcutting.@Nullable Made target(Woodcutting.Side side) {
        int place = this.targets[side.ordinal()].get() - 1;
        return place >= 0 && place < this.made.size() ? this.made.get(place) : null;
    }

    /** Everything {@code side}'s wood is cut into as {@code shape}, in the list's order. */
    public List<Woodcutting.Made> of(Woodcutting.Side side, Woodcutting.Shape shape) {
        return this.made.stream().filter(made -> made.side() == side && made.shape() == shape).toList();
    }

    /** What slot {@code slot} takes as it is set, by the list both sides hold: wood that becomes the thing set, a speed gear. */
    public boolean takes(int slot, ItemStack stack) {
        if (slot == WoodcutterBlockEntity.GEAR) {
            return SpeedGear.of(stack) != null;
        }
        Woodcutting.Side side = stack.isEmpty() ? null : Woodcutting.Side.of(stack.getItem());
        if (slot != WoodcutterBlockEntity.INPUT || side == null) {
            return false;
        }
        Woodcutting.Made target = this.target(side);
        if (target != null) {
            // the one thing set is a thing, of any row that makes it: a stick of a bamboo block as of a log, as the machine
            // takes it (the review of 2026-12-05: set to bamboo's sticks, the screen kept bamboo out - it read the logs' row)
            for (Woodcutting.Made made : this.made) {
                if (made.side() == side && made.result() == target.result() && made.inputs().contains(stack.getItem())) {
                    return true;
                }
            }
            return false;
        }
        for (Woodcutting.Made made : this.of(side, this.shape(side))) {
            if (made.inputs().contains(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= ITEM_BUTTON) {
            int place = id - ITEM_BUTTON;
            if (this.cutter != null && place < this.made.size()) {
                Woodcutting.Made made = this.made.get(place);
                this.cutter.choose(made.side(), made.shape(), made.result());
                TecTriggers.did(player, TecTriggers.WOODCUTTER_SET);
            }
            return true;
        }
        if (id >= SHAPE_BUTTON && id < SHAPE_BUTTON + 2 * PER_SIDE) {
            Woodcutting.Side side = Woodcutting.Side.byId((id - SHAPE_BUTTON) / PER_SIDE);
            Woodcutting.Shape shape = Woodcutting.Shape.byId((id - SHAPE_BUTTON) % PER_SIDE);
            if (this.cutter != null && side != null && shape != null && (side == Woodcutting.Side.LOG || !shape.logOnly())) {
                this.cutter.choose(side, shape, null);
                TecTriggers.did(player, TecTriggers.WOODCUTTER_SET);
            }
            return true;
        }
        if (id >= ANY_BUTTON && id < ANY_BUTTON + 2) {
            Woodcutting.Side side = Woodcutting.Side.byId(id - ANY_BUTTON);
            if (this.cutter != null && side != null) {
                this.cutter.choose(side, this.cutter.shape(side), null);
            }
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
