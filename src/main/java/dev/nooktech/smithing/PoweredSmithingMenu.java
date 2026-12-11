package dev.nooktech.smithing;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.nooktech.databank.BankMachineMenu;
import dev.nooktech.databank.Collected;
import dev.nooktech.databank.MobDataBankBlockEntity;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeAccess;

/**
 * The Powered Smithing Table's screen: a machine's with a Data Bank's page ({@link BankMachineMenu}, the bank's smithing
 * templates). After the machine's slots, out of sight, what it would make of what it holds - worked out by the server,
 * which has the recipes - for the screen to show worn on its armour stand. As the screen opens a client is sent the
 * pattern each template lays ({@link PoweredSmithingTableBlockEntity#patterns}), so it can draw a template's pattern
 * before anything is in. The bank's template in use comes as its place in the list of every template there is, which
 * both sides read off the recipes' own sets; a template clicked on the bank's page sends {@link #TEMPLATE_BUTTON} + its
 * place - that template is used, or, clicked while in use, the machine's own slot's again.
 */
public class PoweredSmithingMenu extends BankMachineMenu {
    public static final int TEMPLATE_BUTTON = 1000;
    /**
     * The button id that sets it back to its own slot's templates. Asked of no bank: with the bank gone, without power
     * or its data lost, the bank's page had no way back and the table waited for good (r2, Gemini I-01).
     */
    public static final int CLEAR_TEMPLATE = 999;
    /** The bank's collecting slot on its page: under the templates' grid, at its left. */
    public static final int COLLECT_X = 9;
    public static final int COLLECT_Y = 97;
    /** What it would make, after the machine's slots. */
    public static final int MADE_SLOT = TecLayout.POWERED_SMITHING_TABLE.slotCount();

    private final @Nullable PoweredSmithingTableBlockEntity table;
    private final Map<Item, Identifier> patterns;
    private final List<Item> all;
    private final DataSlot chosen;

    /** Opens the screen of {@code table} for {@code player}. */
    public static void open(Player player, PoweredSmithingTableBlockEntity table) {
        if (!(table.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Map<Item, Identifier> patterns = PoweredSmithingTableBlockEntity.patterns(level.getServer());
        Component title = table.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, table), title), buf -> {
            TecMachineMenu.write(buf, TecLayout.POWERED_SMITHING_TABLE, table.getBlockPos());
            buf.writeVarInt(patterns.size());
            patterns.forEach((template, pattern) -> {
                buf.writeVarInt(BuiltInRegistries.ITEM.getId(template));
                buf.writeIdentifier(pattern);
            });
        });
    }

    /** The server's, over {@code table} (also for tests). */
    public static PoweredSmithingMenu server(int containerId, Inventory inventory, PoweredSmithingTableBlockEntity table) {
        ServerLevel level = (ServerLevel) table.getLevel();
        Container made = new SimpleContainer(1) {
            @Override
            public ItemStack getItem(int slot) {
                return table.made();
            }
        };
        return new PoweredSmithingMenu(containerId, inventory, table.slots(), made, TecMachineMenu.data(table), table, table.getBlockPos(),
                Bank.server(Collected.Kind.TEMPLATES, table), PoweredSmithingTableBlockEntity.patterns(level.getServer()), level.recipeAccess());
    }

    public static PoweredSmithingMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        Map<Item, Identifier> patterns = new LinkedHashMap<>();
        int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            Item template = BuiltInRegistries.ITEM.byId(buf.readVarInt());
            patterns.put(template, buf.readIdentifier());
        }
        RecipeAccess recipes = inventory.player.level().recipeAccess();
        Container slots = new SimpleContainer(TecLayout.POWERED_SMITHING_TABLE.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return PoweredSmithingTableBlockEntity.takes(slot, stack, recipes);
            }
        };
        return new PoweredSmithingMenu(containerId, inventory, slots, new SimpleContainer(1), TecMachineMenu.clientData(), null, pos,
                Bank.client(Collected.Kind.TEMPLATES, () -> recipes), patterns, recipes);
    }

    private PoweredSmithingMenu(int containerId, Inventory inventory, Container slots, Container made, ContainerData data,
            @Nullable PoweredSmithingTableBlockEntity table, @Nullable BlockPos pos, Bank bank, Map<Item, Identifier> patterns, RecipeAccess recipes) {
        super(TecMenus.POWERED_SMITHING_TABLE.get(), containerId, inventory, TecLayout.POWERED_SMITHING_TABLE, slots, data, table, pos,
                List.of(ghost(made)), bank, COLLECT_X, COLLECT_Y);
        this.table = table;
        this.patterns = patterns;
        this.all = Collected.Kind.TEMPLATES.all(recipes);
        if (table == null) {
            this.chosen = DataSlot.standalone();
        } else {
            this.chosen = new DataSlot() {
                @Override
                public int get() {
                    // its place, one up; below 0 while no bank beside it, with power, has it (the screen marks it so)
                    Item template = table.chosen();
                    int place = template == null ? 0 : PoweredSmithingMenu.this.all.indexOf(template) + 1;
                    return table.bankAway() ? -place : place;
                }

                @Override
                public void set(int value) {}
            };
        }
        this.addDataSlot(this.chosen);
    }

    /** What it would make, as a slot never shown or clicked: only sent. */
    private static Slot ghost(Container made) {
        return new Slot(made, 0, -1000, -1000, Slot.Section.CONTAINER) {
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

    /** Every smithing template there is, in the registry's order: the places the buttons count by. */
    public List<Item> all() {
        return this.all;
    }

    /** The armour trim pattern {@code template} lays; null for one that lays none (the netherite upgrade). */
    public @Nullable Identifier pattern(Item template) {
        return this.patterns.get(template);
    }

    /** The bank's template it is set to use; null for its own slot's. */
    public @Nullable Item chosen() {
        int place = Math.abs(this.chosen.get()) - 1;
        return place >= 0 && place < this.all.size() ? this.all.get(place) : null;
    }

    /** Whether no Data Bank beside it, with power, has the template it is set to, as the server last said. */
    public boolean bankAway() {
        return this.chosen.get() < 0;
    }

    /** What it would make of what it holds, as the server last said; empty for nothing. */
    public ItemStack made() {
        return this.slots.get(MADE_SLOT).getItem();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == CLEAR_TEMPLATE) {
            // back to its own slot's templates, whatever has become of the bank or of the template it was set to
            if (this.table != null) {
                this.table.choose(null);
            }
            return true;
        }
        if (id >= TEMPLATE_BUTTON) {
            int place = id - TEMPLATE_BUTTON;
            if (this.table != null && place < this.all.size()) {
                Item template = this.all.get(place);
                MobDataBankBlockEntity bank = this.table.bank();
                if (this.table.chosen() == template) {
                    this.table.choose(null);
                } else if (bank != null && bank.powered() && bank.has(Collected.Kind.TEMPLATES, template)) {
                    this.table.choose(template);
                }
            }
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
