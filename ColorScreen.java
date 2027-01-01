package com.example.visuals;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Выбор цвета акцента и фона меню. */
public class ColorScreen extends Screen {
    private static final int W = 220, H = 200;
    private final Screen parent;

    public ColorScreen(Screen parent) {
        super(Component.literal("Цвет меню"));
        this.parent = parent;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    // Квадратики по пять в ряд
    private int swatchX(int i) { return left() + 14 + (i % 5) * 40; }
    private int accentY(int i) { return top() + 30 + (i / 5) * 24; }
    private int backgroundY() { return top() + 92; }

    private int skyY(int i) { return top() + 128 + (i / 5) * 22; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void swatch(GuiGraphics g, int x, int y, int color, boolean selected) {
        if (selected) Ui.round(g, x - 2, y - 2, 36, 22, 7, 0xFFFFFFFF);
        Ui.round(g, x, y, 32, 18, 6, 0xFF000000 | color);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.glass(g, left(), top(), W, H);
        Ui.draw(g, "Цвет акцента", left() + 14, top() + 12, 120, 1, 0xFFFFFFFF);
        int[] colors = Settings.colors();
        for (int i = 0; i < colors.length; i++) {
            swatch(g, swatchX(i), accentY(i), colors[i], i == Settings.colorIndex());
        }
        Ui.draw(g, "Фон меню", left() + 14, top() + 80, 120, 1, 0xFFFFFFFF);
        for (int i = 0; i < Settings.BACKGROUNDS.length; i++) {
            // Квадратик чуть светлее самого фона, чтобы оттенок был виден
            int shown = Settings.BACKGROUNDS[i] + 0x141414;
            swatch(g, swatchX(i), backgroundY(), shown, i == Settings.backgroundIndex());
        }
        Ui.draw(g, "Цвет неба", left() + 14, top() + 116, 120, 1, 0xFFFFFFFF);
        for (int i = 0; i < Settings.SKIES.length; i++) {
            int x = swatchX(i);
            int y = skyY(i);
            if (Settings.Feature.SKY_COLOR.on && i == Settings.skyIndex()) {
                Ui.round(g, x - 2, y - 2, 36, 22, 3, 0xFFFFFFFF);
            }
            g.fillGradient(x, y, x + 32, y + 18, 0xFF000000 | Settings.SKIES[i][0], 0xFF000000 | Settings.SKIES[i][1]);
        }
        boolean over = inside(mouseX, mouseY, left() + 60, top() + H - 24, 100, 18);
        Ui.round(g, left() + 60, top() + H - 24, 100, 18, 6, over ? 0x28FFFFFF : 0x14FFFFFF);
        Ui.draw(g, "Назад", left() + 96, top() + H - 19, 40, 0.9f, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        for (int i = 0; i < Settings.colors().length; i++) {
            if (inside(mouseX, mouseY, swatchX(i), accentY(i), 32, 18)) Settings.setColor(i);
        }
        for (int i = 0; i < Settings.BACKGROUNDS.length; i++) {
            if (inside(mouseX, mouseY, swatchX(i), backgroundY(), 32, 18)) Settings.setBackground(i);
        }
        for (int i = 0; i < Settings.SKIES.length; i++) {
            if (inside(mouseX, mouseY, swatchX(i), skyY(i), 32, 18)) Settings.setSky(i);
        }
        if (inside(mouseX, mouseY, left() + 60, top() + H - 24, 100, 18)) onClose();
        return true;
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
