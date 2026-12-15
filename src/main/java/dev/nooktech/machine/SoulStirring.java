package dev.nooktech.machine;

import org.jspecify.annotations.Nullable;

import dev.nooktech.TecParts;
import dev.nooktech.registry.TecFluids;
import dev.nookworks.feature.Features;
import dev.nookworks.machine.GaugePouring;
import dev.nookworks.machine.GuiTank;
import dev.nookworks.machine.MachineLayout;
import dev.nookworks.machine.MachineMenu;
import dev.nookworks.menu.tab.LiquidTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * Soul sand and soul soil stirred in Nookworks' Stirring Tank (the user, 2026-11-23: 「普通の土と経験値クレオソート撹拌機で
 * ソウルソイル」, 「ソウルサンド、ソウルソイルはそれぞれ砂、土から作れるようにしていいよ」): sand into soul sand, dirt into soul
 * soil, each with creosote oil and Nookworks' liquid experience - a soul's worth - at the tank's own pace and power.
 * <p>
 * With the add-on the tank always has **two tanks more, of its own**, for the two liquids (the user: 「撹拌機のにもtec入った時だけ
 * クレオソート 液体経験値 の枠を作るんだよ、当然」 - never a bottle in the catalyst slot): {@link #TANK} mB each, filled by
 * pipe from any side through the block's fluid capability and by bucket or bottle in the screen's Liquid tab, drawn out
 * by hand there, saved with the tank and kept in its item (mixin.StirringTankMixin). Their gauges stand in the screen's
 * Extra Slots tab, where the add-on's fitting is (the panel's five gauges leave no room, and Nookworks' menu sends five
 * at most).
 * <p>
 * Dirt is Nookworks' mud too: it is stirred into soul soil while the tank holds any creosote oil or liquid experience,
 * and into mud, as ever, while it holds neither.
 */
public final class SoulStirring {
    /** Each of the two tanks holds this much, as the tank's water, oil and methanol tanks. */
    public static final int TANK = 4_000;
    /** A block's creosote oil (mB). */
    public static final int CREOSOTE_PER_BLOCK = 50;
    /** A block's liquid experience (mB): five points, a zombie's worth. */
    public static final int EXPERIENCE_PER_BLOCK = 100;
    /** The two tanks, by number: in the menu's numbers and after Nookworks' own in the Liquid tab. */
    public static final int CREOSOTE = 0;
    public static final int EXPERIENCE = 1;

    private SoulStirring() {}

    /**
     * Whether soul stirring is told of (JEI's pages and recipes): while creosote oil can be had - its bucket, so the
     * add-on's coal tar and every part under it - and Nookworks' liquid experience too. On a client, as its server has
     * them.
     * <p>
     * The tanks and the jobs themselves are the tank's whatever the parts say, as everything of a part switched off
     * "stays and works" (TecParts): creosote oil already in a world still stirs, and what a tank holds can always be
     * drawn out again (r2, Gemini I-07: hidden with the part off, what it held was shut in). It also keeps a screen's
     * menu the same on both sides whatever each side's settings are.
     */
    public static boolean offered() {
        return TecParts.enabled(TecFluids.CREOSOTE_OIL_BUCKET.get()) && Features.enabled(TecParts.NOOKWORKS_LIQUID_EXPERIENCE);
    }

    /** What tank {@code which} is, for its icon, colour and name. */
    public static TankKind kind(int which) {
        return which == CREOSOTE ? TankKind.CREOSOTE_OIL : TankKind.EXPERIENCE;
    }

    /** Whether tank {@code which} holds {@code fluid}: the add-on's creosote oil; any mod's liquid experience, as Nookworks' gauges. */
    public static boolean holds(int which, Fluid fluid) {
        return which == CREOSOTE ? fluid.isSame(TecFluids.CREOSOTE_OIL.get()) : GaugePouring.holds(GuiTank.Kind.EXPERIENCE, fluid);
    }

    /** A Stirring Tank with the add-on's two tanks (mixin.StirringTankMixin). */
    public interface Held {
        /** Tank {@code which} itself. */
        FluidStacksResourceHandler nooktech$soulTank(int which);

        /** What tank {@code which} holds (mB). */
        default int nooktech$soulStored(int which) {
            return this.nooktech$soulTank(which).getAmountAsInt(0);
        }
    }

    /** A Stirring Tank's screen's menu with the two tanks' numbers in it (mixin.MachineMenuMixin). */
    public interface Shown {
        /** Whether this menu has them. */
        boolean nooktech$soulTanks();

        /** What tank {@code which} holds, as the server last said. */
        int nooktech$soulAmount(int which);
    }

    /**
     * The Stirring Tank's tanks as its Liquid tab works them, with the add-on's two after Nookworks' own: a bucket or
     * bottle of creosote oil or liquid experience pours into them, an empty one fills from them (both flow in, as its
     * water and oil). Everything else is Nookworks' rule, asked as it was.
     */
    public static final class Liquids implements LiquidTab.Tanks {
        private final LiquidTab.Tanks own;
        private final MachineMenu menu;

        public Liquids(LiquidTab.Tanks own, MachineMenu menu) {
            this.own = own;
            this.menu = menu;
        }

        /** Whether {@code menu} is a Stirring Tank's: it has the two tanks. */
        public static boolean of(MachineMenu menu) {
            return menu.layout() == MachineLayout.STIRRING_TANK;
        }

        @Override
        public int count() {
            return this.own.count() + 2;
        }

        /** Which of ours tank {@code tank} of the tab is, or -1 for one of Nookworks'. */
        public int which(int tank) {
            int at = tank - this.own.count();
            return at == CREOSOTE || at == EXPERIENCE ? at : -1;
        }

        private @Nullable FluidStacksResourceHandler handler(int which) {
            BlockEntity machine = this.menu.machine();
            return machine instanceof Held held ? held.nooktech$soulTank(which) : null;
        }

        @Override
        public boolean drawable(int tank) {
            int which = this.which(tank);
            return which < 0 ? this.own.drawable(tank) : ((Shown) this.menu).nooktech$soulAmount(which) > 0;
        }

        /** Creosote and experience are poured in to be stirred: what the tank makes is in Nookworks' own tanks. */
        @Override
        public boolean makes(int tank) {
            return this.which(tank) < 0 && this.own.makes(tank);
        }

        @Override
        public boolean takes(ItemStack filled) {
            Fluid fluid = LiquidTab.fluidIn(filled);
            return fluid != null && (holds(CREOSOTE, fluid) || holds(EXPERIENCE, fluid)) || this.own.takes(filled);
        }

        @Override
        public ItemStack draw(int tank, ItemStack empty, boolean simulate) {
            int which = this.which(tank);
            if (which < 0) {
                return this.own.draw(tank, empty, simulate);
            }
            ResourceHandler<FluidResource> handler = this.handler(which);
            ItemStack out = handler == null ? ItemStack.EMPTY : GaugePouring.drawItem(empty, handler, fluid -> holds(which, fluid), simulate);
            return this.changed(out, simulate);
        }

        @Override
        public ItemStack pour(ItemStack filled, boolean simulate) {
            Fluid fluid = LiquidTab.fluidIn(filled);
            for (int which = CREOSOTE; fluid != null && which <= EXPERIENCE; which++) {
                int tank = which;
                ResourceHandler<FluidResource> handler = holds(which, fluid) ? this.handler(which) : null;
                ItemStack out = handler == null ? ItemStack.EMPTY : GaugePouring.pourItem(filled, handler, f -> holds(tank, f), simulate);
                if (!out.isEmpty()) {
                    return this.changed(out, simulate);
                }
            }
            return this.own.pour(filled, simulate);
        }

        @Override
        public boolean pours() {
            return true;
        }

        private ItemStack changed(ItemStack out, boolean simulate) {
            if (!out.isEmpty() && !simulate && this.menu.machine() != null) {
                this.menu.machine().setChanged();
            }
            return out;
        }
    }
}
