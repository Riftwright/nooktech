package dev.nooktech.enchanting;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The Enchanter's screen: the add-on's machine screen ({@link TecLayout#ENCHANTER}) and, for the Data Bank's page, after
 * its slots and out of sight, two books sent to the client as slots are - the bank's enchantments as one book's stored
 * ones (a plain book for a bank that has learnt none, nothing for no bank) and the choice as a book of it - and whether
 * the bank has power. The tab's clicks: {@link #TABLE_BUTTON} the table's choice again, {@link #ROW_BUTTON} + a row's
 * number that enchantment, {@link #LEVEL_DOWN} / {@link #LEVEL_UP} its level a step.
 */
public class EnchanterMenu extends TecMachineMenu {
    public static final int TABLE_BUTTON = 300;
    /** The first row's button; the others follow down the list. */
    public static final int ROW_BUTTON = 400;
    /** The most rows a click can name. */
    public static final int MOST_ROWS = 256;
    public static final int LEVEL_DOWN = 700;
    public static final int LEVEL_UP = 701;
    /** The screen telling the server which page it shows (the book slot's shift-clicks follow it). */
    public static final int BANK_PAGE = 702;
    public static final int MACHINE_PAGE = 703;
    private static final int MEMORY = 0;
    private static final int CHOICE = 1;
    /** The book slot's place on the Data Bank's page (EnchanterScreen draws its frame there). */
    public static final int BOOK_X = 152;
    public static final int BOOK_Y = 20;

    private final Container shown;
    private final DataSlot bank;
    private final @Nullable EnchanterBlockEntity enchanter;

    public static void open(Player player, EnchanterBlockEntity enchanter) {
        Component title = enchanter.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, enchanter), title),
                buf -> TecMachineMenu.write(buf, TecLayout.ENCHANTER, enchanter.getBlockPos()));
    }

    /** The server's, over {@code enchanter}, its book slot the bank's beside it (also for tests). */
    public static EnchanterMenu server(int containerId, Inventory inventory, EnchanterBlockEntity enchanter) {
        return new EnchanterMenu(containerId, inventory, enchanter, shown(enchanter), books(enchanter), TecMachineMenu.data(enchanter), enchanter,
                enchanter.getBlockPos(), new DataSlot() {
                    @Override
                    public int get() {
                        return enchanter.bankState();
                    }

                    @Override
                    public void set(int value) {}
                });
    }

    /** The client's: stand-ins for the machine's slots, taking what the server's take, for its two books and the bank's state. */
    public static EnchanterMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        SimpleContainer shown = new SimpleContainer(2);
        net.minecraft.world.item.crafting.RecipeAccess recipes = inventory.player.level().recipeAccess();
        // its input as the server takes it: with a Data Bank choice set, the item already enchanted it is to have more
        // put on (the client refused it, then the server's word snapped it in - r21 review, T09-4)
        Container slots = new SimpleContainer(TecLayout.ENCHANTER.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                if (slot == EnchanterBlockEntity.INPUT) {
                    ItemEnchantments choice = EnchantmentHelper.getEnchantmentsForCrafting(shown.getItem(CHOICE));
                    Holder<Enchantment> chosen = choice.keySet().stream().findFirst().orElse(null);
                    if (chosen != null && EnchanterBlockEntity.takesChoice(stack, chosen, choice.getLevel(chosen))) {
                        return true;
                    }
                }
                return dev.nooktech.machine.SlotRules.takes(TecLayout.ENCHANTER, slot, stack, this.getItem(slot), recipes);
            }
        };
        // the book place takes a book only with a bank beside (the bank's state, sent), as the server's, which with none
        // takes nothing
        DataSlot bank = DataSlot.standalone();
        return new EnchanterMenu(containerId, inventory, slots, shown, new SimpleContainer(1) {
                    @Override
                    public boolean canPlaceItem(int slot, ItemStack stack) {
                        return bank.get() != 0 && stack.is(net.minecraft.world.item.Items.ENCHANTED_BOOK);
                    }
                }, TecMachineMenu.clientData(), null, pos, bank);
    }

    /** The server's two books, read from the Enchanter each time the menu syncs. */
    private static Container shown(EnchanterBlockEntity enchanter) {
        return new SimpleContainer(2) {
            @Override
            public ItemStack getItem(int slot) {
                return slot == MEMORY ? enchanter.memoryBook() : enchanter.choiceBook();
            }
        };
    }

    /**
     * The server's book slot: the bank beside the Enchanter's, as it stands now; with none, one that takes nothing (a book
     * put in there would be lost).
     */
    private static Container books(EnchanterBlockEntity enchanter) {
        return new Container() {
            private Container bank() {
                var bank = enchanter.bank();
                return bank == null ? NONE : bank.books();
            }

            @Override
            public int getContainerSize() {
                return 1;
            }

            @Override
            public boolean isEmpty() {
                return this.bank().isEmpty();
            }

            @Override
            public ItemStack getItem(int slot) {
                return this.bank().getItem(slot);
            }

            @Override
            public ItemStack removeItem(int slot, int count) {
                return this.bank().removeItem(slot, count);
            }

            @Override
            public ItemStack removeItemNoUpdate(int slot) {
                return this.bank().removeItemNoUpdate(slot);
            }

            @Override
            public void setItem(int slot, ItemStack stack) {
                this.bank().setItem(slot, stack);
            }

            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return this.bank() != NONE && this.bank().canPlaceItem(slot, stack);
            }

            @Override
            public void setChanged() {
                this.bank().setChanged();
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }

            @Override
            public void clearContent() {
                this.bank().clearContent();
            }
        };
    }

    /** What the book slot holds with no bank: nothing, and it takes nothing. */
    private static final Container NONE = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return false;
        }
    };

    public EnchanterMenu(int containerId, Inventory inventory, Container slots, Container shown, Container books, ContainerData data,
            @Nullable EnchanterBlockEntity enchanter, @Nullable BlockPos pos, DataSlot bank) {
        super(TecMenus.ENCHANTER.get(), containerId, inventory, TecLayout.ENCHANTER, slots, data, enchanter, pos,
                List.of(hidden(shown, MEMORY), hidden(shown, CHOICE), new BookSlot(books)));
        this.shown = shown;
        this.bank = bank;
        this.enchanter = enchanter;
        this.addDataSlot(bank);
    }

    /** The Data Bank's book slot: shown, and so clicked, on its page only, taking enchanted books. */
    private static final class BookSlot extends Slot {
        /** Whether the Data Bank's page is shown (the menu keeps it so). */
        boolean shown;

        BookSlot(Container books) {
            super(books, 0, BOOK_X, BOOK_Y, Slot.Section.CONTAINER);
        }

        @Override
        public boolean isActive() {
            return this.shown;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(0, stack);
        }
    }

    /** What the book slot holds. */
    public ItemStack book() {
        return this.slots.get(this.bookSlot()).getItem();
    }

    /** The book slot's index in the menu: after the machine's slots and the two books only sent. */
    private int bookSlot() {
        return this.inventoryStart() - 1;
    }

    /**
     * Shift-clicks: a book out of the book slot to the inventory; an enchanted book from the inventory into it while the
     * Data Bank's page is shown; the rest as on every machine's screen.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack tabbed = this.tabsQuickMove(index); // the tabs first, as on every machine's screen
        if (tabbed != null) {
            return tabbed;
        }
        Slot slot = this.slots.get(index);
        if (slot.hasItem() && (index == this.bookSlot() || index >= this.inventoryStart() && this.bankPage
                && this.slots.get(this.bookSlot()).mayPlace(slot.getItem()))) {
            ItemStack stack = slot.getItem();
            ItemStack original = stack.copy();
            boolean moved = index == this.bookSlot()
                    ? this.moveItemStackTo(stack, this.inventoryStart(), this.inventoryStart() + Inventory.INVENTORY_SIZE, true)
                    : this.moveItemStackTo(stack, this.bookSlot(), this.bookSlot() + 1, false);
            if (!moved) {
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

    /** A book as a slot never shown or clicked: only sent. */
    private static Slot hidden(Container shown, int index) {
        return new Slot(shown, index, -1000, -1000, Slot.Section.CONTAINER) {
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
        };
    }

    /** The client's: whether its screen shows the Data Bank's page, its slots hidden meanwhile. */
    private boolean bankPage;

    public void showBankPage(boolean shown) {
        this.bankPage = shown;
        ((BookSlot) this.slots.get(this.bookSlot())).shown = shown;
    }

    @Override
    protected boolean machineSlotsShown() {
        return !this.bankPage;
    }

    /** The bank beside it as the server last said: 0 none, 1 without power, 2 with power. */
    public int bankState() {
        return this.bank.get();
    }

    /** The bank's list: its enchantments in id order, each at the highest level learnt. */
    public List<EnchanterBlockEntity.Learnt> rows() {
        return EnchanterBlockEntity.rows(this.shown.getItem(MEMORY).getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
    }

    /** The enchantment chosen, as the server last said; null for the table's choice. */
    public @Nullable Holder<Enchantment> chosen() {
        return EnchantmentHelper.getEnchantmentsForCrafting(this.shown.getItem(CHOICE)).keySet().stream().findFirst().orElse(null);
    }

    /** The chosen enchantment's level; 0 for none. */
    public int chosenLevel() {
        Holder<Enchantment> chosen = this.chosen();
        return chosen == null ? 0 : EnchantmentHelper.getEnchantmentsForCrafting(this.shown.getItem(CHOICE)).getLevel(chosen);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.enchanter != null) {
            int row = id - ROW_BUTTON;
            if (row >= 0 && row < MOST_ROWS) {
                return this.enchanter.choose(row);
            }
            switch (id) {
                case BANK_PAGE, MACHINE_PAGE -> {
                    this.showBankPage(id == BANK_PAGE);
                    return true;
                }
                case TABLE_BUTTON -> {
                    return this.enchanter.chooseTable();
                }
                case LEVEL_DOWN -> {
                    return this.enchanter.stepLevel(-1);
                }
                case LEVEL_UP -> {
                    return this.enchanter.stepLevel(1);
                }
                default -> {}
            }
        }
        return super.clickMenuButton(player, id);
    }
}
