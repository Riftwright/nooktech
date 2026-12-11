package dev.nooktech.machine;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.nooktech.registry.TecBlockEntities;
import dev.nookworks.feature.DrawRights;
import dev.nookworks.machine.MachineIO;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The upper parts' of a block of ours taller than one whose own block entity is its foot's (the Zipline Anchor, the
 * Ropeway Station, the Large Battery): it holds nothing, draws nothing and does nothing. It is there because the game
 * expects a block entity in every state of a block that has them: world generation (a structure's template) puts a
 * placeholder at each, and the loaded chunk asks the block for its entity there - an upper part with none left "Tried
 * to load a block entity ... but failed" in the server's log, once for each (Nookworks' 2f930516, 2026-12-09, for its
 * own; the user, 2026-12-10: 「11は今直して」). Vanilla's beds have one in both halves for the same reason.
 */
public class UpperPartBlockEntity extends BlockEntity {
    public UpperPartBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.UPPER_PART.get(), pos, state);
    }

    /** The one for {@code state}: a Nookworks machine part's answers for its body's owner ({@link OfPart}). */
    public static UpperPartBlockEntity of(BlockPos pos, BlockState state) {
        return state.getBlock() instanceof MachineIO.Part ? new OfPart(pos, state) : new UpperPartBlockEntity(pos, state);
    }

    /**
     * A Nookworks machine part's (the Large Battery's upper half): its owner is its body's, so power drawn through it is
     * asked of claims as drawn by its body. Nookworks 1.12.0's MachineIO asks a part as its body only while it has no
     * block entity of its own; asked as this one, owning nothing, a stranger's battery could have drawn from a claimed
     * cable through its upper half (Nookworks asks a part as its body always since 2f930516).
     */
    public static class OfPart extends UpperPartBlockEntity implements DrawRights.Owned {
        /** Answers kept for it only while its body is not there to keep them (never asked then: it has no owner). */
        private @Nullable DrawRights spare;

        public OfPart(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        private DrawRights.@Nullable Owned body() {
            if (this.level == null || !(this.getBlockState().getBlock() instanceof MachineIO.Part part)) {
                return null;
            }
            BlockPos at = part.body(this.getBlockState(), this.worldPosition);
            return !at.equals(this.worldPosition) && this.level.getBlockEntity(at) instanceof DrawRights.Owned owned ? owned : null;
        }

        @Override
        public @Nullable UUID owner() {
            DrawRights.Owned body = this.body();
            return body == null ? null : body.owner();
        }

        /** Its body's owner is set as its body is set down: nothing of its own to keep. */
        @Override
        public void setOwner(@Nullable UUID owner) {}

        @Override
        public DrawRights drawRights() {
            DrawRights.Owned body = this.body();
            if (body != null) {
                return body.drawRights();
            }
            if (this.spare == null) {
                this.spare = new DrawRights();
            }
            return this.spare;
        }
    }
}
