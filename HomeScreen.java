package com.example.visuals;

import com.example.visuals.Settings.Feature;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.common.MinecraftForge;

/** Свой стартовый экран: звёздный фон и плоские кнопки. */
public class HomeScreen extends Screen {
    private static final String[] BUTTONS = {
            "Одиночная игра", "Сетевая игра", "Моды", "Настройки", "Выйти из игры", "Отключить это меню"};

    public HomeScreen() { super(Component.literal("Visuals")); }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (Feature.HOME.on && e.getNewScreen() instanceof TitleScreen) {
                e.setNewScreen(new HomeScreen());
            }
        });
    }

    private int buttonY(int i) { return height / 2 - 40 + i * 23; }

    private boolean over(double mx, double my, int i) {
        return mx >= width / 2 - 80 && mx < width / 2 + 80 && my >= buttonY(i) && my < buttonY(i) + 20;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xFF0B0B14, 0xFF1D1533);
        // Звёзды медленно плывут вверх
        double time = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < 90; i++) {
            int x = Math.floorMod(i * 7919, Math.max(1, width));
            int y = Math.floorMod((int) (i * 3571 - time * (4 + i % 7)), Math.max(1, height));
            int alpha = 60 + (int) (60 * (1 + Math.sin(time * 2 + i)));
            g.fill(x, y, x + 1, y + 1, (alpha << 24) | 0xFFFFFF);
        }

        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f - 80, 0);
        g.pose().scale(3, 3, 1);
        g.drawCenteredString(font, Ui.text("VISUALS"), 0, 0, 0xFF000000 | Settings.color());
        g.pose().popPose();

        for (int i = 0; i < BUTTONS.length; i++) {
            boolean hovered = over(mouseX, mouseY, i);
            Ui.round(g, width / 2 - 80, buttonY(i), 160, 20, 7, hovered ? 0x35FFFFFF : 0x16FFFFFF);
            if (hovered) g.fill(width / 2 - 80, buttonY(i) + 5, width / 2 - 78, buttonY(i) + 15,
                    0xFF000000 | Settings.color());
            g.drawCenteredString(font, Ui.text(BUTTONS[i]), width / 2, buttonY(i) + 6, 0xFFFFFFFF);
        }
        g.drawString(font, "Copyright Mojang AB. Do not distribute!",
                4, height - 10, 0x80FFFFFF, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        for (int i = 0; i < BUTTONS.length; i++) {
            if (!over(mouseX, mouseY, i)) continue;
            switch (i) {
                case 0 -> minecraft.setScreen(new SelectWorldScreen(this));
                case 1 -> minecraft.setScreen(minecraft.options.skipMultiplayerWarning
                        ? new JoinMultiplayerScreen(this) : new SafetyScreen(this));
                case 2 -> minecraft.setScreen(new ModListScreen(this));
                case 3 -> minecraft.setScreen(new OptionsScreen(this, minecraft.options));
                case 4 -> minecraft.stop();
                default -> {
                    Feature.HOME.on = false;
                    Settings.save();
                    minecraft.setScreen(new TitleScreen());
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}
