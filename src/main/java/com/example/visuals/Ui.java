package com.example.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/** Общие элементы оформления: скруглённые панели и текст. */
public class Ui {
    public static Component text(String s) {
        var c = Component.literal(s);
        return Settings.Feature.FONT.on
                ? c.withStyle(Style.EMPTY.withFont(new ResourceLocation("visuals", "hd")))
                : c;
    }

    /** Прямоугольник со скруглёнными углами, рисуется без наложения слоёв. */
    public static void round(GuiGraphics g, int x, int y, int w, int h, int radius, int color) {
        for (int i = 0; i < radius; i++) {
            double dy = radius - i - 0.5;
            int inset = (int) Math.round(radius - Math.sqrt(radius * radius - dy * dy));
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        g.fill(x, y + radius, x + w, y + h - radius, color);
    }

    /** «Стеклянная» панель: тёмно-синяя заливка и светлый блик сверху. */
    public static void glass(GuiGraphics g, int x, int y, int w, int h) {
        round(g, x, y, w, h, 7, 0xB4152A52);
        g.fill(x + 7, y, x + w - 7, y + 1, 0x80A8CCFF);
    }

    /** Текст, который уменьшается, если не помещается в ширину. */
    public static void draw(GuiGraphics g, String s, int x, int y, int maxWidth, float size, int color) {
        Font font = Minecraft.getInstance().font;
        Component c = text(s);
        float scale = Math.min(size, maxWidth / (float) Math.max(1, font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, c, 0, 0, color, false);
        g.pose().popPose();
    }
}
