package dev.nooktech.magnet;

import java.util.List;

import dev.nooktech.NookTech;
import dev.nooktech.conveyor.ConveyorBeltBlockEntity;
import dev.nooktech.registry.TecBlockEntities;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.entity.ContainerUser;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

/**
 * The Short-Range Magnet Chest (近距離マグネットチェスト; the user, 2026-10-31: Nookworks' Magnet Chest pulls in everything
 * for five blocks round, where one that took only what lies right by it would take a machine's drops - the Desulfurizer's
 * sulfur dust out of its flue - for a Long Hopper or a belt to carry on): a 27-slot chest pulling the items lying within
 * {@link #RADIUS} block of it - the 3 x 3 x 3 round it - every few ticks, as Nookworks' does within five. What is still in
 * its pickup delay, or marked PreventRemoteMovement (machines' only with AllowMachineRemoteMovement), it leaves, as
 * Nookworks' does; and what rides a running Conveyor Belt past it, which the belt is carrying somewhere (lying on a belt
 * that stands, it is taken). Emptied by hoppers as any chest; read by a comparator.
 */
public class ShortRangeMagnetChestBlockEntity extends BaseContainerBlockEntity {
    public static final int RADIUS = 1;
    private static final int INTERVAL = 4;

    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    /**
     * Opened and shut with a metal lid's sound, as Nookworks' Magnet Chest is beside it, the pair one make (r21 review,
     * D13-3: both opened in silence).
     */
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            ShortRangeMagnetChestBlockEntity.this.playSound(SoundEvents.IRON_TRAPDOOR_OPEN);
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            ShortRangeMagnetChestBlockEntity.this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE);
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int previous, int current) {}

        @Override
        public boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof ChestMenu menu && menu.getContainer() == ShortRangeMagnetChestBlockEntity.this;
        }
    };

    public ShortRangeMagnetChestBlockEntity(BlockPos pos, BlockState state) {
        super(TecBlockEntities.SHORT_RANGE_MAGNET_CHEST.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShortRangeMagnetChestBlockEntity chest) {
        // each chest on a beat of its own; a full one looks again only once something has left it
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), INTERVAL) == 0 && level instanceof ServerLevel server && !chest.full()) {
            chest.collect(server);
        }
    }

    /** Whether no slot has room for anything. */
    private boolean full() {
        for (ItemStack held : this.items) {
            if (held.isEmpty() || held.getCount() < Math.min(held.getMaxStackSize(), this.getMaxStackSize())) {
                return false;
            }
        }
        return true;
    }

    /** The space it pulls from: the blocks round it, over and under them, and its own. */
    public AABB reach() {
        return new AABB(this.worldPosition).inflate(RADIUS);
    }

    /** Pulls every item in its reach that fits, but what a running belt carries. Public for tests. */
    public void collect(ServerLevel level) {
        List<ItemEntity> found = level.getEntitiesOfClass(ItemEntity.class, this.reach(), EntitySelector.ENTITY_STILL_ALIVE);
        var handler = VanillaContainerWrapper.of(this);
        for (ItemEntity entity : found) {
            var data = entity.getPersistentData();
            if (entity.hasPickUpDelay() || ConveyorBeltBlockEntity.riding(entity)
                    || data.getBooleanOr("PreventRemoteMovement", false) && !data.getBooleanOr("AllowMachineRemoteMovement", false)) {
                continue;
            }
            ItemStack stack = entity.getItem();
            ItemStack rest = ItemUtil.insertItemReturnRemaining(handler, stack.copy(), false, null);
            if (rest.getCount() == stack.getCount()) {
                continue;
            }
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, entity.getX(), entity.getY() + 0.2, entity.getZ(), 3, 0.1, 0.1, 0.1, 0.02);
            if (rest.isEmpty()) {
                entity.discard();
            } else {
                entity.setItem(rest);
            }
        }
    }

    @Override
    public void startOpen(ContainerUser user) {
        if (!this.remove && !user.getLivingEntity().isSpectator()) {
            this.openersCounter.incrementOpeners(user.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState(),
                    user.getContainerInteractionRange());
        }
    }

    @Override
    public void stopOpen(ContainerUser user) {
        if (!this.remove && !user.getLivingEntity().isSpectator()) {
            this.openersCounter.decrementOpeners(user.getLivingEntity(), this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    @Override
    public List<ContainerUser> getEntitiesWithContainerOpen() {
        return this.openersCounter.getEntitiesWithContainerOpen(this.getLevel(), this.getBlockPos());
    }

    /** Its lid shut once no one has it open any more (ShortRangeMagnetChestBlock's tick, as a chest's). */
    public void recheckOpen() {
        if (!this.remove) {
            this.openersCounter.recheckOpeners(this.getLevel(), this.getBlockPos(), this.getBlockState());
        }
    }

    private void playSound(SoundEvent event) {
        BlockPos pos = this.worldPosition;
        this.level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, event, SoundSource.BLOCKS, 0.5F,
                this.level.getRandom().nextFloat() * 0.1F + 1.0F);
    }

    /** Its screen's title says what it does, as Nookworks' Magnet Chest's does: its screen is a plain chest's. */
    @Override
    protected Component getDefaultName() {
        return Component.translatable("container." + NookTech.MODID + ".short_range_magnet_chest");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return ChestMenu.threeRows(containerId, inventory, this);
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
    }
}
