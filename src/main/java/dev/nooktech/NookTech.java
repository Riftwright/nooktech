package dev.nooktech;

import com.mojang.logging.LogUtils;

import org.slf4j.Logger;

import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecDispensing;
import dev.nooktech.advancement.PartCondition;
import dev.nooktech.advancement.TecTriggers;
import dev.nooktech.power.KeepChargeRecipe;
import dev.nooktech.registry.TecAttachments;
import dev.nooktech.registry.TecBlockEntities;
import dev.nooktech.registry.TecBlocks;
import dev.nooktech.registry.TecEntities;
import dev.nooktech.registry.TecFluids;
import dev.nooktech.registry.TecItems;
import dev.nooktech.registry.TecMenus;
import dev.nooktech.registry.TecSounds;
import dev.nooktech.registry.TecTabs;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

/**
 * Nook Technology: the industrial add-on to Nookworks. Its own things (the Long Hopper, the Conveyor Belt with its Loading
 * Arm, Shafts and the zipline; the steelworks and the Tar Still; the Electric Sifter, Wire Drawer, Pumpkin Carver, Auto
 * Crafter, Auto Brewer, Enchanter, Enchantment Extractor, Fishing Machine, Animal Feeder, Short-Range Magnet Chest, Quarry,
 * Chunk Loader, Block Breaker and Block Placer; Utility Poles, the batteries and the Power Meter; the storage network and
 * the Monitor; Nookworks' Copper Tanks stacked into one) and, while it is installed, faster work from Nookworks' machines:
 * speed gears, a power setting, electrodes (dev.nooktech.upgrade, through mixins into Nookworks 1.3). Its client entry
 * is client.NookTechClient (the settings' screen).
 */
@Mod(NookTech.MODID)
public class NookTech {
    public static final String MODID = "nooktech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NookTech(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.STARTUP, TecStartupConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SYNCED, TecServerConfig.SPEC, "nooktech-server.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, TecClientConfig.SPEC);
        TecBlocks.BLOCKS.register(modEventBus);
        TecItems.ITEMS.register(modEventBus);
        TecFluids.init();
        TecFluids.FLUIDS.register(modEventBus);
        TecDispensing.TYPES.register(modEventBus);
        TecComponents.COMPONENTS.register(modEventBus);
        TecBlockEntities.BLOCK_ENTITY_TYPES.register(modEventBus);
        TecEntities.ENTITY_TYPES.register(modEventBus);
        TecMenus.MENUS.register(modEventBus);
        TecSounds.SOUND_EVENTS.register(modEventBus);
        dev.nooktech.registry.TecParticles.PARTICLE_TYPES.register(modEventBus);
        TecTabs.TABS.register(modEventBus);
        TecAttachments.ATTACHMENT_TYPES.register(modEventBus);
        dev.nooktech.sifter.SoulSoilFinds.SERIALIZERS.register(modEventBus);
        TecTriggers.TRIGGERS.register(modEventBus);
        dev.nooktech.advancement.TecStats.CUSTOM.register(modEventBus);
        dev.nooktech.advancement.TecStats.TYPES.register(modEventBus);
        PartCondition.CONDITIONS.register(modEventBus);
        KeepChargeRecipe.SERIALIZERS.register(modEventBus);
        dev.nooktech.quarry.Quarries.TICKET_TYPES.register(modEventBus);
        // the Mob Data Bank's page on Nookworks' Spawner Controller (its client half in client.NookTechClient)
        dev.nookworks.spawner.SpawnerControllerExtensions.register(new dev.nooktech.databank.DataBankExtension());
        // what Nookworks hands out by its own tables - its sifting, the Retort's reagents, its JEI pages - leaves out what the
        // add-on's switched-off parts take (r21 review, X06-4: Limestone Powder came out of Crude Salt with the steelworks off)
        dev.nookworks.feature.Features.addOnParts(TecParts::ownPartsOn);
        // a filled Data Bank and a charged battery are refused by Nookworks' Recycler, Crusher and Generator as a filled chest
        // is - shredded, the book or the charge went with no word (r21 review, X09-3); the empty ones still go in
        dev.nookworks.recycling.RecyclingRecipe.holdsThingsWhen(NookTech::holdsSomething);
        // room in the Stirring Tank's row for its two tanks of the add-on's (machine.SoulStirring: creosote oil, liquid
        // experience), both pouring in, on client and server alike - its menu's slots stand where the crowded bay puts
        // them (Nookworks' MachineLayout#addTanks, its next bd3269f8); client.SoulTankGauges draws them
        dev.nookworks.machine.MachineLayout.addTanks(dev.nookworks.machine.MachineLayout.STIRRING_TANK,
                java.util.List.of(dev.nookworks.machine.MachineLayout.Flow.IN, dev.nookworks.machine.MachineLayout.Flow.IN));
        // and in the Generator's row for its lava tank of the add-on's (machine.GeneratorLava), where Nookworks has room
        // for one (its release after 1.16.2): without, the Generator stays as Nookworks has it
        dev.nooktech.machine.GeneratorLava.makeRoom();
        // a Motor stopped by redstone holds what the machines at its Shafts' lines' ends make, even before it has reached
        // them (their chunk just in): Nookworks asks the add-on which Motors turn a machine through its Shafts (its
        // b4b27590, MotorBlockEntity#addMotorFinder; r24 review, GM-01)
        dev.nookworks.machine.MotorBlockEntity.addMotorFinder(dev.nooktech.kinetic.WheelReach::motorsFor);
        registerGameTests(modEventBus);
    }

    /** The GameTests are in the dev build only (build.gradle leaves their package out of the jar): looked up by name. */
    private static void registerGameTests(IEventBus modEventBus) {
        try {
            Class.forName("dev.nooktech.gametest.TecGameTests").getMethod("register", IEventBus.class).invoke(null, modEventBus);
        } catch (ClassNotFoundException notShipped) {
            // the published jar
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not register the GameTests", e);
        }
    }

    /** Whether {@code stack} is one of the add-on's that keeps something a machine would destroy with it. */
    static boolean holdsSomething(net.minecraft.world.item.ItemStack stack) {
        if (stack.is(TecItems.MOB_DATA_BANK.get())) {
            dev.nooktech.databank.MobData data = stack.get(TecComponents.MOB_DATA.get());
            return data != null && data.hasData();
        }
        if (stack.is(TecItems.BATTERY.get()) || stack.is(TecItems.LARGE_BATTERY.get())) {
            Integer held = stack.get(dev.nookworks.registry.ModDataComponents.HELD_ENERGY.get());
            return held != null && held > 0;
        }
        return false;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
