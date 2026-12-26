package dev.nooktech.registry;

import java.util.Arrays;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.steel.BlastFurnaceBlockEntity;
import dev.nooktech.steel.BrickFurnaceBlockEntity;
import dev.nooktech.steel.BrickStructure;
import dev.nooktech.steel.CokeOvenBlockEntity;
import dev.nooktech.steel.FurnaceWorksBlock;
import dev.nooktech.tar.TarStillBlockEntity;
import dev.nookworks.machine.ForeignOutlets;
import dev.nookworks.machine.MachineAlerts;
import dev.nookworks.registry.ModBlocks;
import net.minecraft.world.level.block.Blocks;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.power.BatteryBlock;
import dev.nooktech.power.BatteryBlockEntity;
import dev.nooktech.ropeway.RopewayPierBlock;
import dev.nooktech.ropeway.RopewayStationBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** The add-on's blocks to other mods' pipes, hoppers and cables, and to Nookworks'. */
@EventBusSubscriber(modid = NookTech.MODID)
public final class TecCapabilities {
    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        // a Large Experience Tank is its column to every pipe on every side: filled from the bottom up, drawn from the top down
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.LARGE_EXPERIENCE_TANK.get(), (be, side) -> be.columnHandler());
        // the lava line: a pipe's side as Nookworks' pipes give theirs (none where it is switched off, taking only where it
        // pulls), a Lava Tank its column on every side
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.LAVA_PIPE.get(), (be, side) -> be.handlerFor(side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.LAVA_TANK.get(), (be, side) -> be.columnHandler());
        // a liquid cauldron is a cauldron of its liquid to pipes and dispensers, drawn a bucket at a time as NeoForge's water one
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.LIQUID_CAULDRON.get(), (be, side) -> be.handler());
        // the Short-Range Magnet Chest is a chest to hoppers, every slot both ways at every side, as Nookworks' Magnet Chest
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.SHORT_RANGE_MAGNET_CHEST.get(), (be, side) -> VanillaContainerWrapper.of(be));
        // a Long Hopper's intake takes in from any side and gives nothing out
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.LONG_HOPPER_INTAKE.get(), TecCapabilities::sided);

        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.ELECTRIC_SIFTER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.ELECTRIC_SIFTER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.FISHING_MACHINE.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.FISHING_MACHINE.get(), (be, side) -> be.energy());
        // the experience its catches gave, drawn off by a pipe on any side (it pushes into one itself, too)
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.FISHING_MACHINE.get(), (be, side) -> be.experienceHandler());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.AUTO_BREWER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.AUTO_BREWER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.AUTO_BREWER.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.ENCHANTER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.ENCHANTER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.ENCHANTER.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.ENCHANTMENT_EXTRACTOR.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.FEEDER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.WIRE_DRAWER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.WIRE_DRAWER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.CENTRIFUGE.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.CENTRIFUGE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.CENTRIFUGE.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.PUMPKIN_CARVER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.WOODCUTTER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.POWERED_SMITHING_TABLE.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.POWERED_LOOM.get(), TecCapabilities::sided);
        // the Tape Deck takes power on any side; its disc is set by hand
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.TAPE_DECK.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.POWERED_LOOM.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.POWERED_SMITHING_TABLE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.WOODCUTTER.get(), (be, side) -> be.energy());
        // Nookworks' Baler, with the add-on: its Iron Wire in at any face, nothing out; power on any side
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.BALER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.BALER.get(), (be, side) -> be.energy());
        // a Ropeway Station takes cargo in at its top and sides, gives what it received out below, takes power on any side
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.ROPEWAY_STATION.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.ROPEWAY_STATION.get(), (be, side) -> be.energy());
        // and at every pier it stands on, as at its foot: cargo in at a pier's sides, out at the bottom one's underside
        // (a hopper under the stack), power on any side; nothing at a pier's top, which only the station or a pier meets
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) -> side != Direction.UP
                && stationUnder(level, pos) instanceof RopewayStationBlockEntity station
                && (side != Direction.DOWN || !(level.getBlockState(pos.below()).getBlock() instanceof RopewayPierBlock))
                ? askedAt(pos, station, side) : null, TecBlocks.ROPEWAY_PIER.get());
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) ->
                stationUnder(level, pos) instanceof RopewayStationBlockEntity station ? station.energy() : null, TecBlocks.ROPEWAY_PIER.get());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.PUMPKIN_CARVER.get(), (be, side) -> be.energy());
        // the Auto Crafter's stock takes a stack poured in spread over the cells that take it (AutoCrafterBlockEntity#share);
        // a machine, from any face alike (its slots' own numbers)
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.AUTO_CRAFTER.get(), (be, side) -> new AnyFace(be, ForeignOutlets.watch(be, side, be.getBlockPos())) {
            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return index < 0 || index >= be.getContainerSize() ? 0
                        : super.insert(index, resource, be.share(index, resource.toStack(), amount), transaction);
            }
        });
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.AUTO_CRAFTER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.CHUNK_LOADER.get(), (be, side) -> be.energy());
        // the Quarry takes power on any side; what it digs it hands on itself, and its books go in by hand only
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.QUARRY.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.LARGE_QUARRY.get(), (be, side) -> be.energy());
        // the Block Breaker takes power on any side and hands out what it breaks below (on top, pointing down); the Block
        // Placer takes power on any side and blocks from automation on any side
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.BLOCK_BREAKER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.BLOCK_BREAKER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.BLOCK_PLACER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.BLOCK_PLACER.get(), (be, side) -> be.energy());
        // the Coordinate Transporter takes power, liquid and items in on every side (in dropper mode what comes in goes
        // straight on); its exits offer what their mode moves, so a cable or a pipe joins one - power and liquid only
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.COORDINATE_TRANSPORTER.get(), (be, side) -> be.intakeEnergy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.COORDINATE_TRANSPORTER.get(), (be, side) -> be.intakeTank());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.COORDINATE_TRANSPORTER.get(), (be, side) -> be.intake(sided(be, side)));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.TRANSPORTER_EXIT.get(), (be, side) -> {
            var state = be.getBlockState();
            return state.getValue(dev.nooktech.transport.TransporterExitBlock.MODE) == dev.nooktech.transport.TransporterMode.ENERGY
                    && !state.getValue(dev.nooktech.transport.TransporterExitBlock.CLOSING)
                    ? net.neoforged.neoforge.transfer.energy.EmptyEnergyHandler.INSTANCE : null;
        });
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.TRANSPORTER_EXIT.get(), (be, side) -> {
            var state = be.getBlockState();
            if (state.getValue(dev.nooktech.transport.TransporterExitBlock.MODE) != dev.nooktech.transport.TransporterMode.LIQUID
                    || state.getValue(dev.nooktech.transport.TransporterExitBlock.CLOSING)) {
                return null;
            }
            // its transporter's tank looked up at every call (a pipe keeps what it is handed: TransporterExitBlockEntity#exitTank)
            return new net.neoforged.neoforge.transfer.DelegatingResourceHandler<>(be::exitTank);
        });
        // a Bulkhead Node takes power on every side until it is full, and gives none out
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.BULKHEAD_NODE.get(), (be, side) -> be.energy());
        // the Power Meter takes power at its in side only, and gives it out of its out side itself
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.POWER_METER.get(), (be, side) -> be.energy(side));
        // a flat Conveyor Belt's top takes what a block over it hands down (Nookworks' machines, a hopper), set on the belt
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.CONVEYOR_BELT.get(), ConveyorBeltBlockEntity::topHandler);
        // a pole takes power in at its sides and foot, and its line gives it out below its poles (UtilityPoleBlockEntity)
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.UTILITY_POLE.get(), (be, side) -> be.energy(side));

        // a Solar Trough gives what it made to whatever draws from it, as it pushes it out itself
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.SOLAR_TROUGH.get(), (be, side) -> be.energy());

        // a battery shows each face as set: in, out, or nothing; a tall one's upper half passes on to its lower, by its own
        // terminals (its sides set apart from the lower's)
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) -> {
            if (!(state.getBlock() instanceof BatteryBlock battery)) {
                return null;
            }
            return level.getBlockEntity(battery.storeAt(state, pos)) instanceof BatteryBlockEntity store ? store.face(state, side) : null;
        }, TecBlocks.BATTERY.get(), TecBlocks.LARGE_BATTERY.get());

        // the steelworks: the powered machines as the add-on's others; the brick furnaces at their doors and, built, at
        // every brick of them - a hopper on the furnace's top charges it, one under any brick draws what it made, a pipe
        // set to pull at any brick draws the coke oven's tar (BrickStructure#furnaceAt; a brick in no furnace offers nothing)
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.COKE_OVEN.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.COKE_OVEN.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.BLAST_FURNACE.get(), TecCapabilities::sided);
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) ->
                BrickStructure.furnaceAt(level, pos) instanceof BrickFurnaceBlockEntity furnace ? askedAt(pos, furnace, side) : null,
                Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS);
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) ->
                BrickStructure.furnaceAt(level, pos) instanceof CokeOvenBlockEntity oven ? oven.fluids() : null,
                Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS, Blocks.CHISELED_NETHER_BRICKS);
        // and the Blast Furnace's throat, drawn as the mouth it is charged through: the works block filling it takes a
        // hopper's charge as the furnace's top bricks do (its other works blocks, pipes, take nothing)
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, be, side) ->
                throat(state) && level.getBlockEntity(FurnaceWorksBlock.door(state, pos)) instanceof BlastFurnaceBlockEntity furnace
                        && furnace.formed() ? askedAt(pos, furnace, side) : null,
                TecBlocks.FURNACE_WORKS.get());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.SINTER_MACHINE.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.SINTER_MACHINE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.LIME_KILN.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.LIME_KILN.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.CONVERTER.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.CONVERTER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.ARC_FURNACE.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.ARC_FURNACE.get(), (be, side) -> be.energy());
        // the lava it melts out of stone: drawn from only, by a Lava Pipe set to pull
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.ARC_FURNACE.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.DESULFURIZER.get(), TecCapabilities::sided);
        // the Tar Still: its tar piped in and its creosote drawn on any side, its pitch out below; each side its own
        // handler, so the tar that comes in at one marks it, never to be pushed creosote (TarStillBlockEntity#tarInlets)
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.TAR_STILL.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.TAR_STILL.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.TAR_STILL.get(), (be, side) -> be.fluids(side));
        // the Dye Works: its gunpowder, iron and methanol bottles in, its dyes out (from any face, a machine), power and
        // its benzene and methanol (by pipe: a Vacuum Distiller's from its Condenser) in on any side - nothing drawn out of
        // its tanks; from no side (Jade) the same two tanks (DyeWorksBlockEntity#fluids)
        event.registerBlockEntity(Capabilities.Item.BLOCK, TecBlockEntities.DYE_WORKS.get(), TecCapabilities::sided);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TecBlockEntities.DYE_WORKS.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TecBlockEntities.DYE_WORKS.get(), (be, side) -> be.fluids());
        // and Nookworks' Condenser topping a Tar Still's whole tower gives the still's benzene, drawn only: the lightest cut
        // out over the top - but not at a side whose storage also reaches the still's sides (TarStillBlockEntity's class
        // comment). Any other Condenser - on a broken tower, on no still, on Nookworks' Vacuum Distiller (which answers
        // for its own, its methanol, from Nookworks' next) - gives nothing of ours (TarStillBlockEntity#under; the still
        // has them ask again as its tower forms or breaks)
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) -> {
            TarStillBlockEntity still = TarStillBlockEntity.under(level, pos);
            return still != null ? still.condenserTank(side) : null;
        }, ModBlocks.CONDENSER.get());
    }

    /** Whether {@code state} is the works block filling a Blast Furnace's throat: the shaft's top course, in its middle. */
    private static boolean throat(net.minecraft.world.level.block.state.BlockState state) {
        return state.getValue(FurnaceWorksBlock.KIND) == FurnaceWorksBlock.Kind.BLAST_FURNACE && state.getValue(FurnaceWorksBlock.UP) == 3
                && state.getValue(FurnaceWorksBlock.ACROSS) == 1 && state.getValue(FurnaceWorksBlock.BACK) == 1;
    }

    /** The station standing on the stack of piers {@code pos} is one of, if one does and it is loaded. */
    private static @Nullable BlockEntity stationUnder(Level level, BlockPos pos) {
        BlockPos foot = RopewayPierBlock.stationOver(level, pos);
        return foot != null ? level.getBlockEntity(foot) : null;
    }

    /**
     * {@code container}'s slots as another mod's pipe sees them from {@code side}, as Nookworks' own are from its next
     * (64acc00c; its ModCapabilities.Sided, which is not public - the user, 2026-11-12: 「テックの面もNWにそろえていいです」):
     * a machine ({@link MachineAlerts#isMachine} - every one of the add-on's but the Long Hopper's intake) from whatever
     * face the pipe is on alike, its own setting deciding ({@link AnyFace}); anything else by its own faces
     * ({@link Faced}). A vanilla hopper does not come here: it keeps a machine's faces, reading them off the block entity.
     * A machine's handler tells Nookworks what is asked of it at {@code side} (ForeignOutlets#watch; for a brick furnace's
     * bricks and a station's piers, of the furnace and the station: {@link #askedAt}).
     */
    public static ResourceHandler<ItemResource> sided(WorldlyContainer container, @Nullable Direction side) {
        return askedAt(container instanceof BlockEntity be ? be.getBlockPos() : null, container, side);
    }

    /**
     * {@link #sided} for the handler given out at the block {@code at}: the machine's own, or another block of it - a brick
     * of a furnace, the Blast Furnace's throat, a station's pier. Nookworks is told so where whoever asks stands, beside
     * that block: an outlet that has drawn there and no longer looks in (Create's funnel, while what it put out last lies
     * before it) counts for as long as its block stands (Nookworks 1.16.0; without the place it is forgotten after five
     * seconds, and what the machine holds falls).
     */
    public static ResourceHandler<ItemResource> askedAt(@Nullable BlockPos at, WorldlyContainer container, @Nullable Direction side) {
        return container instanceof BlockEntity be && MachineAlerts.isMachine(be) ? new AnyFace(container, ForeignOutlets.watch(be, side, at))
                : new Faced(container, side);
    }

    /**
     * Not a machine (a Long Hopper's intake): its own faces, as NeoForge's wrapper shows them. Asked from no side,
     * NeoForge's wrapper shows every slot and lets anything out; here what comes out from no side is only what comes out
     * below (a hopper's way) - nothing from the intake, which gives out nowhere.
     */
    public static class Faced extends WorldlyContainerWrapper {
        private final WorldlyContainer container;
        private final boolean sideless;

        public Faced(WorldlyContainer container, @Nullable Direction side) {
            super(container, side);
            this.container = container;
            this.sideless = side == null;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (this.sideless && !(Arrays.stream(this.container.getSlotsForFace(Direction.DOWN)).anyMatch(slot -> slot == index)
                    && this.container.canTakeItemThroughFace(index, resource.toStack(), Direction.DOWN))) {
                return 0;
            }
            return super.extract(index, resource, amount, transaction);
        }
    }

    /**
     * A machine from any face, as Nookworks' ModCapabilities.AnyFace: every slot by its own number; in, an item goes only to
     * a slot some face takes it in by, through that face's {@code canPlaceItemThroughFace} (the Compressor's gears ask
     * there); out, only what some face lets out through its {@code canTakeItemThroughFace} - what the machine made, never
     * its fuel, parts or ingredients. Side-less, the same.
     * <p>
     * It tells what is asked of it ({@code watch}, Nookworks' ForeignOutlets: each slot looked at, each thing drawn, each
     * put in): what the machine makes waits in it for another mod's pipe, funnel or arm that draws it, where it would have
     * been dropped ({@code machine.OutputBuffer}, the user's word of 2026-12-20). Null on a client.
     */
    public static class AnyFace implements ResourceHandler<ItemResource> {
        private final WorldlyContainer container;
        private final ForeignOutlets.@Nullable Watch watch;
        private final WorldlyContainerWrapper all;
        private final java.util.Map<Direction, WorldlyContainerWrapper> byFace = new java.util.EnumMap<>(Direction.class);

        public AnyFace(WorldlyContainer container, ForeignOutlets.@Nullable Watch watch) {
            this.container = container;
            this.watch = watch;
            this.all = new WorldlyContainerWrapper(container, null);
            for (Direction face : Direction.values()) {
                this.byFace.put(face, new WorldlyContainerWrapper(container, face));
            }
        }

        @Override
        public int size() {
            return this.all.size();
        }

        @Override
        public ItemResource getResource(int index) {
            ItemResource held = this.all.getResource(index);
            if (this.watch != null) {
                this.watch.looked(held);
            }
            return held;
        }

        @Override
        public long getAmountAsLong(int index) {
            if (this.watch != null) {
                this.watch.looked(this.all.getResource(index));
            }
            return this.all.getAmountAsLong(index);
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource) {
            return this.all.getCapacityAsLong(index, resource);
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return this.all.isValid(index, resource);
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            if (this.watch != null) {
                this.watch.put(); // one that fills it looks in as well, and is no outlet
            }
            for (Direction face : Direction.values()) {
                int at = place(this.container.getSlotsForFace(face), index);
                if (at >= 0 && this.container.canPlaceItemThroughFace(index, resource.toStack(), face)) {
                    return this.byFace.get(face).insert(at, resource, amount, transaction);
                }
            }
            return 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            for (Direction face : Direction.values()) {
                int at = place(this.container.getSlotsForFace(face), index);
                if (at >= 0 && this.container.canTakeItemThroughFace(index, resource.toStack(), face)) {
                    int out = this.byFace.get(face).extract(at, resource, amount, transaction);
                    if (out > 0 && this.watch != null) {
                        this.watch.drew(resource); // asked for and to be had, taken or only tried
                    }
                    return out;
                }
            }
            return 0;
        }

        /** Where {@code slot} is among a face's slots, or -1. */
        private static int place(int[] slots, int slot) {
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] == slot) {
                    return i;
                }
            }
            return -1;
        }
    }

    private TecCapabilities() {}
}
