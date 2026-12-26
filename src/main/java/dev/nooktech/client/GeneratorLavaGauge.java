package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.GeneratorLava;
import dev.nooktech.machine.TankKind;
import dev.nookworks.client.gui.MachineScreen;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The lava tank the add-on gives Nookworks' Generator (machine.GeneratorLava), drawn in its row on the right of its own
 * liquid fuel, as that is drawn (Nookworks' MachineScreen#addGauges): the add-on's icon and colours for lava, what the
 * tank holds as the menu is told it (mixin.MachineMenuMixin), and when it is burnt on hover. Its room in the row is made
 * on both sides as the add-on is constructed (GeneratorLava#makeRoom); this tells the client how to draw it.
 */
public final class GeneratorLavaGauge {
    private GeneratorLavaGauge() {}

    /** Hands Nookworks the gauge, where it made room for one. */
    public static void register() {
        if (!GeneratorLava.offered()) {
            return;
        }
        MachineScreen.addGauges(MachineLayout.GENERATOR, List.of(new MachineScreen.AddOnGauge() {
            @Override
            public void icon(GuiGraphicsExtractor g, int x, int y, boolean empty) {
                TecIcons.tank(g, TankKind.LAVA, x, y, empty);
            }

            @Override
            public Component name() {
                return Component.translatable(TankKind.LAVA.translationKey());
            }

            @Override
            public int amount(MachineMenu menu) {
                return ((GeneratorLava.Shown) menu).nooktech$lavaAmount();
            }

            @Override
            public int capacity(MachineMenu menu) {
                return GeneratorLava.TANK;
            }

            @Override
            public int colour() {
                return TecIcons.colour(TankKind.LAVA);
            }

            @Override
            public int lit() {
                return TecIcons.lit(TankKind.LAVA);
            }

            @Override
            public @Nullable Component hint() {
                return Component.translatable("gui.nooktech.generator.lava.hint");
            }
        }));
    }
}
