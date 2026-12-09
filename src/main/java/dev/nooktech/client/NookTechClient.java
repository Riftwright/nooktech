package dev.nooktech.client;

import dev.nooktech.NookTech;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * The add-on's client entry: Mods > Nook Technology > Config opens NeoForge's screen for its start-up settings (the
 * parts' switches, TecStartupConfig), as Nookworks' does for its own - without it the button stood greyed out and the
 * settings' tooltips were never seen. Its words are the lang files' {@code nooktech.configuration.*}; a change asks for
 * the game to be restarted, as a start-up setting is read once.
 */
@Mod(value = NookTech.MODID, dist = Dist.CLIENT)
public final class NookTechClient {
    public NookTechClient(ModContainer container, net.neoforged.bus.api.IEventBus modBus) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // the Mob Data Bank's page on Nookworks' Spawner Controller, under the id its server half has (NookTech)
        dev.nookworks.client.gui.SpawnerControllerPages.register(dev.nooktech.databank.DataBankExtension.ID,
                new dev.nooktech.client.databank.DataBankPage());
        // its egg slot closed on this side too while the bank has no power, as the server's is
        dev.nooktech.databank.DataBankExtension.clientDark(dev.nooktech.client.databank.DataBankPage::dark);
        // its grid's wheel, which Nookworks' container screen never hands to a page's widgets
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.nooktech.client.databank.DataBankPage::onScroll);
        // the Stirring Tank's two tanks of the add-on's, drawn in its row: once its room is made (NookTech, constructed
        // first), on the main thread - the mods' setups run side by side, and Nookworks' gauge table is not for two at once
        modBus.addListener(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent.class, event -> event.enqueueWork(SoulTankGauges::register));
    }
}
