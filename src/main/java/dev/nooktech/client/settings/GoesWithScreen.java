package dev.nooktech.client.settings;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;

/**
 * Asked before a part is switched off whose things other parts' are made of: each thing that could be had no more, with
 * its picture and name, under a line saying so; switch it off anyway, or go back. Nookworks' own of the same kind, in its
 * words. On the title screen items cannot be drawn yet: the names alone.
 */
final class GoesWithScreen extends ListScreen {
    private static final int WIDE = 340;

    private final Screen parent;
    private final List<Thing> lost;
    private final Runnable confirmed;
    private final List<FormattedCharSequence> said = new ArrayList<>();
    private int left;
    private int high;

    private record Thing(String id, Component name) {}

    GoesWithScreen(Screen parent, List<Item> lost, Runnable confirmed) {
        super(Component.translatable("nookworks.world_features.loss.title"));
        this.parent = parent;
        this.lost = lost.stream().map(item -> new Thing(BuiltInRegistries.ITEM.getKey(item).toString(), Component.translatable(item.getDescriptionId())))
                .sorted(Comparator.comparing(thing -> thing.name().getString())).toList();
        this.confirmed = confirmed;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.lines.clear();
        this.said.clear();
        int wide = Math.min(this.width - 2 * PAD, WIDE);
        this.high = this.height - SettingsLook.TOP - PAD;
        this.left = (this.width - wide) / 2;
        this.said.addAll(SettingsLook.wrap(this.font, Component.translatable("nookworks.world_features.loss.message", this.lost.size()), wide - 20));
        int foot = SettingsLook.TOP + this.high - 6 - 16;
        this.frame(this.left, wide, Math.min(SettingsLook.TOP + 13 + 10 * this.said.size(), foot - 4 - 40), foot - 4, 0);
        int w = this.halfW();
        for (int i = 0; i < this.lost.size(); i++) {
            Thing thing = this.lost.get(i);
            this.lines.add(new Line(null, thing.name(), thing.id(), false, null, null, this.listX + i % 2 * (w + 8), w, i / 2 * ROW, ROW));
        }
        this.linesDone();
        int half = (wide - 12 - 4) / 2;
        this.addRenderableWidget(new SettingsLook.Key(this.left + 6, foot, half, 16, Component.translatable("nookworks.world_features.loss.confirm"), this.confirmed));
        this.addRenderableWidget(new SettingsLook.Key(this.left + 6 + half + 4, foot, half, 16, Component.translatable("nookworks.world_features.loss.back"),
                this::onClose));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        SettingsLook.wall(g, this.font, this.width, this.height, this.title, 8, -1);
        SettingsLook.panel(g, this.left, SettingsLook.TOP, this.rightW, this.high, false);
        this.bays(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        for (int i = 0; i < this.said.size(); i++) {
            g.text(this.font, this.said.get(i), this.left + 10, SettingsLook.TOP + 9 + 10 * i, SettingsLook.TEXT, false);
        }
        this.drawList(g, mouseX, mouseY, a);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
