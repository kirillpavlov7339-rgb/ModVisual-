package com.example.visuals;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Меню с переключателями, открывается правым Shift. */
public class MenuScreen extends Screen {
    public MenuScreen() { super(Component.literal("Visuals")); }

    @Override
    protected void init() {
        int y = height / 2 - 70;
        int i = 0;
        for (Settings.Feature f : Settings.Feature.values()) {
            int x = width / 2 - 154 + (i % 2) * 158;
            addRenderableWidget(Button.builder(label(f), button -> {
                f.on = !f.on;
                button.setMessage(label(f));
            }).bounds(x, y + (i / 2) * 24, 150, 20).build());
            i++;
        }
        addRenderableWidget(Button.builder(Component.literal("Сменить цвет"), b -> Settings.nextColor())
                .bounds(width / 2 - 75, y + 104, 150, 20).build());
    }

    private static Component label(Settings.Feature f) {
        return Component.literal(f.title + ": " + (f.on ? "ВКЛ" : "ВЫКЛ"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, "VISUALS", width / 2, height / 2 - 90, 0xFF000000 | Settings.color());
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
