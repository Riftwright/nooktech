package dev.nooktech.enchanting;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * The Enchantment Extractor's screen: the add-on's machine screen ({@link TecLayout#ENCHANTMENT_EXTRACTOR}) and, after
 * its slots, out of sight, the kind it takes off - an enchanted book of it, sent to the client as a slot is - for the
 * screen to mark that row of its list. A row clicked sends {@link #ROW_BUTTON} + its number: the server chooses that
 * kind, or unchooses it (EnchantmentExtractorBlockEntity#clickRow).
 */
public class EnchantmentExtractorMenu extends TecMachineMenu {
    /** The first row's button; the others follow down the list. */
    public static final int ROW_BUTTON = 200;
    /** The most rows a click can name: more than any item carries. */
    public static final int MOST_ROWS = 64;
    /** The kind's slot in the menu, after the machine's. */
    public static final int KIND_SLOT = EnchantmentExtractorBlockEntity.SLOTS;

    private final Container kind;
    private final @Nullable EnchantmentExtractorBlockEntity extractor;

    public static void open(Player player, EnchantmentExtractorBlockEntity extractor) {
        Component title = extractor.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> new EnchantmentExtractorMenu(id, inventory, extractor,
                extractor.shownKind(), TecMachineMenu.data(extractor), extractor, extractor.getBlockPos()), title),
                buf -> TecMachineMenu.write(buf, TecLayout.ENCHANTMENT_EXTRACTOR, extractor.getBlockPos()));
    }

    /** The client's: stand-ins for the machine's slots, taking what the server's take, and for its kind. */
    public static EnchantmentExtractorMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        Container slots = new SimpleContainer(EnchantmentExtractorBlockEntity.SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return EnchantmentExtractorBlockEntity.takes(slot, stack);
            }
        };
        return new EnchantmentExtractorMenu(containerId, inventory, slots, new SimpleContainer(1), TecMachineMenu.clientData(), null, pos);
    }

    public EnchantmentExtractorMenu(int containerId, Inventory inventory, Container slots, Container kind, ContainerData data,
            @Nullable EnchantmentExtractorBlockEntity extractor, @Nullable BlockPos pos) {
        super(TecMenus.ENCHANTMENT_EXTRACTOR.get(), containerId, inventory, TecLayout.ENCHANTMENT_EXTRACTOR, slots, data, extractor, pos,
                List.of(hidden(kind)));
        this.kind = kind;
        this.extractor = extractor;
    }

    /** The kind as a slot never shown or clicked: only sent. */
    private static Slot hidden(Container kind) {
        return new Slot(kind, 0, -1000, -1000, Slot.Section.CONTAINER) {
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

    /** The kind it takes off, as the server last said; null for none chosen. */
    public @Nullable Holder<Enchantment> chosen() {
        return EnchantmentHelper.getEnchantmentsForCrafting(this.kind.getItem(0)).keySet().stream().findFirst().orElse(null);
    }

    /** The item in it, whose enchantments its list shows. */
    public ItemStack input() {
        return this.slots.get(EnchantmentExtractorBlockEntity.INPUT).getItem();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int row = id - ROW_BUTTON;
        if (row >= 0 && row < MOST_ROWS) {
            return this.extractor != null && this.extractor.clickRow(row);
        }
        return super.clickMenuButton(player, id);
    }
}
