package dev.nooktech.hopper;

import java.util.Map;

import dev.nooktech.registry.TecBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The Long Hopper: one item for the whole line (the user, 2026-10-25: a thing used this often should not crowd the
 * inventory or send a player back to the chest for the other part). Set down it is a pipe; Nookworks' Wrench makes it an
 * intake or an outlet where it stands (LongHopperRoles). It is the item of all three blocks, so each gives it back
 * broken, picked with the pick key, or named by Jade.
 */
public class LongHopperItem extends BlockItem {
    public LongHopperItem(Block pipe, Item.Properties properties) {
        super(pipe, properties);
    }

    @Override
    public void registerBlocks(Map<Block, Item> map, Item item) {
        super.registerBlocks(map, item);
        map.put(TecBlocks.LONG_HOPPER_INTAKE.get(), item);
        map.put(TecBlocks.LONG_HOPPER_OUTLET.get(), item);
    }
}
