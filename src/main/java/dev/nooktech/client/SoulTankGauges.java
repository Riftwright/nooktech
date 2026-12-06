package dev.nooktech.client;

import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.nooktech.machine.SoulStirring;
import dev.nooktech.machine.TankKind;
import dev.nookworks.client.gui.MachineScreen;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * The two tanks the add-on gives Nookworks' Stirring Tank (machine.SoulStirring) - creosote oil, liquid experience -
 * drawn in its row after its own tanks, as they are drawn (Nookworks' MachineScreen#addGauges, its next bd3269f8): the
 * add-on's icons and colours, what they hold as the menu is told it (mixin.MachineMenuMixin), and where they come from
 * on hover. They stood in its Extra Slots tab before, under the gear (the user, 2026-11-25: 「なんで攪拌槽の経験値と
 * クレオソートだけ追加スロットに入ってるの？変だと思わなかった？」). Their room in the row is made on both sides as the
 * add-on is constructed (NookTech: MachineLayout#addTanks); this tells the client how to draw them.
 */
public final class SoulTankGauges {
    private SoulTankGauges() {}

    /** Hands Nookworks the two gauges, creosote oil then liquid experience, in the order their room was made. */
    public static void register() {
        MachineScreen.addGauges(MachineLayout.STIRRING_TANK, List.of(gauge(SoulStirring.CREOSOTE), gauge(SoulStirring.EXPERIENCE)));
    }

    private static MachineScreen.AddOnGauge gauge(int which) {
        TankKind kind = SoulStirring.kind(which);
        return new MachineScreen.AddOnGauge() {
            @Override
            public void icon(GuiGraphicsExtractor g, int x, int y, boolean empty) {
                TecIcons.tank(g, kind, x, y, empty);
            }

            @Override
            public Component name() {
                return Component.translatable(kind.translationKey());
            }

            @Override
            public int amount(MachineMenu menu) {
                return ((SoulStirring.Shown) menu).nooktech$soulAmount(which);
            }

            @Override
            public int capacity(MachineMenu menu) {
                return SoulStirring.TANK;
            }

            @Override
            public int colour() {
                return TecIcons.colour(kind);
            }

            @Override
            public int lit() {
                return TecIcons.lit(kind);
            }

            @Override
            public @Nullable Component hint() {
                return Component.translatable("gui.nooktech.stirring_tank.soul_tanks.hint");
            }
        };
    }
}
