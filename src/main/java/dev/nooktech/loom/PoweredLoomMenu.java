package dev.nooktech.loom;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.databank.BankMachineMenu;
import dev.nooktech.databank.Collected;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.IdMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;

/**
 * The Powered Loom's screen: a machine's with a page of its own, the design's, and a Data Bank's page
 * ({@link BankMachineMenu}, the bank's banner patterns). The design's page is a screen of its own on the client
 * (client/loom/LoomDesignScreen), which sends the design whole at each change ({@link #setDesign}). The design crosses
 * to a client as the banner it weaves, its whole design on it ({@link TecComponents#LOOM_DESIGN}: hidden layers too), in
 * a slot of the menu's own that is never shown nor taken from.
 */
public class PoweredLoomMenu extends BankMachineMenu {
    /** The design's page, the machine's own first. */
    public static final int DESIGN_PAGE = 1;
    /** The bank's collecting slot on its page. */
    public static final int COLLECT_X = 9;
    public static final int COLLECT_Y = 97;
    public static final int DESIGN_SLOT = TecLayout.POWERED_LOOM.slotCount();

    private final @Nullable PoweredLoomBlockEntity loom;
    private final List<Holder<BannerPattern>> patterns;
    private final HolderGetter<BannerPattern> lookup;

    /** Opens the screen of {@code loom} for {@code player}. */
    public static void open(Player player, PoweredLoomBlockEntity loom) {
        Component title = loom.getBlockState().getBlock().getName();
        TecMenus.open(player, new SimpleMenuProvider((id, inventory, p) -> server(id, inventory, loom), title),
                buf -> TecMachineMenu.write(buf, TecLayout.POWERED_LOOM, loom.getBlockPos()));
    }

    /** The server's, over {@code loom} (also for tests). */
    public static PoweredLoomMenu server(int containerId, Inventory inventory, PoweredLoomBlockEntity loom) {
        RegistryAccess registries = loom.getLevel().registryAccess();
        Container design = new SimpleContainer(1) {
            @Override
            public ItemStack getItem(int slot) {
                ItemStack banner = loom.design().banner(registries);
                banner.set(TecComponents.LOOM_DESIGN, loom.design());
                return banner;
            }
        };
        return new PoweredLoomMenu(containerId, inventory, loom.slots(), design, TecMachineMenu.data(loom), loom, loom.getBlockPos(),
                Bank.server(Collected.Kind.PATTERNS, loom), registries);
    }

    public static PoweredLoomMenu client(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        PoweredLoomMenu[] menu = new PoweredLoomMenu[1];
        Container slots = new SimpleContainer(TecLayout.POWERED_LOOM.slotCount()) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return menu[0] != null && PoweredLoomBlockEntity.takes(slot, stack, menu[0].design());
            }
        };
        menu[0] = new PoweredLoomMenu(containerId, inventory, slots, new SimpleContainer(1), TecMachineMenu.clientData(), null, pos,
                Bank.client(Collected.Kind.PATTERNS, () -> inventory.player.level().recipeAccess()), inventory.player.level().registryAccess());
        return menu[0];
    }

    private PoweredLoomMenu(int containerId, Inventory inventory, Container slots, Container design, ContainerData data,
            @Nullable PoweredLoomBlockEntity loom, @Nullable BlockPos pos, Bank bank, RegistryAccess registries) {
        super(TecMenus.POWERED_LOOM.get(), containerId, inventory, TecLayout.POWERED_LOOM, slots, data, loom, pos, List.of(new DesignSlot(design)),
                bank, COLLECT_X, COLLECT_Y);
        this.loom = loom;
        this.lookup = registries.lookupOrThrow(Registries.BANNER_PATTERN);
        IdMap<Holder<BannerPattern>> all = registries.lookupOrThrow(Registries.BANNER_PATTERN).asHolderIdMap();
        List<Holder<BannerPattern>> patterns = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            patterns.add(all.byId(i));
        }
        this.patterns = List.copyOf(patterns);
    }

    /** The design as a banner, for the client to know it by: never shown, so never clicked; nothing moved in or out of it. */
    private static final class DesignSlot extends Slot {
        DesignSlot(Container design) {
            super(design, 0, 0, 0, Slot.Section.CONTAINER);
        }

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
    }

    /** Every banner pattern there is, in the world's registry's order. */
    public List<Holder<BannerPattern>> patterns() {
        return this.patterns;
    }

    /** The design it is set to weave, as the server last said. */
    public BannerDesign design() {
        return this.slots.get(DESIGN_SLOT).getItem().getOrDefault(TecComponents.LOOM_DESIGN, BannerDesign.EMPTY);
    }

    /**
     * Whether the loom can lay {@code pattern} now, as a client can tell: one a loom lays with no item, one of the item
     * in its pattern slot, or one of an item its bank - with power - has learnt.
     */
    public boolean has(Holder<BannerPattern> pattern) {
        if (PoweredLoomBlockEntity.plain(this.lookup, pattern)
                || PoweredLoomBlockEntity.gives(this.slots.get(PoweredLoomBlockEntity.PATTERN).getItem(), pattern)) {
            return true;
        }
        if (this.bankState() == 2) {
            for (Item learnt : this.learnt()) {
                if (PoweredLoomBlockEntity.gives(new ItemStack(learnt), pattern)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A click on the design's slot, which no screen shows, does nothing. */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        if (slotIndex != DESIGN_SLOT) {
            super.clicked(slotIndex, button, input, player);
        }
    }

    /**
     * Sets the whole design, as the design screen sends it - a click's change, one undone or done again, a saved design,
     * a banner of the player's copied: every layer whose pattern the world knows, as a copied banner's are, whether the
     * loom has that pattern now or not (it says what it lacks, and weaves nothing until it has it).
     */
    public void setDesign(Player player, BannerDesign design) {
        if (this.loom == null) {
            return;
        }
        List<BannerDesign.Layer> known = design.layers().stream()
                .filter(layer -> this.lookup.get(ResourceKey.create(Registries.BANNER_PATTERN, layer.pattern())).isPresent()).toList();
        this.loom.setDesign(new BannerDesign(design.base(), known));
        this.designSetBy(player);
    }

    private void designSetBy(Player player) {
        if (this.loom != null && !this.loom.design().layers().isEmpty()) {
            TecTriggers.did(player, TecTriggers.DESIGN_SET);
        }
    }
}
