package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Tab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Плашка с названием и список включённых эффектов. */
public class Overlay {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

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
            List<String> parts = new ArrayList<>();
            parts.add("Visuals");
            parts.add(mc.fpsString.split(" ")[0] + " fps");
            // TPS клиент знает точно только в одиночной игре
            var server = mc.getSingleplayerServer();
            if (server != null) {
                float tps = Math.min(20, 1000 / Math.max(1, server.getAverageTickTime()));
                parts.add(String.format("%.1f tps", tps));
            } else if (mc.getConnection() != null) {
                var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
                if (info != null) parts.add(info.getLatency() + " ms");
            }
            parts.add(LocalTime.now().format(TIME));

            int total = 8;
            for (String part : parts) total += (int) (mc.font.width(Ui.text(part)) * 0.9f) + 12;
            int x = (width - total) / 2;
            Ui.glass(g, x, 3, total, 16);
            int cursor = x + 10;
            for (int i = 0; i < parts.size(); i++) {
                int w = (int) (mc.font.width(Ui.text(parts.get(i))) * 0.9f) + 1;
                Ui.draw(g, parts.get(i), cursor, 7, w + 2, 0.9f, i == 0 ? accent : 0xFFFFFFFF);
                cursor += w + 11;
            }
        }

        if (Feature.ACTIVE_LIST.on) {
            // Ниже значков зелий; что не поместилось, считаем в «ещё»
            int y = mc.player.getActiveEffects().isEmpty() ? 4 : 56;
            int hidden = 0;
            for (Feature f : Feature.values()) {
                if (!f.on || f.tab == Tab.SCREEN || f.tab == Tab.AIM || f.tab == Tab.MENU) continue;
                if (y > height - 110) {
                    hidden++;
                    continue;
                }
                int w = (int) (mc.font.width(Ui.text(f.title)) * 0.75f) + 10;
                Ui.round(g, width - w - 4, y, w, 11, 3, 0xE0121215);
                g.fill(width - 6, y + 2, width - 4, y + 9, accent);
                Ui.draw(g, f.title, width - w, y + 3, w, 0.75f, 0xFFFFFFFF);
                y += 12;
            }
            if (hidden > 0) {
                String more = "+" + hidden + " ещё";
                int w = (int) (mc.font.width(Ui.text(more)) * 0.75f) + 10;
                Ui.round(g, width - w - 4, y, w, 11, 3, 0xE0121215);
                Ui.draw(g, more, width - w, y + 3, w, 0.75f, 0xFFFFFFFF);
            }
        }
    }
}
