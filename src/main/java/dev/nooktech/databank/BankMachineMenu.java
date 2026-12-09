package dev.nooktech.databank;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeAccess;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The screen of a machine that uses a Data Bank's collection from beside it (the Powered Smithing Table, the Powered
 * Loom, the Tape Deck): the add-on's machine screen, and - as the Enchanter's has for its bank - a second page, the Data
 * Bank's, opened by a tab over the panel (the user, 2026-11-22: "a new tab, as with the spawner, the screens made alike").
 * On that page the machine's slots are hidden and the bank's collecting slot of the machine's kind is shown: a thing put
 * in it is learnt by the bank, used up. After the machine's slots and the menu's own come two of the bank's: what it has
 * learnt, as one stack's contents - sent as any slot's item is, so no packet of its own - and the collecting slot. Its
 * state comes as a number: 0 no bank beside the machine, 1 a bank without power, 2 one with power.
 */
public abstract class BankMachineMenu extends TecMachineMenu {
    /** The page a screen shows is told the server by {@link #PAGE_BUTTON} + its number. */
    public static final int PAGE_BUTTON = 700;
    /** The machine's own page; a machine's further pages count on from 1 (the Powered Loom's design); the bank's is last. */
    public static final int WORK = 0;
    public static final int BANK = 90;
    public static final int MACHINE_PAGE = PAGE_BUTTON + WORK;
    public static final int BANK_PAGE = PAGE_BUTTON + BANK;

    /** The bank's side of the menu: what it has learnt, its collecting slot, its state. */
    public record Bank(Collected.Kind kind, Container learnt, Container collecting, DataSlot state) {
        /** The server's, over the bank beside {@code machine} as it stands at each look: none, and it takes nothing. */
        public static Bank server(Collected.Kind kind, BlockEntity machine) {
            Supplier<@Nullable MobDataBankBlockEntity> bank = () -> machine.getLevel() == null ? null
                    : MobDataBankBlockEntity.besideUser(machine.getLevel(), machine.getBlockPos());
            Container learnt = new SimpleContainer(1) {
                private int seen = -1;
                private @Nullable MobDataBankBlockEntity from;
                private ItemStack made = ItemStack.EMPTY;

                @Override
                public ItemStack getItem(int slot) {
                    MobDataBankBlockEntity now = bank.get();
                    if (now == null) {
                        return ItemStack.EMPTY;
                    }
                    if (now != this.from || now.revision() != this.seen) {
                        this.from = now;
                        this.seen = now.revision();
                        this.made = memory(now, kind);
                    }
                    return this.made;
                }
            };
            Container collecting = new Container() {
                /**
                 * The bank's collecting slots; none with no bank, or with one without power: its page shows only that it
                 * has none, and its slot then reads empty, gives nothing and takes nothing, as the Spawner Controller's
                 * page has it (DataBankExtension.BankSlot; r2, Gemini I-04: it stood lit and took things in).
                 */
                private @Nullable Container slot() {
                    MobDataBankBlockEntity now = bank.get();
                    return now == null || !now.powered() ? null : now.collecting();
                }

                @Override
                public int getContainerSize() {
                    return 1;
                }

                @Override
                public boolean isEmpty() {
                    return this.getItem(0).isEmpty();
                }

                @Override
                public ItemStack getItem(int slot) {
                    Container held = this.slot();
                    return held == null ? ItemStack.EMPTY : held.getItem(kind.ordinal());
                }

                @Override
                public ItemStack removeItem(int slot, int amount) {
                    Container held = this.slot();
                    return held == null ? ItemStack.EMPTY : held.removeItem(kind.ordinal(), amount);
                }

                @Override
                public ItemStack removeItemNoUpdate(int slot) {
                    Container held = this.slot();
                    return held == null ? ItemStack.EMPTY : held.removeItemNoUpdate(kind.ordinal());
                }

                @Override
                public void setItem(int slot, ItemStack stack) {
                    Container held = this.slot();
                    if (held != null) {
                        held.setItem(kind.ordinal(), stack);
                    }
                }

                @Override
                public boolean canPlaceItem(int slot, ItemStack stack) {
                    Container held = this.slot();
                    return held != null && held.canPlaceItem(kind.ordinal(), stack);
                }

                @Override
                public void setChanged() {
                    Container held = this.slot();
                    if (held != null) {
                        held.setChanged();
                    }
                }

                @Override
                public boolean stillValid(Player player) {
                    return true;
                }

                @Override
                public void clearContent() {}
            };
            return new Bank(kind, learnt, collecting, new DataSlot() {
                @Override
                public int get() {
                    MobDataBankBlockEntity now = bank.get();
                    return now == null ? 0 : now.powered() ? 2 : 1;
                }

                @Override
                public void set(int value) {}
            });
        }

        /** The client's stand-ins, filled by the server's sync; its collecting slot takes the kind while a bank is there. */
        public static Bank client(Collected.Kind kind, Supplier<RecipeAccess> recipes) {
            DataSlot state = DataSlot.standalone();
            return new Bank(kind, new SimpleContainer(1), new SimpleContainer(1) {
                @Override
                public boolean canPlaceItem(int slot, ItemStack stack) {
                    return state.get() == 2 && kind.accepts(stack, recipes.get());
                }
            }, state);
        }
    }

    /** What {@code bank} has learnt of {@code kind}, as the contents of one stack: one of each item, in the order learnt. */
    public static ItemStack memory(MobDataBankBlockEntity bank, Collected.Kind kind) {
        List<ItemStack> items = new ArrayList<>();
        for (var id : bank.collected(kind)) {
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> items.add(new ItemStack(item)));
        }
        ItemStack memory = new ItemStack(Items.PAPER);
        memory.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items.subList(0, Math.min(items.size(), 256))));
        return memory;
    }

    private final Bank bank;
    private final int learntSlot;
    private final int collectSlot;
    /** The page shown: on a client its screen's, on the server as the screen last said. */
    private int page = WORK;

    /**
     * {@code extra}: the machine's own menu slots (ghosts, what it makes), as TecMachineMenu's; the bank's two come after
     * them. The collecting slot stands at ({@code collectX}, {@code collectY}) on the bank's page.
     */
    protected BankMachineMenu(MenuType<?> type, int containerId, Inventory inventory, TecLayout layout, Container slots, ContainerData data,
            @Nullable BlockEntity machine, @Nullable BlockPos pos, List<Slot> extra, Bank bank, int collectX, int collectY) {
        super(type, containerId, inventory, layout, slots, data, machine, pos, withBank(extra, bank, collectX, collectY));
        this.bank = bank;
        this.learntSlot = layout.slotCount() + extra.size();
        this.collectSlot = this.learntSlot + 1;
        this.addDataSlot(bank.state());
    }

    private static List<Slot> withBank(List<Slot> extra, Bank bank, int collectX, int collectY) {
        List<Slot> all = new ArrayList<>(extra);
        all.add(new Slot(bank.learnt(), 0, -1000, -1000, Slot.Section.CONTAINER) {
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
        all.add(new CollectSlot(bank.collecting(), bank.state(), collectX, collectY));
        return all;
    }

    /** The bank's collecting slot: shown, and so clicked, on its page only. */
    private static final class CollectSlot extends Slot {
        boolean shown;
        private final DataSlot state;

        CollectSlot(Container collecting, DataSlot state, int x, int y) {
            super(collecting, 0, x, y, Slot.Section.CONTAINER);
            this.state = state;
        }

        /** On the bank's page, and only while the bank has power: without, the page shows no slot. */
        @Override
        public boolean isActive() {
            return this.shown && this.state.get() == 2;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(0, stack);
        }
    }

    public Collected.Kind kind() {
        return this.bank.kind();
    }

    /** The bank beside the machine as the server last said: 0 none, 1 without power, 2 with power. */
    public int bankState() {
        return this.bank.state().get();
    }

    /** The menu's slot the bank's collecting slot is. */
    public int collectSlot() {
        return this.collectSlot;
    }

    /** What stands in the collecting slot. */
    public ItemStack collecting() {
        return this.slots.get(this.collectSlot).getItem();
    }

    /** What the bank has learnt of the machine's kind, in the order learnt; nothing with no bank. */
    public List<Item> learnt() {
        ItemContainerContents contents = this.slots.get(this.learntSlot).getItem().get(DataComponents.CONTAINER);
        List<Item> items = new ArrayList<>();
        if (contents != null) {
            contents.nonEmptyItems().forEach(template -> items.add(template.create().getItem()));
        }
        return items;
    }

    public boolean onBankPage() {
        return this.page == BANK;
    }

    /** The page shown ({@link #WORK}, a machine's own from 1, {@link #BANK}). */
    public int page() {
        return this.page;
    }

    public void showPage(int page) {
        this.page = page;
        ((CollectSlot) this.slots.get(this.collectSlot)).shown = page == BANK;
    }

    @Override
    protected boolean machineSlotsShown() {
        return this.page == WORK;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= PAGE_BUTTON && id <= PAGE_BUTTON + BANK) {
            this.showPage(id - PAGE_BUTTON);
            return true;
        }
        return super.clickMenuButton(player, id);
    }

    /**
     * A shift-click on the bank's page: out of the collecting slot to the inventory; from the inventory, what the slot
     * takes into it. Anything else as on every machine's screen (whose slots, hidden on this page, take nothing).
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index == this.collectSlot) {
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            if (!this.moveItemStackTo(stack, this.inventoryStart(), this.inventoryStart() + Inventory.INVENTORY_SIZE, true)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            return original;
        }
        Slot collect = this.slots.get(this.collectSlot);
        if (this.page == BANK && index >= this.inventoryStart() && index < this.inventoryStart() + Inventory.INVENTORY_SIZE
                && collect.mayPlace(slot.getItem())) {
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            if (!this.moveItemStackTo(stack, this.collectSlot, this.collectSlot + 1, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            return original;
        }
        return super.quickMoveStack(player, index);
    }
}
