package dev.nooktech.client;

import java.util.List;
import java.util.function.Supplier;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.registry.TecComponents;
import dev.nooktech.registry.TecItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * A line saying how to use the add-on's things whose use is not plain from their look - where the block goes, what a
 * click does - under their name, in grey, as Nookworks' HintTooltips does for its own: one short line a thing, its key
 * point only (the user, 2026-11-25: a tooltip of long sentences spoils the look). The whole story is on their JEI
 * pages; this is the reminder at the moment it is wanted, for a player without JEI too. Machines whose use is plain
 * from their screen (the Electric Sifter, the Auto Brewer, the Wire Drawer, the Auto Crafter - whose empty pattern cells
 * and status say how to set one) have none, as Nookworks' Crusher has none. What is built of several blocks - the
 * brick furnaces, the Tar Still's tower, the Desulfurizer on its Generator, the Monitor's wall, the Conveyor Trestle under
 * its belt - says how it goes together, which no screen can show before it stands. Red-hot steel says what it is
 * quenched in, and the H-Beams what the Wrench does to them.
 * A Wire Coil or Zipline Cable whose line is started says where, and how to let it go.
 * <p>
 * Shown only while Shift is held, a dim line under the name saying so till then (the user, 2026-11-26, of the creative
 * inventory: 「説明がかなり邪魔。説明はShiftで出す」, then 「Shiftで表示 みたいな一行は流石に要るでしょ」). Broken into lines
 * no wider than a vanilla tooltip's ({@link #WIDTH}): one long line made a tooltip too wide for the room right of the
 * pointer, and the game set it left of it instead - item to item it jumped side to side (「ポインタの右に出たり左に出た
 * りで、飛びまくる」). A started line's place is what the item holds, not how to use it: it shows always.
 */
@EventBusSubscriber(modid = NookTech.MODID, value = Dist.CLIENT)
public final class TecHintTooltips {
    private record Hint(Supplier<? extends ItemLike> item, String key) {}

    private static final List<Hint> HINTS = List.of(
            new Hint(TecItems.LONG_HOPPER, "long_hopper"),
            new Hint(TecItems.SHORT_RANGE_MAGNET_CHEST, "short_range_magnet_chest"),
            new Hint(TecItems.FISHING_MACHINE, "fishing_machine"),
            new Hint(TecItems.ENCHANTER, "enchanter"),
            new Hint(TecItems.ENCHANTMENT_EXTRACTOR, "enchantment_extractor"),
            new Hint(TecItems.FEEDER, "feeder"),
            new Hint(TecItems.CENTRIFUGE, "centrifuge"),
            new Hint(TecItems.MOB_DATA_BANK, "mob_data_bank"),
            new Hint(TecItems.VELARIUM_DUST, "velarium_dust"),
            // made in Nookworks' Compressor, and only under a netherite or velarium gear: nothing in a crafting table shows it
            new Hint(TecItems.FORGED_ROTOR, "forged_rotor"),
            // plated in Nookworks' Electrolytic Cell; and where the units go: nothing else says so
            new Hint(TecItems.UNPLATED_DIAMOND_WIRE, "unplated_diamond_wire"),
            new Hint(TecItems.CUTTING_UNIT, "cutting_unit"),
            new Hint(TecItems.ORE_DRESSING_UNIT, "ore_dressing_unit"),
            new Hint(TecItems.BLOCK_BREAKER, "block_breaker"),
            new Hint(TecItems.BLOCK_PLACER, "block_placer"),
            new Hint(TecItems.COORDINATE_TRANSPORTER, "coordinate_transporter"),
            new Hint(TecItems.BULKHEAD_NODE, "bulkhead_node"),
            new Hint(TecItems.POWER_METER, "power_meter"),
            new Hint(TecItems.STOCK_SENSOR, "stock_sensor"),
            new Hint(TecItems.SIGNAL_DISPLAY, "signal_display"),
            // where they go on their furnace: nothing else says so
            new Hint(TecItems.COKE_PUSHER, "coke_pusher"),
            new Hint(TecItems.IRON_TAP, "iron_tap"),
            new Hint(TecItems.SLAG_NOTCH, "slag_notch"),
            new Hint(TecItems.CONVEYOR_BELT, "conveyor_belt"),
            new Hint(TecItems.CONVEYOR_TRESTLE, "conveyor_trestle"),
            new Hint(TecItems.LOADING_ARM, "loading_arm"),
            new Hint(TecItems.SORTING_TUNNEL, "sorting_tunnel"),
            new Hint(TecItems.PRECISION_SORTING_TUNNEL, "precision_sorting_tunnel"),
            new Hint(TecItems.SPLITTER_TUNNEL, "splitter_tunnel"),
            new Hint(TecItems.PRECISION_SPLITTER_TUNNEL, "precision_splitter_tunnel"),
            new Hint(TecItems.SHAFT, "shaft"),
            new Hint(TecItems.BEVEL_GEARBOX, "bevel_gearbox"),
            new Hint(TecItems.CLUTCH, "clutch"),
            new Hint(TecItems.REVERSING_GEAR, "reversing_gear"),
            new Hint(TecItems.HOBSON_JOINT, "hobson_joint"),
            new Hint(TecItems.UTILITY_POLE, "utility_pole"),
            new Hint(TecItems.WIRE_COIL, "wire_coil"),
            new Hint(TecItems.ZIPLINE_ANCHOR, "zipline_anchor"),
            new Hint(TecItems.ZIPLINE_CABLE, "zipline_cable"),
            new Hint(TecItems.ZIPLINE_HANDLE, "zipline_handle"),
            // what it does and which end sends, in one line (the user, 2026-11-25: few lines, short)
            new Hint(TecItems.ROPEWAY_STATION, "ropeway_station"),
            new Hint(TecItems.ROPEWAY_PIER, "ropeway_pier"),
            new Hint(TecItems.ROPEWAY_TOWER, "ropeway_tower"),
            new Hint(TecItems.GONDOLA, "gondola"),
            // pushing and loading, in one line
            new Hint(TecItems.HAND_TRUCK, "hand_truck"),
            new Hint(TecItems.PACKING_WRAP, "packing_wrap"),
            // with a Nookworks Baler beside it, its cargo goes in bales; the Baler, decor in Nookworks, says what it does here
            new Hint(TecItems.ROPEWAY_STATION, "ropeway_station_baling"),
            new Hint(dev.nookworks.registry.ModRecycling.BALER, "baler"),
            new Hint(TecItems.BATTERY, "battery"),
            new Hint(TecItems.LARGE_BATTERY, "battery"),
            // that it follows the sun and wants open sky: nothing else says so before it is set down
            new Hint(TecItems.SOLAR_TROUGH, "solar_trough"),
            new Hint(TecItems.COKE_OVEN, "coke_oven"),
            new Hint(TecItems.BLAST_FURNACE, "blast_furnace"),
            new Hint(TecItems.TAR_STILL, "tar_still"),
            // what it takes - the Tar Still's benzene, Nookworks' methanol, gunpowder and iron - nothing on its screen says
            new Hint(TecItems.DYE_WORKS, "dye_works"),
            new Hint(TecItems.DESULFURIZER, "desulfurizer"),
            // quenched in brine before it cools: the cauldron it needs is made, not found, and nothing on the ingot says so
            new Hint(TecItems.RED_HOT_STEEL_INGOT, "red_hot_steel_ingot"),
            new Hint(TecItems.HARDENED_STEEL, "hardened_steel"),
            // Nookworks' Wrench splices beams in line, which nothing on a beam shows
            new Hint(TecItems.H_BEAM, "h_beam"),
            new Hint(TecItems.PRIMED_H_BEAM, "h_beam"),
            // a brace used on a brace carries its line on into the open, where there is nothing to set the next against
            new Hint(TecItems.STEEL_BRACE, "steel_brace"),
            new Hint(TecItems.MONITOR_CONTROLLER, "monitor"),
            new Hint(TecItems.MONITOR_SCREEN, "monitor"));

    /** How wide a hint runs before it is broken: as the game's own tooltips are broken (Tooltip#create, 170). */
    private static final int WIDTH = 170;

    /** The hints of baling at a Ropeway Station, shown only while Cargo Bales can be had. */
    private static final java.util.Set<String> BALING = java.util.Set.of("ropeway_station_baling", "baler");

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        List<Component> lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        boolean any = false;
        // read for a search, not shown: the creative search builds its index with no player (on a thread of its own:
        // neither the keys nor the font asked), a recipe viewer asks for everything - the hints' own words found, never
        // "Shift" (r24 review, GM-04; as Nookworks' HintTooltips since its r23)
        boolean indexing = event.getFlags().shouldDisplayAllInformation() || event.getEntity() == null;
        boolean shown = indexing || net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        for (Hint hint : HINTS) {
            if (stack.is(hint.item().get().asItem())) {
                if (!TecParts.enabled(hint.item().get())) {
                    return;
                }
                if (BALING.contains(hint.key()) && !TecParts.enabled(TecItems.BALE.get())) {
                    continue; // the Baler's work is packing's: with that part off, or Nookworks' recycling, it says none
                }
                if (indexing) {
                    lines.add(at++, Component.translatable(key(hint.key())).withStyle(ChatFormatting.GRAY));
                } else if (shown) {
                    for (Component line : broken(Component.translatable(key(hint.key())).withStyle(ChatFormatting.GRAY))) {
                        lines.add(at++, line); // a thing's hints in order
                    }
                }
                any = true;
            }
        }
        if (any && !shown) {
            lines.add(at++, shiftLine());
        }
        GlobalPos start = any ? stack.get(TecComponents.WIRE_START.get()) : null;
        if (start != null) {
            BlockPos from = start.pos();
            lines.add(at, Component.translatable("tooltip.nooktech.started_at", from.getX(), from.getY(), from.getZ())
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    /** The dim line under a name that says Shift shows more: an item's hints, a speed gear's other uses. */
    public static Component shiftLine() {
        return Component.translatable("tooltip.nooktech.shift_hint").withStyle(ChatFormatting.DARK_GRAY);
    }

    /**
     * {@code line} broken into lines no wider than {@link #WIDTH}, each in its style: Japanese and Chinese between words
     * (TecScreen#wrap, Nookworks' CjkLines), anything else at its spaces.
     */
    static List<Component> broken(Component line) {
        var font = net.minecraft.client.Minecraft.getInstance().font;
        List<Component> lines = new java.util.ArrayList<>();
        for (net.minecraft.util.FormattedCharSequence piece : TecScreen.wrap(font, line, WIDTH)) {
            StringBuilder text = new StringBuilder();
            piece.accept((index, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
            lines.add(Component.literal(text.toString()).withStyle(line.getStyle()));
        }
        return lines;
    }

    private static String key(String name) {
        return "tooltip.nooktech.hint." + name;
    }

    /** Every hint's lang key, the started line's and the Shift line's, for the test that checks each is written. */
    public static List<String> keys() {
        List<String> keys = new java.util.ArrayList<>(HINTS.stream().map(hint -> key(hint.key())).distinct().toList());
        keys.add("tooltip.nooktech.started_at");
        keys.add("tooltip.nooktech.shift_hint");
        return keys;
    }

    private TecHintTooltips() {}
}
