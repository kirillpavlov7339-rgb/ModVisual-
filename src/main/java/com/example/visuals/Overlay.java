package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Tab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Плашка с названием и список включённых эффектов. */
public class Overlay {
    public static void init() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(
                (RegisterGuiOverlaysEvent e) -> e.registerAboveAll("overlay",
                        (gui, g, partialTick, width, height) -> draw(g, width, height)));
    }

    private static void draw(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug
                || mc.screen instanceof MenuScreen) return;
        int accent = 0xFF000000 | Settings.color();

        if (Feature.WATERMARK.on) {
            int x = width / 2 - 55;
            Ui.glass(g, x, 3, 110, 16);
            Ui.draw(g, "Visuals", x + 9, 7, 50, 0.95f, accent);
            Ui.draw(g, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
                    x + 74, 7, 30, 0.95f, 0xFFFFFFFF);
        }

        if (Feature.ACTIVE_LIST.on) {
            int y = 4;
            for (Feature f : Feature.values()) {
                if (!f.on || f.tab == Tab.SCREEN || f.tab == Tab.MENU) continue;
                if (y > height - 40) break;
                int w = (int) (mc.font.width(Ui.text(f.title)) * 0.75f) + 10;
                Ui.round(g, width - w - 4, y, w, 11, 3, 0xA0152A52);
                g.fill(width - 6, y + 2, width - 4, y + 9, accent);
                Ui.draw(g, f.title, width - w, y + 3, w, 0.75f, 0xFFFFFFFF);
                y += 12;
            }
        }
    }
}
