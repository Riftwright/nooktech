package dev.nooktech.brewing;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;

/**
 * The Auto Brewer's screen: the add-on's machine screen ({@link TecLayout#AUTO_BREWER}: its bottles and its column of
 * ingredient places, the bottom one first) and, after them, out of sight, the kinds the places remember - sent to the
 * client as slots are, for the screen to show an empty place's kind faded in it - and which places are closed, sent as a
 * number. A click on an empty place ({@link #CLOSE_BUTTON} + place) closes it or opens it, as a Crafter's slot.
 */
public class AutoBrewerMenu extends TecMachineMenu {
    /** The first place's close button; the others follow, bottom to top. */
    public static final int CLOSE_BUTTON = 40;
    /** The first remembered kind's slot in the menu, after the machine's. */
    public static final int KIND_SLOT = AutoBrewerBlockEntity.SLOTS;

    private final Container kinds;
    private final ContainerData closed;
    private final @Nullable AutoBrewerBlockEntity brewer;

    /** Opens the screen of {@code brewer} for {@code player}. */
    public static void open(Player player, AutoBrewerBlockEntity brewer) {
        Component title = brewer.getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, brewer), title),
                buf -> TecMachineMenu.write(buf, TecLayout.AUTO_BREWER, brewer.getBlockPos()));
    }

    /** The server's, on {@code brewer} itself. Public for GameTests. */
    public static AutoBrewerMenu server(int containerId, Inventory inventory, AutoBrewerBlockEntity brewer) {
        return new AutoBrewerMenu(containerId, inventory, brewer, brewer.kinds(), closed(brewer), TecMachineMenu.data(brewer), brewer,
                brewer.getBlockPos());
    }

    /** The client's: stand-ins for the machine's slots and the kinds, its places taking only what the server's take. */
    public static AutoBrewerMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        SimpleContainer kinds = new SimpleContainer(AutoBrewerBlockEntity.INGREDIENTS);
        SimpleContainerData closed = new SimpleContainerData(1);
        RecipeAccess recipes = inventory.player.level().recipeAccess();
        Container slots = new SimpleContainer(AutoBrewerBlockEntity.SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return AutoBrewerBlockEntity.takes(slot, stack, this.getItem(slot), recipes, closed.get(0));
            }
        };
        return new AutoBrewerMenu(containerId, inventory, slots, kinds, closed, TecMachineMenu.clientData(), null, pos);
    }

    public AutoBrewerMenu(int containerId, Inventory inventory, Container slots, Container kinds, ContainerData closed, ContainerData data,
            @Nullable AutoBrewerBlockEntity brewer, @Nullable BlockPos pos) {
        super(TecMenus.AUTO_BREWER.get(), containerId, inventory, TecLayout.AUTO_BREWER, slots, data, brewer, pos, kindSlots(kinds));
        this.kinds = kinds;
        this.closed = closed;
        this.brewer = brewer;
        this.addDataSlots(closed);
    }

    /** Which of the brewer's places are closed, read live as the menu syncs. */
    private static ContainerData closed(AutoBrewerBlockEntity brewer) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                return brewer.closedPlaces();
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return 1;
            }
        };
    }

    /** The remembered kinds as slots that are never shown or clicked: only sent. */
    private static List<Slot> kindSlots(Container kinds) {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < AutoBrewerBlockEntity.INGREDIENTS; i++) {
            slots.add(new Slot(kinds, i, -1000, -1000, Slot.Section.CONTAINER) {
                @Override
                public boolean isActive() {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        return slots;
    }

    /** The kind ingredient place {@code place} (0 the bottom) remembers, as the server last said; empty for none. */
    public ItemStack rememberedKind(int place) {
        return this.kinds.getItem(place);
    }

    /** Whether ingredient place {@code place} (0 the bottom) is closed, as the server last said or the client just set. */
    public boolean closed(int place) {
        return (this.closed.get(0) & 1 << place) != 0;
    }

    /** On the client, a place just closed or opened, shown at once rather than a round trip later. */
    public void predictClosed(int place) {
        if (this.brewer == null) {
            this.closed.set(0, this.closed.get(0) ^ 1 << place);
        }
    }

    /**
     * An ingredient shift-clicked from the player's inventory goes where a hopper would put it
     * ({@link AutoBrewerBlockEntity#placeFor(ItemStack)}): topping up the place holding its kind, then the empty place
     * that remembers it or a new one, and no further - with no place of its own it stays where it is, to be carried onto
     * a place by hand. Asked only of what the menu holds (its slots, the kinds and closed places the server sent), so the
     * client's screen moves it exactly as the server does. Anything else, and anything shift-clicked out, as on every
     * machine.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack tabbed = this.tabsQuickMove(index); // the tabs first, as on every machine's screen
        if (tabbed != null) {
            return tabbed;
        }
        Slot from = this.slots.get(index);
        ItemStack stack = from.getItem();
        if (index < this.inventoryStart() || stack.isEmpty() || !AutoBrewerBlockEntity.isIngredient(stack, player.level().recipeAccess())) {
            return super.quickMoveStack(player, index);
        }
        ItemStack original = stack.copy();
        for (int place = this.placeFor(stack); place >= 0 && !stack.isEmpty(); place = this.placeFor(stack)) {
            int slot = AutoBrewerBlockEntity.INGREDIENT + place;
            if (!this.moveItemStackTo(stack, slot, slot + 1, false)) {
                break; // the place would not take it after all: leave the rest where it is
            }
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            from.setByPlayer(ItemStack.EMPTY);
        } else {
            from.setChanged();
        }
        return original;
    }

    /** The place {@code stack} goes into by this menu's own view of the places; -1 for none. */
    private int placeFor(ItemStack stack) {
        return AutoBrewerBlockEntity.placeFor(stack, place -> this.slots.get(AutoBrewerBlockEntity.INGREDIENT + place).getItem(),
                this.kinds::getItem, this::closed);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int place = id - CLOSE_BUTTON;
        if (place >= 0 && place < AutoBrewerBlockEntity.INGREDIENTS && this.brewer != null) {
            boolean was = this.brewer.closed(place);
            if (this.brewer.toggleClosed(place) != was) {
                // told again whatever it is: two players' clicks in one tick leave it as it was, and the value not sent, the
                // second's screen kept the lid it had shown at once (the review of 2026-12-14)
                this.sendAllDataToRemote();
                return true;
            }
            // not turned (a hopper filled the place that tick): the lid the client showed at once (#predictClosed) put
            // back as the server holds it - a refused click is never answered, and a value is sent only as it changes,
            // so the place stayed shown closed while open (the self-check of 2026-11-28)
            this.sendAllDataToRemote();
            return false;
        }
        return super.clickMenuButton(player, id);
    }
}
