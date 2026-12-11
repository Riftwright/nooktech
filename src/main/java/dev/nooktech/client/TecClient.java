package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.machine.TecLayout;
import dev.nooktech.machine.TecMachineMenu;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.upgrade.UpgradeEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;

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

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(TecMenus.INTAKE.get(), IntakeScreen::new);
        event.register(TecMenus.MOTOR.get(), MotorScreen::new);
        // Nookworks' Water Pump: the add-on's machine screen, on its own menu type (pump.WaterPumpMenu)
        event.register(TecMenus.WATER_PUMP.get(), (dev.nooktech.pump.WaterPumpMenu menu, Inventory inventory, Component title) ->
                new TecMachineScreen<>(menu, inventory, title));
        event.register(TecMenus.SORTING_TUNNEL.get(), SortingTunnelScreen::new);
        event.register(TecMenus.SPLITTER_TUNNEL.get(), SplitterTunnelScreen::new);
        event.register(TecMenus.OUTLET.get(), OutletScreen::new);
        // the Power Meter's screen shows its readings in its own way and the Dye Works' its colours' switches; every other
        // machine's is the add-on's machine screen
        event.register(TecMenus.MACHINE.get(), (TecMachineMenu menu, Inventory inventory, Component title) ->
                menu.layout() == TecLayout.POWER_METER ? new PowerMeterScreen(menu, inventory, title)
                        : menu.layout() == TecLayout.DYE_WORKS ? new DyeWorksScreen(menu, inventory, title) : new TecMachineScreen<>(menu, inventory, title));
        event.register(TecMenus.AUTO_CRAFTER.get(), AutoCrafterScreen::new);
        event.register(TecMenus.WOODCUTTER.get(), WoodcutterScreen::new);
        event.register(TecMenus.POWERED_SMITHING_TABLE.get(), PoweredSmithingScreen::new);
        event.register(TecMenus.POWERED_LOOM.get(), PoweredLoomScreen::new);
        event.register(TecMenus.TAPE_DECK.get(), TapeDeckScreen::new);
        event.register(TecMenus.COORDINATE_TRANSPORTER.get(), TransporterScreen::new);
        event.register(TecMenus.AUTO_BREWER.get(), AutoBrewerScreen::new);
        event.register(TecMenus.CHUNK_LOADER.get(), ChunkLoaderScreen::new);
        event.register(TecMenus.QUARRY.get(), QuarryScreen::new);
        event.register(TecMenus.LARGE_QUARRY.get(), LargeQuarryScreen::new);
        event.register(TecMenus.ENCHANTMENT_EXTRACTOR.get(), EnchantmentExtractorScreen::new);
        event.register(TecMenus.ENCHANTER.get(), EnchanterScreen::new);
        event.register(TecMenus.STORAGE.get(), dev.nooktech.client.storage.StorageScreen::new);
        event.register(TecMenus.STOCK_SENSOR.get(), dev.nooktech.client.storage.StockSensorScreen::new);
    }

    /** A battery's item showing its charge on its gauge (BatteryCharge). */
    @SubscribeEvent
    static void itemProperties(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(BatteryCharge.TYPE, BatteryCharge.MAP_CODEC);
    }

    /** Leaving a server, the client goes back to its own parts and upgrade setting (TecNetwork). */
    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        TecStartupConfig.followServer(null);
        dev.nooktech.woodcutting.Woodcutting.heard(java.util.List.of()); // the next server tells its own
    }

    private TecClient() {}
}
