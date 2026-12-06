package dev.nooktech.storage;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * One container of a network as a terminal's screen shows it: its tile at the left (what it is, where, how full, its
 * settings) and what it holds, each kind of item once with how many. Sent by the server when it changes; records, so a
 * tile is sent again only when something in it is not as last sent.
 *
 * @param id       the screen's number for it, the same while the screen is open
 * @param pos      where it stands
 * @param name     its name: as renamed in an anvil, a large chest's, or its block's
 * @param icon     its block's item, drawn on its tile
 * @param ender    an Ender Chest: what it shows is the viewer's own
 * @param slots    its slots
 * @param used     its slots with something in them
 * @param fill     how full it is, in thousandths: each slot by how near its stack is to as many as the slot takes
 * @param full     nothing more of anything fits: every slot holds as many as it takes
 * @param settings how the terminal routes items through it
 * @param guard    why it is not reached into (StorageNetwork#guard): free, claimed, or locked by a key
 * @param items    what it holds, each kind once
 * @param counts   how many of each, in the order of {@code items}
 */
public record StorageTile(int id, BlockPos pos, Component name, ItemResource icon, boolean ender, int slots, int used, int fill, boolean full,
        StorageSettings settings, int guard, List<ItemResource> items, List<Long> counts) {
    /** The most kinds of item one tile sends: past it a container with thousands of slots (another mod's) shows its first. */
    public static final int MOST_KINDS = 4096;

    public static final StreamCodec<RegistryFriendlyByteBuf, StorageTile> STREAM_CODEC = StreamCodec.of(StorageTile::write, StorageTile::read);

    private static void write(RegistryFriendlyByteBuf buf, StorageTile tile) {
        buf.writeVarInt(tile.id);
        buf.writeBlockPos(tile.pos);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, tile.name);
        ItemResource.STREAM_CODEC.encode(buf, tile.icon);
        buf.writeBoolean(tile.ender);
        buf.writeVarInt(tile.slots);
        buf.writeVarInt(tile.used);
        buf.writeVarInt(tile.fill);
        buf.writeBoolean(tile.full);
        buf.writeBoolean(tile.settings.locked());
        buf.writeVarInt(tile.settings.insert());
        buf.writeVarInt(tile.settings.extract());
        buf.writeVarInt(tile.guard);
        buf.writeVarInt(tile.items.size());
        for (int i = 0; i < tile.items.size(); i++) {
            ItemResource.STREAM_CODEC.encode(buf, tile.items.get(i));
            buf.writeVarLong(tile.counts.get(i));
        }
    }

    private static StorageTile read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        BlockPos pos = buf.readBlockPos();
        Component name = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        ItemResource icon = ItemResource.STREAM_CODEC.decode(buf);
        boolean ender = buf.readBoolean();
        int slots = buf.readVarInt();
        int used = buf.readVarInt();
        int fill = buf.readVarInt();
        boolean full = buf.readBoolean();
        StorageSettings settings = new StorageSettings(buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
        int guard = buf.readVarInt();
        int kinds = Math.min(buf.readVarInt(), MOST_KINDS);
        List<ItemResource> items = new ArrayList<>(kinds);
        List<Long> counts = new ArrayList<>(kinds);
        for (int i = 0; i < kinds; i++) {
            items.add(ItemResource.STREAM_CODEC.decode(buf));
            counts.add(buf.readVarLong());
        }
        return new StorageTile(id, pos, name, icon, ender, slots, used, fill, full, settings, guard, items, counts);
    }

    /** Whether the terminal may not reach into it (a claim, a key): its contents untold, never routed through. */
    public boolean guarded() {
        return this.guard != 0;
    }

    /**
     * What it holds most of, by count (the first so found of two as many), or nothing for an empty container: drawn small
     * on its tile, so a row of like chests tells itself apart.
     */
    public ItemResource mostHeld() {
        int most = -1;
        for (int i = 0; i < this.counts.size(); i++) {
            if (most < 0 || this.counts.get(i) > this.counts.get(most)) {
                most = i;
            }
        }
        return most < 0 ? ItemResource.EMPTY : this.items.get(most);
    }

    /** How many of {@code resource} it holds. */
    public long count(ItemResource resource) {
        int at = this.items.indexOf(resource);
        return at < 0 ? 0 : this.counts.get(at);
    }
}
