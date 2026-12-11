package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.UpgradeEvents;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * The add-on's client side: its screens, its items' looks, the pack that names Nookworks' gears as ours, and forgetting a
 * server's settings on leaving it.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class TecClient {
    /**
     * The speed gear names' pack (UpgradeEvents#SPEED_GEAR_NAMES), on only while machine upgrades are: a startup setting, so known before any pack is
     * looked for and fixed till the game restarts, as the gears' item names are. Always active (a player cannot leave
     * it off while the gears are named so elsewhere) and above the mods' own resources, so it wins over Nookworks' lang.
     */
    @SubscribeEvent
    static void packs(AddPackFindersEvent event) {
        if (TecStartupConfig.localMachineUpgrades()) {
            event.addPackFinders(UpgradeEvents.SPEED_GEAR_NAMES, PackType.CLIENT_RESOURCES, Component.translatable("pack.nooktech.speed_gear_names"),
                    PackSource.BUILT_IN, true, Pack.Position.TOP);
        }
    }

    /**
     * Each menu's screen, in vanilla's client registry of them (26.4, as Nookworks' NookworksClient registers its own),
     * keyed by the menu's own id.
     */
    @SubscribeEvent
    static void screens(RegisterEvent event) {
        event.register(ClientRegistries.MENU_SCREEN, screens -> {
            screen(screens, TecMenus.INTAKE.get(), IntakeScreen::new);
            screen(screens, TecMenus.MOTOR.get(), MotorScreen::new);
            // Nookworks' Water Pump: the add-on's machine screen, on its own menu type (pump.WaterPumpMenu)
            screen(screens, TecMenus.WATER_PUMP.get(), (dev.nooktech.pump.WaterPumpMenu menu, Inventory inventory, Component title) ->
                    new TecMachineScreen<>(menu, inventory, title));
            screen(screens, TecMenus.SORTING_TUNNEL.get(), SortingTunnelScreen::new);
            screen(screens, TecMenus.SPLITTER_TUNNEL.get(), SplitterTunnelScreen::new);
            screen(screens, TecMenus.OUTLET.get(), OutletScreen::new);
            // the Power Meter's screen shows its readings in its own way and the Dye Works' its colours' switches; every other
            // machine's is the add-on's machine screen
            screen(screens, TecMenus.MACHINE.get(), (TecMachineMenu menu, Inventory inventory, Component title) ->
                    menu.layout() == TecLayout.POWER_METER ? new PowerMeterScreen(menu, inventory, title)
                            : menu.layout() == TecLayout.DYE_WORKS ? new DyeWorksScreen(menu, inventory, title) : new TecMachineScreen<>(menu, inventory, title));
            screen(screens, TecMenus.AUTO_CRAFTER.get(), AutoCrafterScreen::new);
            screen(screens, TecMenus.WOODCUTTER.get(), WoodcutterScreen::new);
            screen(screens, TecMenus.POWERED_SMITHING_TABLE.get(), PoweredSmithingScreen::new);
            screen(screens, TecMenus.POWERED_LOOM.get(), PoweredLoomScreen::new);
            screen(screens, TecMenus.TAPE_DECK.get(), TapeDeckScreen::new);
            screen(screens, TecMenus.COORDINATE_TRANSPORTER.get(), TransporterScreen::new);
            screen(screens, TecMenus.AUTO_BREWER.get(), AutoBrewerScreen::new);
            screen(screens, TecMenus.CHUNK_LOADER.get(), ChunkLoaderScreen::new);
            screen(screens, TecMenus.QUARRY.get(), QuarryScreen::new);
            screen(screens, TecMenus.LARGE_QUARRY.get(), LargeQuarryScreen::new);
            screen(screens, TecMenus.ENCHANTMENT_EXTRACTOR.get(), EnchantmentExtractorScreen::new);
            screen(screens, TecMenus.ENCHANTER.get(), EnchanterScreen::new);
            screen(screens, TecMenus.STORAGE.get(), dev.nooktech.client.storage.StorageScreen::new);
            screen(screens, TecMenus.STOCK_SENSOR.get(), dev.nooktech.client.storage.StockSensorScreen::new);
        });
    }

    /** {@code constructor} as {@code menu}'s screen, in vanilla's client registry of them. */
    public static <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void screen(
            RegisterEvent.RegisterHelper<MenuScreens.ScreenConstructor<?, ?>> screens, MenuType<M> menu,
            MenuScreens.ScreenConstructor<M, S> constructor) {
        screens.register(BuiltInRegistries.MENU.getKey(menu), constructor);
    }

    /** A battery's item showing its charge on its gauge (BatteryCharge). */
    @SubscribeEvent
    static void itemProperties(RegisterEvent event) {
        event.register(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, BatteryCharge.TYPE, () -> BatteryCharge.MAP_CODEC);
    }

    /** Leaving a server, the client goes back to its own parts and upgrade setting (TecNetwork). */
    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        TecStartupConfig.followServer(null);
        dev.nooktech.woodcutting.Woodcutting.heard(java.util.List.of()); // the next server tells its own
    }

    private TecClient() {}
}
