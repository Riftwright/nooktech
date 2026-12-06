package dev.nooktech.registry;

import java.util.function.Supplier;

import dev.nooktech.NookTech;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The add-on's sounds, as Nookworks' are (its ModSounds): each defined in assets/nooktech/sounds.json (written by
 * tools/gen_lang.py beside its subtitle). Most play files computed for the add-on (tools/sounds/gen_sounds.py, several
 * variants each), and the Blast Furnace's roar the Coke Oven's; the rest one of vanilla's by its event - no sound file of
 * Mojang's is carried - at a volume and pitch of its own, where vanilla's is the thing itself (an enchanting table's
 * pages, a chain) or the user liked it better (the conveyor's, the converter's, the desulfurizer's). A resource pack can
 * replace any. Each has a subtitle in all eight languages.
 */
public final class TecSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, NookTech.MODID);

    // what the machines sound of now and then while they work (TecMachineBlock#workSound), as Nookworks' machines do
    public static final Supplier<SoundEvent> ELECTRIC_SIFTER_RUN = event("block.electric_sifter.run");
    public static final Supplier<SoundEvent> FISHING_MACHINE_RUN = event("block.fishing_machine.run");
    public static final Supplier<SoundEvent> AUTO_BREWER_RUN = event("block.auto_brewer.run");
    public static final Supplier<SoundEvent> ENCHANTER_RUN = event("block.enchanter.run");
    public static final Supplier<SoundEvent> ENCHANTMENT_EXTRACTOR_RUN = event("block.enchantment_extractor.run");
    public static final Supplier<SoundEvent> FEEDER_RUN = event("block.feeder.run");
    public static final Supplier<SoundEvent> WIRE_DRAWER_RUN = event("block.wire_drawer.run");
    public static final Supplier<SoundEvent> PUMPKIN_CARVER_RUN = event("block.pumpkin_carver.run");
    public static final Supplier<SoundEvent> WOODCUTTER_RUN = event("block.woodcutter.run");
    public static final Supplier<SoundEvent> POWERED_SMITHING_TABLE_RUN = event("block.powered_smithing_table.run");
    public static final Supplier<SoundEvent> POWERED_LOOM_RUN = event("block.powered_loom.run");
    public static final Supplier<SoundEvent> CENTRIFUGE_RUN = event("block.centrifuge.run");
    public static final Supplier<SoundEvent> AUTO_CRAFTER_RUN = event("block.auto_crafter.run");
    public static final Supplier<SoundEvent> CHUNK_LOADER_RUN = event("block.chunk_loader.run");
    // the Mob Data Bank's reels clicking over while they turn, and their rewind when it switches its spawners' mob
    public static final Supplier<SoundEvent> MOB_DATA_BANK_RUN = event("block.mob_data_bank.run");
    public static final Supplier<SoundEvent> MOB_DATA_BANK_REWIND = event("block.mob_data_bank.rewind");
    // a spawn egg registered and used up: its drawer pushed home, the head stepping twice (the sound check of 2026-11-14)
    public static final Supplier<SoundEvent> MOB_DATA_BANK_REGISTER = event("block.mob_data_bank.register");
    public static final Supplier<SoundEvent> QUARRY_RUN = event("block.quarry.run");
    public static final Supplier<SoundEvent> BLOCK_BREAKER_RUN = event("block.block_breaker.run");
    public static final Supplier<SoundEvent> BLOCK_PLACER_RUN = event("block.block_placer.run");
    // the steelworks: a brick furnace's fire roaring, the Coke Oven smouldering, the sinter grate's burners, the
    // converter's blow, the arc's crackle, the still's boiling
    public static final Supplier<SoundEvent> FURNACE_ROAR = event("block.brick_furnace.roar");
    public static final Supplier<SoundEvent> COKE_OVEN_RUN = event("block.coke_oven.run");
    public static final Supplier<SoundEvent> SINTER_MACHINE_RUN = event("block.sinter_machine.run");
    public static final Supplier<SoundEvent> LIME_KILN_RUN = event("block.lime_kiln.run");
    public static final Supplier<SoundEvent> CONVERTER_RUN = event("block.converter.run");
    public static final Supplier<SoundEvent> ARC_FURNACE_RUN = event("block.arc_furnace.run");
    public static final Supplier<SoundEvent> TAR_STILL_RUN = event("block.tar_still.run");
    public static final Supplier<SoundEvent> DESULFURIZER_RUN = event("block.desulfurizer.run");
    // the Dye Works' liquor stirred in its vat, and bubbling
    public static final Supplier<SoundEvent> DYE_WORKS_RUN = event("block.dye_works.run");
    // a brick furnace standing whole, and broken while it is loaded (steel.BrickFurnaceBlockEntity)
    public static final Supplier<SoundEvent> BRICK_FURNACE_FORMED = event("block.brick_furnace.formed");
    public static final Supplier<SoundEvent> BRICK_FURNACE_UNFORMED = event("block.brick_furnace.unformed");
    // a heat done: pig iron tapped from the Industrial Blast Furnace, the Converter's blow, the Arc Furnace's melt
    public static final Supplier<SoundEvent> BLAST_FURNACE_TAP = event("block.blast_furnace.tap");
    public static final Supplier<SoundEvent> CONVERTER_DONE = event("block.converter.done");
    public static final Supplier<SoundEvent> ARC_FURNACE_DONE = event("block.arc_furnace.done");
    // the Storage Terminal's screen humming while it is joined and powered
    public static final Supplier<SoundEvent> STORAGE_TERMINAL_RUN = event("block.storage_terminal.run");
    public static final Supplier<SoundEvent> CONVEYOR_BELT_RUN = event("block.conveyor_belt.run");
    // the Solar Trough's engine and dynamo, now and then while it makes power
    public static final Supplier<SoundEvent> SOLAR_TROUGH_RUN = event("block.solar_trough.run");
    // the Loading Arm's gripper taking a thing off the belt, and letting it go into the machine (conveyor.LoadingArmBlockEntity)
    public static final Supplier<SoundEvent> LOADING_ARM_PICK = event("block.loading_arm.pick");
    public static final Supplier<SoundEvent> LOADING_ARM_DROP = event("block.loading_arm.drop");
    // a Clutch or a Reversing Gear thrown: its gears shifting
    public static final Supplier<SoundEvent> SHAFT_SHIFT = event("block.shaft.shift");
    // a Wrench turning a setting over: a Long Hopper's part, a gearbox's output, a battery's face
    public static final Supplier<SoundEvent> MACHINE_WRENCH_SET = event("block.machine.wrench_set");
    // a power wire drawn tight about its insulator, and cut or struck down (dev.nooktech.wire; the sound check of
    // 2026-11-14: a lead's knot and untying, a chain's)
    public static final Supplier<SoundEvent> WIRE_TIE = event("item.wire_coil.tie");
    public static final Supplier<SoundEvent> WIRE_SNIP = event("item.wire_coil.snip");
    // a Hand Truck pushed: its small wheels and light frame, round and round while it moves (client.HandTruckSounds)
    public static final Supplier<SoundEvent> HAND_TRUCK_ROLL = event("entity.hand_truck.roll");
    // a Zipline Handle hooking on to its cable, its pulley running along it, letting go, and brought up short by a block
    // in the way (ZiplineTrolley)
    public static final Supplier<SoundEvent> ZIPLINE_HOOK = event("entity.zipline_trolley.hook");
    public static final Supplier<SoundEvent> ZIPLINE_ROLL = event("entity.zipline_trolley.roll");
    public static final Supplier<SoundEvent> ZIPLINE_UNHOOK = event("entity.zipline_trolley.unhook");
    public static final Supplier<SoundEvent> ZIPLINE_BLOCKED = event("entity.zipline_trolley.blocked");
    // a Zipline Cable started or tied off at an anchor, and let go, as Nookworks' Thin Chain sounds
    public static final Supplier<SoundEvent> ZIPLINE_CABLE_TIE = event("item.zipline_cable.tie");
    public static final Supplier<SoundEvent> ZIPLINE_CABLE_UNTIE = event("item.zipline_cable.untie");
    // the ropeway: a station's bull wheel and haul rope turning while a gondola runs, a tower's sheaves clattering as a
    // gondola's grip passes over, a gondola creaking on its hanger, and the Wire Rope started or made fast and let go
    public static final Supplier<SoundEvent> ROPEWAY_STATION_RUN = event("block.ropeway_station.run");
    public static final Supplier<SoundEvent> ROPEWAY_TOWER_CLATTER = event("block.ropeway_tower.clatter");
    public static final Supplier<SoundEvent> GONDOLA_CREAK = event("entity.gondola.creak");
    /**
     * A running gondola's hanger: its pin and shackle rattling now and then (it creaked so; the creak is for one boarding,
     * 2026-11-06).
     */
    public static final Supplier<SoundEvent> GONDOLA_RATTLE = event("entity.gondola.rattle");
    // The Wire Rope made fast on a ropeway station or tower and let go from one (named `item.ropeway_cable.*` before 1.0,
    // after the rope's old item; a sound is not saved, so nothing reads the old names).
    public static final Supplier<SoundEvent> ZIPLINE_CABLE_FASTEN = event("item.zipline_cable.fasten");
    public static final Supplier<SoundEvent> ZIPLINE_CABLE_UNFASTEN = event("item.zipline_cable.unfasten");
    // Nookworks' Baler as the add-on's machine: its ram pushed down on the bale and thumping onto it, its hydraulics
    // letting go, its ram lifted off a bale it opens and the bale's strap snapping (vanilla's sounds: tools/lang_baler1114.py)
    public static final Supplier<SoundEvent> BALER_PRESS = event("block.baler.press");
    public static final Supplier<SoundEvent> BALER_THUMP = event("block.baler.thump");
    public static final Supplier<SoundEvent> BALER_HISS = event("block.baler.hiss");
    public static final Supplier<SoundEvent> BALER_LIFT = event("block.baler.lift");
    public static final Supplier<SoundEvent> BALER_SNAP = event("block.baler.snap");

    private TecSounds() {}

    private static Supplier<SoundEvent> event(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(NookTech.id(name)));
    }
}
