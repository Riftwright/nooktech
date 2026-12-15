package dev.nooktech.client.settings;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecSettings;
import dev.nooktech.TecStartupConfig;
import dev.nooktech.client.settings.SettingsModel.Opt;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Mods > Nook Technology > Config: every setting of the add-on on the series' settings screen ({@link SettingsScreen},
 * our copy of Nookworks'). What is ours: a part switched off whose things others are made of is asked about first, the
 * things that would go with it shown ({@link GoesWithScreen}).
 */
public final class TecSettingsScreen extends SettingsScreen {
    public TecSettingsScreen(ModContainer mod, @Nullable Screen parent) {
        super(mod, parent, Component.translatable("nooktech.configuration.title"), "nooktech.settings.", TecSettings.groups());
    }

    @Override
    protected boolean restartNeeded() {
        return TecStartupConfig.restartNeeded();
    }

    @Override
    protected void switchTo(Opt opt, boolean on) {
        String part = on ? null : TecSettings.partOf(opt);
        List<Item> lost = part == null ? List.of() : TecSettings.goesWith(part, TecSettingsScreen::on);
        if (lost.isEmpty()) {
            this.set(opt, on);
            return;
        }
        this.minecraft.gui.setScreen(new GoesWithScreen(this, lost, () -> {
            this.set(opt, false);
            this.minecraft.gui.setScreen(this);
        }));
    }

    /** A part's switch as this screen has it (changed here and not yet written, too). */
    private static boolean on(String part) {
        ModConfigSpec.BooleanValue value = TecStartupConfig.setting(part);
        return value == null || (TecStartupConfig.SPEC.isLoaded() ? value.getRaw() : value.getDefault());
    }
}
