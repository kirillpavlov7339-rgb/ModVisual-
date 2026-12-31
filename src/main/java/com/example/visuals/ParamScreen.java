package com.example.visuals;

import com.example.visuals.Settings.Param;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Ползунки для числовых настроек. */
public class ParamScreen extends Screen {
    private final Screen parent;
    private int page;

    public ParamScreen(Screen parent) {
        super(Component.literal("Параметры"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int top = height / 2 - 90;
        int i = 0;
        Param[] all = Param.values();
        for (int n = page * 14; n < Math.min(all.length, page * 14 + 14); n++) {
            Param p = all[n];
            int x = width / 2 - 154 + (i % 2) * 158;
            addRenderableWidget(new ParamSlider(x, top + (i / 2) * 22, p));
            i++;
        }
        addRenderableWidget(Button.builder(Component.literal("Сбросить"), b -> {
            for (Param p : Param.values()) p.value = p.def;
            rebuildWidgets();
        }).bounds(width / 2 - 154, top + 158, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Страница " + (page + 1) + "/2"), b -> {
            page = 1 - page;
            rebuildWidgets();
        }).bounds(width / 2 - 50, top + 158, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(width / 2 + 54, top + 158, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 108, 0xFF000000 | Settings.color());
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }

    private static class ParamSlider extends AbstractSliderButton {
        private final Param param;

        ParamSlider(int x, int y, Param param) {
            super(x, y, 150, 20, Component.empty(), (param.value - param.min) / (param.max - param.min));
            this.param = param;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            // Крупные диапазоны показываем целыми числами, мелкие с одним знаком
            String number = String.format(param.max > 10 ? "%.0f" : "%.1f", param.value);
            setMessage(Component.literal(param.title + ": " + number));
        }

        @Override
        protected void applyValue() {
            param.set(param.min + (float) value * (param.max - param.min));
        }
    }
}
