package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.hopper.IntakeMenu;
import dev.nooktech.hopper.LongHopperIntakeBlockEntity;
import dev.nooktech.upgrade.SpeedGear;
import dev.nookworks.client.gui.tab.ScreenTabs;
import dev.nookworks.client.gui.tab.TabbedScreen;
import dev.nookworks.machine.MachineStatus;
import dev.nookworks.machine.RedstoneMode;
import dev.nookworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** A Long Hopper intake's screen: its buffer, the speed gear's fitting, and how its line stands. */
public class IntakeScreen extends TecScreen<IntakeMenu> implements TabbedScreen {
    public IntakeScreen(IntakeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, IntakeMenu.WIDTH, IntakeMenu.HEIGHT, IntakeMenu.BAY_BOTTOM, IntakeMenu.STATUS_Y, IntakeMenu.INVENTORY_Y);
    }

    @Override
    protected ScreenTabs makeTabs() {
        return new ScreenTabs(this, this.menu.tabs());
    }

    @Override
    public ScreenTabs tabs() {
        return this.screenTabs();
    }

    @Override
    protected RedstoneMode redstoneMode() {
        return this.menu.redstoneMode();
    }

    @Override
    protected int redstoneButton() {
        return IntakeMenu.BUTTON_REDSTONE;
    }

    @Override
    protected Component statusLine() {
        return Component.translatable(this.menu.status().translationKey(), this.menu.outlets(), this.menu.inTransit());
    }

    @Override
    protected MachineStatus.Tone tone() {
        return this.menu.status().tone;
    }

    /** What its status has more to say, as a machine's does: what an outlet needs to join its line. */
    @Override
    protected @Nullable Component statusDetail() {
        String key = this.menu.status().translationKey() + ".detail";
        return Language.getInstance().has(key) ? Component.translatable(key) : null;
    }

    @Override
    protected boolean isFitting(Slot slot) {
        return slot.index == LongHopperIntakeBlockEntity.BUFFER;
    }

    @Override
    protected ItemStack hint(Slot slot) {
        return this.isFitting(slot) ? new ItemStack(ModItems.GOLD_SORTER_GEAR.get()) : ItemStack.EMPTY;
    }

    @Override
    protected void tooltip(List<Component> lines, int mouseX, int mouseY) {
        if (this.isHovering(IntakeMenu.GEAR_X, IntakeMenu.SLOT_Y, 16, 16, mouseX, mouseY) && this.menu.gear().isEmpty()) {
            lines.add(Component.translatable("gui.nooktech.long_hopper.gear"));
            lines.add(Component.translatable("gui.nooktech.long_hopper.pace", UpgradeTooltips.hopperPace(SpeedGear.NONE))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
