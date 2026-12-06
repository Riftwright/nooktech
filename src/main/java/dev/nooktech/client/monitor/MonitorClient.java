package dev.nooktech.client.monitor;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The Monitor's client side: its controller's screen (its renderer registers itself, MonitorRenderer). */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class MonitorClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(TecMenus.MONITOR_CONTROLLER.get(), MonitorScreen::new);
    }

    private MonitorClient() {}
}
