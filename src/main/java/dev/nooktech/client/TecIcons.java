package dev.nooktech.client;

import dev.nooktech.NookTech;
import dev.nooktech.machine.TankKind;
import dev.nookworks.client.gui.MachineStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * How the add-on's tank gauges look, by what the tank holds (never by where it sits on a screen): the icon over each and
 * the liquid's colour - Nookworks' own for water, liquid experience, vegetable oil and methanol, so one liquid looks the
 * same in both mods' screens (the Dye Works' methanol as Nookworks' Vacuum Distiller's and Stirring Tank's); the coal tar,
 * creosote oil and benzene under icons of their own (tools/textures/gen_tec_gui.py: a glossy black drop drawn out into a
 * neck, a dark olive-brown one, a clear pale straw one), in their own colours, so the Tar Still's three tanks are told
 * apart at a glance; and lava, which no Nookworks screen holds, as a glowing orange drop.
 */
public final class TecIcons {
    /** The add-on's gauge icons, laid out as Nookworks' are: 8x8 each, lit on the top row, dimmed under it. */
    private static final Identifier ICONS = NookTech.id("textures/gui/tec_icons.png");
    private static final int SHEET_W = 32;
    private static final int SHEET_H = 16;
    // coal tar nearly black with a brown cast; creosote oil the dark olive-brown its pool, bucket and bottle show;
    // benzene the pale straw of crude benzol, greyed so it reads as a clear liquid on the dark gauge, not as milk
    private static final int TAR = 0xFF2A241E;
    private static final int TAR_LIT = 0xFF4A4036;
    private static final int CREOSOTE = 0xFF403816;
    private static final int CREOSOTE_LIT = 0xFF7A6C30;
    private static final int BENZENE = 0xFFA6A27E;
    private static final int BENZENE_LIT = 0xFFD8D5B6;
    // lava: the game's own orange, its lit edge the yellow of its bright veins
    private static final int LAVA = 0xFFD4610C;
    private static final int LAVA_LIT = 0xFFF9B030;

    public static void tank(GuiGraphicsExtractor g, TankKind kind, int x, int y, boolean dim) {
        switch (kind) {
            case WATER -> MachineStyle.icon(g, MachineStyle.Icon.WATER, x, y, dim);
            case COAL_TAR -> own(g, 0, x, y, dim);
            case CREOSOTE_OIL -> own(g, 1, x, y, dim);
            case BENZENE -> own(g, 2, x, y, dim);
            case LAVA -> own(g, 3, x, y, dim);
            case METHANOL -> MachineStyle.icon(g, MachineStyle.Icon.METHANOL, x, y, dim);
            case EXPERIENCE -> MachineStyle.icon(g, MachineStyle.Icon.EXPERIENCE, x, y, dim);
            case VEGETABLE_OIL -> MachineStyle.icon(g, MachineStyle.Icon.VEGETABLE_OIL, x, y, dim);
        }
    }

    private static void own(GuiGraphicsExtractor g, int icon, int x, int y, boolean dim) {
        g.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, icon * 8, dim ? 8 : 0, 8, 8, SHEET_W, SHEET_H);
    }

    /** The liquid's colour in its gauge. */
    public static int colour(TankKind kind) {
        return switch (kind) {
            case WATER -> MachineStyle.WATER;
            case COAL_TAR -> TAR;
            case CREOSOTE_OIL -> CREOSOTE;
            case BENZENE -> BENZENE;
            case LAVA -> LAVA;
            case METHANOL -> MachineStyle.METHANOL;
            case EXPERIENCE -> MachineStyle.EXPERIENCE;
            case VEGETABLE_OIL -> MachineStyle.OIL;
        };
    }

    /** Its lit edge. */
    public static int lit(TankKind kind) {
        return switch (kind) {
            case WATER -> MachineStyle.WATER_LIT;
            case COAL_TAR -> TAR_LIT;
            case CREOSOTE_OIL -> CREOSOTE_LIT;
            case BENZENE -> BENZENE_LIT;
            case LAVA -> LAVA_LIT;
            case METHANOL -> MachineStyle.METHANOL_LIT;
            case EXPERIENCE -> MachineStyle.EXPERIENCE_LIT;
            case VEGETABLE_OIL -> MachineStyle.OIL_LIT;
        };
    }

    private TecIcons() {}
}
