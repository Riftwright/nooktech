package dev.nooktech.registry;

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.brewing.AutoBrewerMenu;
import dev.nooktech.chunk.ChunkLoaderMenu;
import dev.nooktech.quarry.QuarryMenu;
import dev.nooktech.crafting.AutoCrafterMenu;
import dev.nooktech.enchanting.EnchantmentExtractorMenu;
import dev.nooktech.hopper.IntakeMenu;
import dev.nooktech.hopper.OutletMenu;
import dev.nooktech.machine.TecMachineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class TecMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, NookTech.MODID);

    public static final Supplier<MenuType<IntakeMenu>> INTAKE = MENUS.register("long_hopper_intake",
            () -> IMenuTypeExtension.create(IntakeMenu::client));
    public static final Supplier<MenuType<OutletMenu>> OUTLET = MENUS.register("long_hopper_outlet",
            () -> IMenuTypeExtension.create(OutletMenu::client));
    public static final Supplier<MenuType<TecMachineMenu>> MACHINE = MENUS.register("machine",
            () -> IMenuTypeExtension.create(TecMachineMenu::client));
    public static final Supplier<MenuType<AutoCrafterMenu>> AUTO_CRAFTER = MENUS.register("auto_crafter",
            () -> IMenuTypeExtension.create(AutoCrafterMenu::client));
    public static final Supplier<MenuType<dev.nooktech.woodcutting.WoodcutterMenu>> WOODCUTTER = MENUS.register("woodcutter",
            () -> IMenuTypeExtension.create(dev.nooktech.woodcutting.WoodcutterMenu::client));
    public static final Supplier<MenuType<dev.nooktech.smithing.PoweredSmithingMenu>> POWERED_SMITHING_TABLE = MENUS.register(
            "powered_smithing_table", () -> IMenuTypeExtension.create(dev.nooktech.smithing.PoweredSmithingMenu::client));
    public static final Supplier<MenuType<dev.nooktech.loom.PoweredLoomMenu>> POWERED_LOOM = MENUS.register("powered_loom",
            () -> IMenuTypeExtension.create(dev.nooktech.loom.PoweredLoomMenu::client));
    public static final Supplier<MenuType<dev.nooktech.deck.TapeDeckMenu>> TAPE_DECK = MENUS.register("tape_deck",
            () -> IMenuTypeExtension.create(dev.nooktech.deck.TapeDeckMenu::client));
    public static final Supplier<MenuType<AutoBrewerMenu>> AUTO_BREWER = MENUS.register("auto_brewer",
            () -> IMenuTypeExtension.create(AutoBrewerMenu::client));
    public static final Supplier<MenuType<ChunkLoaderMenu>> CHUNK_LOADER = MENUS.register("chunk_loader",
            () -> IMenuTypeExtension.create(ChunkLoaderMenu::client));
    public static final Supplier<MenuType<EnchantmentExtractorMenu>> ENCHANTMENT_EXTRACTOR = MENUS.register("enchantment_extractor",
            () -> IMenuTypeExtension.create(EnchantmentExtractorMenu::client));
    public static final Supplier<MenuType<dev.nooktech.enchanting.EnchanterMenu>> ENCHANTER = MENUS.register("enchanter",
            () -> IMenuTypeExtension.create(dev.nooktech.enchanting.EnchanterMenu::client));
    public static final Supplier<MenuType<QuarryMenu>> QUARRY = MENUS.register("quarry", () -> IMenuTypeExtension.create(QuarryMenu::client));
    public static final Supplier<MenuType<dev.nooktech.quarry.LargeQuarryMenu>> LARGE_QUARRY = MENUS.register("large_quarry",
            () -> IMenuTypeExtension.create(dev.nooktech.quarry.LargeQuarryMenu::client));
    public static final Supplier<MenuType<dev.nooktech.monitor.MonitorMenu>> MONITOR_CONTROLLER = MENUS.register("monitor_controller",
            () -> IMenuTypeExtension.create(dev.nooktech.monitor.MonitorMenu::client));

    public static final Supplier<MenuType<dev.nooktech.storage.StorageMenu>> STORAGE = MENUS.register("storage_terminal",
            () -> IMenuTypeExtension.create(dev.nooktech.storage.StorageMenu::client));
    public static final Supplier<MenuType<dev.nooktech.storage.StockSensorMenu>> STOCK_SENSOR = MENUS.register("stock_sensor",
            () -> IMenuTypeExtension.create(dev.nooktech.storage.StockSensorMenu::client));

    public static final Supplier<MenuType<dev.nooktech.conveyor.SortingTunnelMenu>> SORTING_TUNNEL = MENUS.register("sorting_tunnel",
            () -> IMenuTypeExtension.create(dev.nooktech.conveyor.SortingTunnelMenu::client));
    public static final Supplier<MenuType<dev.nooktech.conveyor.SplitterTunnelMenu>> SPLITTER_TUNNEL = MENUS.register("splitter_tunnel",
            () -> IMenuTypeExtension.create(dev.nooktech.conveyor.SplitterTunnelMenu::client));

    public static final Supplier<MenuType<dev.nooktech.kinetic.MotorMenu>> MOTOR = MENUS.register("motor",
            () -> IMenuTypeExtension.create(dev.nooktech.kinetic.MotorMenu::client));
    public static final Supplier<MenuType<dev.nooktech.pump.WaterPumpMenu>> WATER_PUMP = MENUS.register("water_pump",
            () -> IMenuTypeExtension.create(dev.nooktech.pump.WaterPumpMenu::client));

    public static final Supplier<MenuType<dev.nooktech.transport.TransporterMenu>> COORDINATE_TRANSPORTER = MENUS.register("coordinate_transporter",
            () -> IMenuTypeExtension.create(dev.nooktech.transport.TransporterMenu::client));

    /**
     * Opens {@code provider}'s screen for {@code player}, sending the client what {@code writer} writes after the provider's
     * own data, for the menu type's {@code client} to read. Since NeoForge 26.4.0.16 Player#openMenu takes no writer: a
     * provider writes it itself (IMenuProviderExtension#writeClientSideData), so the two go as one provider.
     */
    public static void open(Player player, MenuProvider provider, Consumer<RegistryFriendlyByteBuf> writer) {
        player.openMenu(new Writing(provider, writer));
    }

    /** {@code provider}, its opening also sending what {@code writer} writes. */
    private record Writing(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> writer) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return this.provider.getDisplayName();
        }

        @Override
        public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
            return this.provider.createMenu(containerId, inventory, player);
        }

        @Override
        public boolean shouldTriggerClientSideContainerClosingOnOpen() {
            return this.provider.shouldTriggerClientSideContainerClosingOnOpen();
        }

        @Override
        public void writeClientSideData(ServerPlayer player, AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
            this.provider.writeClientSideData(player, menu, buffer);
            this.writer.accept(buffer);
        }
    }

    private TecMenus() {}
}
