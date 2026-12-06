package dev.nooktech.conveyor;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.sorter.SorterTier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Splitter Tunnel and Precision Splitter Tunnel (分割トンネル, 精密分割トンネル; the user, 2026-11-25: 「仕分けトンネルとは
 * 別に、分割トンネルが欲しいな。似たような感じの見た目でいい」): a Sorting Tunnel's belt and hood that sends what comes in
 * left, straight on and right by shares, whatever it is (SplitterTunnelBlockEntity). Laid, aimed at, broken off its
 * belt and carried through as a Sorting Tunnel is - it is one, splitting where that one sorts - its roof's plate copper
 * and marked with three ways. The plain one deals each item at random; the Precision one at random or in turn, a run of
 * 1 to 64 one way at a time ({@link #tier}: the Precision's Settings tab has the two).
 */
public class SplitterTunnelBlock extends SortingTunnelBlock {
    public SplitterTunnelBlock(SorterTier tier, BlockBehaviour.Properties properties) {
        super(tier, properties);
    }

    @Override
    protected BlockEntityType<? extends SortingTunnelBlockEntity> entityType() {
        return TecBlockEntities.SPLITTER_TUNNEL.get();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SplitterTunnelBlockEntity(pos, state);
    }
}
