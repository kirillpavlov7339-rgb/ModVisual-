package com.example.visuals;

import com.example.visuals.Settings.Param;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Свои плоские ползунки вместо стандартных виджетов игры. */
public class ParamScreen extends Screen {
    private static final int W = 320, H = 224, PER_PAGE = 14;
    private final Screen parent;
    private int page;
    private Param dragged;

    public ParamScreen(Screen parent) {
        super(Component.literal("Параметры"));
        this.parent = parent;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int cellX(int n) { return left() + 10 + (n % 2) * 154; }
    private int cellY(int n) { return top() + 28 + (n / 2) * 23; }
    private int buttonX(int i) { return left() + 10 + i * 102; }
    private int buttonY() { return top() + H - 28; }
    private int pages() { return (Param.values().length + PER_PAGE - 1) / PER_PAGE; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int accent = 0xFF000000 | Settings.color();
        Ui.glass(g, left(), top(), W, H);
        Ui.draw(g, "Параметры", left() + 12, top() + 10, 150, 1.2f, 0xFFFFFFFF);

        Param[] all = Param.values();
        for (int n = 0; n < PER_PAGE && page * PER_PAGE + n < all.length; n++) {
            Param p = all[page * PER_PAGE + n];
            int x = cellX(n);
            int y = cellY(n);
            String number = String.format(p.max > 10 ? "%.0f" : "%.1f", p.value);
            Ui.draw(g, p.title, x, y + 2, 112, 0.85f, 0xFFA1A1AA);
            Ui.draw(g, number, x + 120, y + 2, 26, 0.85f, 0xFFFFFFFF);
            int fill = (int) (146 * (p.value - p.min) / (p.max - p.min));
            Ui.round(g, x, y + 14, 146, 4, 2, 0xFF2E2E36);
            if (fill >= 4) Ui.round(g, x, y + 14, fill, 4, 2, accent);
            Ui.round(g, x + Math.min(138, Math.max(0, fill - 4)), y + 12, 8, 8, 4, 0xFFFFFFFF);
        }

        String[] labels = {"Сбросить", "Страница " + (page + 1) + "/" + pages(), "Назад"};
        for (int i = 0; i < 3; i++) {
            boolean over = inside(mouseX, mouseY, buttonX(i), buttonY(), 96, 18);
            Ui.round(g, buttonX(i), buttonY(), 96, 18, 6, over ? 0xFF2E2E36 : 0xFF1E1E23);
            Ui.draw(g, labels[i], buttonX(i) + 10, buttonY() + 5, 78, 0.9f, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        for (int n = 0; n < PER_PAGE && page * PER_PAGE + n < Param.values().length; n++) {
            if (inside(mouseX, mouseY, cellX(n), cellY(n) + 9, 146, 14)) {
                dragged = Param.values()[page * PER_PAGE + n];
                drag(mouseX, n);
                return true;
            }
        }
        if (inside(mouseX, mouseY, buttonX(0), buttonY(), 96, 18)) {
            for (Param p : Param.values()) p.value = p.def;
        } else if (inside(mouseX, mouseY, buttonX(1), buttonY(), 96, 18)) {
            page = (page + 1) % pages();
        } else if (inside(mouseX, mouseY, buttonX(2), buttonY(), 96, 18)) {
            onClose();
        }
        return true;
    }

    private void drag(double mouseX, int n) {
        float part = (float) ((mouseX - cellX(n)) / 146);
        dragged.set(dragged.min + part * (dragged.max - dragged.min));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragged == null) return false;
        drag(mouseX, dragged.ordinal() % PER_PAGE);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragged = null;
        return true;
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
