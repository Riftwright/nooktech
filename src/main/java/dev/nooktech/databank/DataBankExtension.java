package dev.nooktech.databank;

import org.jspecify.annotations.Nullable;

import dev.nooktech.NookTech;
import dev.nooktech.TecParts;
import dev.nooktech.registry.TecItems;
import dev.nookworks.spawner.SpawnerControllerBlockEntity;
import dev.nookworks.spawner.SpawnerControllerExtensions;
import dev.nookworks.spawner.SpawnerControllerMenu;
import dev.nookworks.spawner.SpawnerLinkReceiverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Mob Data Bank's page on the Spawner Controller's screen, its server half (Nookworks 1.4's controller pages): one
 * slot for the spawn egg fed in - the bank's own, through the controller's receiver - the player's inventory under it, the
 * numbers its page shows ({@link #data}), and its buttons (clearing a strength of the redstone map). The mob book itself,
 * and the map, go to the screen in a payload of the add-on's own ({@link DataBankNetwork}), as do a mob clicked to switch
 * to and one picked for a strength - a mob is no button id.
 * <p>
 * The page is there on every controller (Nookworks' tabs are the same for all) but where the bank cannot be had
 * ({@link #shown}); with no bank beside its receiver it says where one goes, and its slot keeps what is put in only till
 * the screen closes, when it goes back to the player. The screen is held to the bank it opened with ({@link #stillValid}). Without
 * its standing power the page does not open (the user, 2026-11-03): its slot takes nothing, its buttons do nothing, and an
 * egg already in the bank stays in the bank's keeping unseen - the slot reads empty and gives nothing - to register when
 * the power is back (it showed over the page's cover, 0.3.0's check).
 */
public final class DataBankExtension implements SpawnerControllerExtensions.Extension {
    public static final Identifier ID = NookTech.id("data_bank");

    /** Its slot on the page, relative to the panel: at the top of its bay (client/databank/DataBankPage), the grid under it. */
    public static final int SLOT_X = 8;
    public static final int SLOT_Y = 17;

    /** Its numbers: a bank beside the receiver (1/0). */
    public static final int PRESENT = 0;
    /** Whether the bank has its power (1/0). */
    public static final int POWERED = 1;
    /** Minutes its data is kept for still without power. */
    public static final int MINUTES_LEFT = 2;
    /** Ticks till it may switch again. */
    public static final int COOLDOWN = 3;
    /** Spawners the receiver reaches. */
    public static final int LINKED = 4;
    /** Its last result ({@link MobDataBankBlockEntity.Result}). */
    public static final int RESULT = 5;
    /** Ticks since that result, up to 200. */
    public static final int RESULT_AGE = 6;
    /** Whole minutes since it last switched, plus one (0: never), up to 30,000. */
    public static final int SINCE_SWITCH = 7;
    /** Whether the receiver holds a switch's power (1/0). */
    public static final int CAN_PAY = 8;
    public static final int DATA_COUNT = 9;

    /** Its buttons: 0 to 15 clear that strength of the redstone map. */
    public static final int CLEAR_MAP = 0;

    @Override
    public Identifier id() {
        return ID;
    }

    @Override
    public int slotCount() {
        return 1;
    }

    @Override
    public Container container(SpawnerControllerBlockEntity controller) {
        return new BankSlot(controller);
    }

    /**
     * Whether the client's open controller screen shows a bank without its power, as the client half works it out
     * (NookTechClient sets it; false on a server). There the egg slot stands on a container of Nookworks' that takes
     * anything, so the client moved an egg into it - a shift-click from the inventory, a click - that the server, whose
     * slot takes none then ({@link BankSlot#getMaxStackSize}), put back: the egg blinked out and in (the 1.2.0 self-review,
     * 2026-12-09; the user, of that flicker: 「直して」).
     */
    private static java.util.function.BooleanSupplier clientDark = () -> false;

    public static void clientDark(java.util.function.BooleanSupplier dark) {
        clientDark = dark;
    }

    /** The one set, for a test to put back. */
    public static java.util.function.BooleanSupplier clientDark() {
        return clientDark;
    }

    /**
     * Only an egg that registers its mob: none of a boss's or of a mob not to be taken out; and on the client none while
     * the bank has no power ({@link #clientDark}), as the server takes none then.
     */
    @Override
    public boolean mayPlace(int index, ItemStack stack) {
        return MobBook.registers(stack) != null && !clientDark.getAsBoolean();
    }

    @Override
    public int[] slotPosition(int index) {
        return new int[] {SLOT_X, SLOT_Y};
    }

    @Override
    public int dataCount() {
        return DATA_COUNT;
    }

    @Override
    public ContainerData data(SpawnerControllerBlockEntity controller) {
        return new BankData(controller);
    }

    @Override
    public boolean showsInventory() {
        return true;
    }

    @Override
    public void buttonPressed(SpawnerControllerMenu menu, @Nullable SpawnerControllerBlockEntity controller, Player player, int button) {
        if (controller == null || player.isSpectator() || !(controller.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        MobDataBankBlockEntity bank = bank(controller);
        if (bank != null && bank.powered() && button >= CLEAR_MAP && button < CLEAR_MAP + MobDataBankBlockEntity.STRENGTHS) {
            bank.map(level, button - CLEAR_MAP, null);
        }
    }

    /** The bank the controller {@code controller} works: the one beside the receiver it stands on, or null. */
    public static @Nullable MobDataBankBlockEntity bank(SpawnerControllerBlockEntity controller) {
        SpawnerLinkReceiverBlockEntity receiver = controller.receiver();
        Level level = controller.getLevel();
        return receiver == null || level == null ? null : MobDataBankBlockEntity.beside(level, receiver.getBlockPos());
    }

    /**
     * The screen stays open on the bank it opened with, or on none: false once that bank is gone (broken, or its receiver
     * gone, so its dropped egg cannot be taken twice through the slot), or once a bank stands where none did. The page is
     * there on every controller, so a controller without a bank keeps its screen.
     */
    @Override
    public boolean stillValid(SpawnerControllerBlockEntity controller, Player player) {
        BankSlot slot = player.containerMenu instanceof SpawnerControllerMenu menu ? slotOf(menu) : null;
        if (slot == null) {
            return true;
        }
        MobDataBankBlockEntity now = bank(controller);
        if (slot.opened == null) {
            return now == null;
        }
        return now != null && !now.isRemoved() && now.getBlockPos().equals(slot.opened);
    }

    /** The page left out where the bank cannot be had: the add-on's mob_data_bank part off, or what it needs of Nookworks. */
    @Override
    public boolean shown(SpawnerControllerBlockEntity controller) {
        return TecParts.enabled(TecItems.MOB_DATA_BANK.get());
    }

    /** The screen closed: what is left in the page's holding slot (no bank to take it) goes back to the player. */
    @Override
    public void removed(SpawnerControllerMenu menu, @Nullable SpawnerControllerBlockEntity controller, Player player) {
        BankSlot slot = slotOf(menu);
        if (slot != null && !slot.stray.isEmpty()) {
            giveBack(player, slot.stray);
            slot.stray = ItemStack.EMPTY;
        }
    }

    /** The page's slot in {@code menu}, or null (a client's menu). */
    static @Nullable BankSlot slotOf(SpawnerControllerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot.container instanceof BankSlot bankSlot) {
                return bankSlot;
            }
        }
        return null;
    }

    /**
     * {@code stack} back to {@code player}: into their inventory, or dropped where they are when they are dead or have
     * left (their inventory already dropped, or already saved), as vanilla's clearContainer does.
     */
    static void giveBack(Player player, ItemStack stack) {
        if (!player.isAlive() || player instanceof net.minecraft.server.level.ServerPlayer server && server.hasDisconnected()) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        } else {
            player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        }
    }

    /** The page's slot: the egg slot of the bank beside the controller's receiver, looked up each time; a holding place with none. */
    static final class BankSlot implements Container {
        private final SpawnerControllerBlockEntity controller;
        /** Where the bank stood when the screen opened, or null for none: the screen is held to it ({@link #stillValid}). */
        final @Nullable BlockPos opened;
        ItemStack stray = ItemStack.EMPTY;

        BankSlot(SpawnerControllerBlockEntity controller) {
            this.controller = controller;
            MobDataBankBlockEntity bank = DataBankExtension.bank(controller);
            this.opened = bank == null ? null : bank.getBlockPos().immutable();
        }

        private @Nullable Container bank() {
            MobDataBankBlockEntity bank = DataBankExtension.bank(this.controller);
            return bank == null ? null : bank.eggs();
        }

        /** A bank there without its power: its egg is kept out of sight and out of reach till the power is back. */
        private boolean dark() {
            MobDataBankBlockEntity bank = DataBankExtension.bank(this.controller);
            return bank != null && !bank.powered();
        }

        @Override
        public int getContainerSize() {
            return 1;
        }

        @Override
        public boolean isEmpty() {
            return this.getItem(0).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            if (this.dark()) {
                return ItemStack.EMPTY;
            }
            Container bank = this.bank();
            return bank != null ? bank.getItem(0) : this.stray;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            if (this.dark()) {
                return ItemStack.EMPTY;
            }
            Container bank = this.bank();
            if (bank != null) {
                return bank.removeItem(0, count);
            }
            ItemStack taken = this.stray.split(count);
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (this.dark()) {
                return ItemStack.EMPTY;
            }
            Container bank = this.bank();
            if (bank != null) {
                return bank.removeItemNoUpdate(0);
            }
            ItemStack taken = this.stray;
            this.stray = ItemStack.EMPTY;
            return taken;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (this.dark()) {
                return; // the egg kept unseen is never overwritten (an empty set from the hidden slot would lose it)
            }
            Container bank = this.bank();
            if (bank != null) {
                bank.setItem(0, stack);
            } else {
                this.stray = stack;
            }
        }

        @Override
        public void setChanged() {
            Container bank = this.bank();
            if (bank != null) {
                bank.setChanged();
            }
        }

        /** Nothing goes into a bank without its power: its page does not open then (a shift-click moves nothing either). */
        @Override
        public int getMaxStackSize() {
            MobDataBankBlockEntity bank = DataBankExtension.bank(this.controller);
            return bank != null && !bank.powered() ? 0 : Container.super.getMaxStackSize();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            this.setItem(0, ItemStack.EMPTY);
        }
    }

    /** The page's numbers, read off the bank beside the controller's receiver each time they are sent. */
    static final class BankData implements ContainerData {
        private final SpawnerControllerBlockEntity controller;

        BankData(SpawnerControllerBlockEntity controller) {
            this.controller = controller;
        }

        @Override
        public int get(int index) {
            MobDataBankBlockEntity bank = bank(this.controller);
            Level level = this.controller.getLevel();
            if (bank == null || level == null) {
                return 0;
            }
            long now = level.getGameTime();
            return switch (index) {
                case PRESENT -> 1;
                case POWERED -> bank.powered() ? 1 : 0;
                case MINUTES_LEFT -> (int) Math.min(30_000, (bank.dataLeft(now) + 1199) / 1200);
                case COOLDOWN -> bank.cooldownLeft(now);
                case LINKED -> Math.min(30_000, bank.linked());
                case RESULT -> bank.result().ordinal();
                case RESULT_AGE -> (int) Math.min(200, bank.resultAge(now));
                case SINCE_SWITCH -> bank.sinceSwitch(now) < 0 ? 0 : (int) Math.min(30_000, bank.sinceSwitch(now) / 1200 + 1);
                case CAN_PAY -> bank.canPaySwitch() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    }
}
