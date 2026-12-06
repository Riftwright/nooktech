package dev.nooktech.glass;

import dev.nooktech.NookTech;
import dev.nooktech.registry.TecComponents;
import dev.nookworks.mobcapture.MobBottleItem;
import dev.nookworks.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The Reinforced Mob Bottle (強化モブ瓶; the user, 2026-11-05: 「体力半分にしなくてもいいやつ」, made of Fine Glass): Nookworks'
 * own Mob Bottle, marked {@code nooktech:reinforced} and drawn as its own, so every Nookworks machine that takes a Mob Bottle
 * takes it - the Spawn Egg Brewer, the Barter Terminal, the Villager counter. It takes a mob at any health; every other
 * rule is the plain bottle's (no boss, no other's pet, nothing too laden), its mark kept through filling and letting out,
 * so it stays reinforced. Its catch is Nookworks' own, asked to take a mob at any health (public since Nookworks 1.4).
 */
@EventBusSubscriber(modid = NookTech.MODID)
public final class ReinforcedMobBottle {
    private ReinforcedMobBottle() {}

    /** An empty Reinforced Mob Bottle. */
    public static ItemStack make() {
        ItemStack stack = new ItemStack(ModItems.MOB_BOTTLE.get());
        mark(stack);
        return stack;
    }

    /** {@code stack} (a Mob Bottle) marked reinforced: its mark, its own look and its own name while empty. */
    public static void mark(ItemStack stack) {
        stack.set(TecComponents.REINFORCED.get(), Unit.INSTANCE);
        stack.set(DataComponents.ITEM_MODEL, NookTech.id("reinforced_mob_bottle"));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.nooktech.reinforced_mob_bottle"));
    }

    public static boolean is(ItemStack stack) {
        return stack.is(ModItems.MOB_BOTTLE.get()) && stack.has(TecComponents.REINFORCED.get());
    }

    /**
     * Nookworks told which bottles take a mob at any health (MobBottleItem#anyHealthWhen, Nookworks 1.4): its own click
     * on a mob, its Trading Counter reaching over to its villager and its tooltip follow. A handler of the add-on's own
     * caught ahead of Nookworks' - before the claim mods it waits for - and the counter took the bottle as a plain one
     * (r21 review, X06-2, N13-2).
     */
    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        MobBottleItem.anyHealthWhen(ReinforcedMobBottle::is);
    }

    /**
     * Nookworks' catch at any health (MobBottleItem#tryCapture with anyHealth, Nookworks 1.4): its other refusals stand,
     * and the filled bottle is the held one filled, so it keeps the mark.
     */
    public static InteractionResult capture(Player player, InteractionHand hand, Entity target) {
        return MobBottleItem.tryCapture(player, hand, target, true);
    }

    /** A click of an empty reinforced bottle on a mob at full health, waiting to be seen caught: the mob, the hand. */
    private record Click(Entity target, InteractionHand hand) {}

    private static final java.util.Map<java.util.UUID, Click> CLICKS = new java.util.HashMap<>();

    /**
     * An empty Reinforced Mob Bottle clicked on a mob at full health (first of all, before Nookworks' catch or a claim
     * mod's refusal): looked at again as the player's tick ends - the mob gone into the bottle in that hand, it was the
     * quest book's catch at full health.
     */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
    static void onClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        ItemStack held = event.getItemStack();
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player && is(held) && MobBottleItem.captured(held) == null
                && event.getTarget() instanceof net.minecraft.world.entity.LivingEntity mob && !(mob instanceof Player)
                && mob.getHealth() >= mob.getMaxHealth()) {
            CLICKS.put(player.getUUID(), new Click(mob, event.getHand()));
        }
    }

    @SubscribeEvent
    static void afterTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) || CLICKS.isEmpty()) {
            return;
        }
        Click click = CLICKS.remove(player.getUUID());
        if (click != null && click.target().isRemoved()) {
            ItemStack now = player.getItemInHand(click.hand());
            if (is(now) && MobBottleItem.captured(now) == click.target().getType()) {
                dev.nooktech.advancement.TecTriggers.did(player, dev.nooktech.advancement.TecTriggers.REINFORCED_CATCH);
            }
        }
    }
}
