package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.TecNetwork;
import dev.nooktech.wire.WireCutting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * A strike (the attack key) at a wire, a zipline cable or a ropeway span takes it down, as shears used on it do
 * (WireCutting): a line is no block or entity, so the game would hit the block behind it or the air. Looked at nearer
 * than any block, the strike is the line's - the arm swung, nothing broken behind it - and the server told; aimed at an
 * entity, it is the entity's.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class LineStrikes {
    private LineStrikes() {}

    @SubscribeEvent
    static void onAttack(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isAttack() || player == null || minecraft.level == null || player.isSpectator()
                || minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.ENTITY
                || !WireCutting.striking(minecraft.level, player)) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        ClientPacketDistributor.sendToServer(new TecNetwork.StrikeLine());
    }
}
