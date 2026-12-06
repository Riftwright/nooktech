package dev.nooktech.upgrade;

import dev.nooktech.registry.TecAttachments;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The one slot of a Nookworks machine's upgrade, as its screen's menu sees it on the server: the attachment's part,
 * read and written in place, the machine marked changed so it is saved.
 */
public final class UpgradeContainer implements Container {
    private final BlockEntity machine;

    public UpgradeContainer(BlockEntity machine) {
        this.machine = machine;
    }

    /** The machine whose fitting it is (what a part fitted in it counts in, for the advancements). */
    public BlockEntity machine() {
        return this.machine;
    }

    private MachineUpgrades upgrades() {
        return this.machine.getData(TecAttachments.UPGRADES.get());
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        MachineUpgrades fitted = this.machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted == null || fitted.part().isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        MachineUpgrades fitted = this.machine.getExistingDataOrNull(TecAttachments.UPGRADES.get());
        return fitted == null ? ItemStack.EMPTY : fitted.part();
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack part = this.getItem(slot);
        if (part.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack[] taken = new ItemStack[1];
        // the job under way kept at its share of its work across the change (GearPace#changing)
        GearPace.changing(this.machine, () -> {
            taken[0] = part.split(count);
            if (part.isEmpty()) {
                this.upgrades().setPart(ItemStack.EMPTY);
            }
        });
        this.setChanged();
        return taken[0];
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack part = this.getItem(slot);
        GearPace.changing(this.machine, () -> this.upgrades().setPart(ItemStack.EMPTY));
        return part;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        GearPace.changing(this.machine, () -> this.upgrades().setPart(stack));
        this.setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    /** Only a part its machine takes (a speed gear where a gear goes): the Water Pump's screen asks it, as a slot of the machine's. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        Upgrades.Kind kind = Upgrades.kindOf(this.machine);
        return kind != null && Upgrades.fits(kind, stack);
    }

    @Override
    public void setChanged() {
        this.machine.setChanged();
        // a Planter's field grows with its gear: told now, not at its next second's asking (PlanterGears)
        if (this.machine instanceof dev.nookworks.machine.PlanterBlockEntity planter && planter.getLevel() != null
                && !planter.getLevel().isClientSide()) {
            planter.refreshReach();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this.machine, player);
    }

    @Override
    public void clearContent() {
        GearPace.changing(this.machine, () -> this.upgrades().setPart(ItemStack.EMPTY));
    }
}
