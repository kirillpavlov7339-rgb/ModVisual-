package com.example.visuals;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Что включено и какой цвет. Сохраняется в config/visuals.properties. */
public class Settings {
    public enum Feature {
        HUD("Инфо-панель"),
        TARGET("Панель цели"),
        KEYS("Клавиши WASD"),
        CROSSHAIR("Свой прицел"),
        PARTICLES("Частицы удара"),
        CIRCLES("Круги прыжка"),
        TRAIL("Шлейф"),
        HAT("Конусная шляпа");

        public final String title;
        public boolean on = true;

        Feature(String title) { this.title = title; }
    }

    private static final int[] COLORS = {0x55FFFF, 0xFF55FF, 0x55FF55, 0xFFAA00, 0xFF5555, 0xFFFFFF};
    private static int colorIndex = 0;

    public static int color() { return COLORS[colorIndex]; }

    public static void nextColor() { colorIndex = (colorIndex + 1) % COLORS.length; }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("visuals.properties"); }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(file())) {
            p.load(in);
            for (Feature f : Feature.values()) {
                f.on = Boolean.parseBoolean(p.getProperty(f.name(), "true"));
            }
            colorIndex = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (IOException | NumberFormatException e) {
            System.err.println("[visuals] Не удалось прочитать настройки: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Feature f : Feature.values()) p.setProperty(f.name(), Boolean.toString(f.on));
        p.setProperty("color", Integer.toString(colorIndex));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "Visuals");
        } catch (IOException e) {
            System.err.println("[visuals] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}
