package com.example.visuals;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Что включено и какой цвет. Сохраняется в config/visuals.properties. */
public class Settings {
    public enum Tab {
        SCREEN("Экран"), PLAYER("Игрок"), COMBAT("Бой"), WORLD("Мир"), SKY("Небо"), CAMERA("Камера"), MENU("Меню");

        public final String title;

        Tab(String title) { this.title = title; }
    }

    public enum Feature {
        HUD(Tab.SCREEN, "Инфо-панель"),
        TARGET(Tab.SCREEN, "Панель цели"),
        KEYS(Tab.SCREEN, "Клавиши WASD"),
        CROSSHAIR(Tab.SCREEN, "Свой прицел"),
        VIGNETTE(Tab.SCREEN, "Виньетка урона"),
        FROST(Tab.SCREEN, "Иней при замерзании"),
        HEAT(Tab.SCREEN, "Тёплая дымка"),
        WATERMARK(Tab.SCREEN, "Плашка сверху"),
        ACTIVE_LIST(Tab.SCREEN, "Список функций"),
        HUD_SWAY(Tab.SCREEN, "Инерция HUD"),
        PARTICLES(Tab.COMBAT, "Частицы удара"),
        SWING(Tab.COMBAT, "След меча"),
        CRIT(Tab.COMBAT, "Вспышка крита"),
        EMBERS(Tab.COMBAT, "Угольки с горящих"),
        HAND_GLOW(Tab.PLAYER, "Свечение от предмета"),
        SMOKE(Tab.WORLD, "Дым костра с ветром"),
        RIPPLE(Tab.WORLD, "Рябь на воде"),
        GLASS_LIGHT(Tab.WORLD, "Блики витражей"),
        AURORA(Tab.SKY, "Полярное сияние"),
        AURORA_COLD(Tab.SKY, "Только в холодных биомах", false),
        AURORA_ALWAYS(Tab.SKY, "Всегда, даже днём", false),
        CIRCLES(Tab.PLAYER, "Круги прыжка"),
        TRAIL(Tab.PLAYER, "Шлейф"),
        HAT(Tab.PLAYER, "Конусная шляпа"),
        FOOTPRINTS(Tab.PLAYER, "Следы"),
        BUFFS(Tab.PLAYER, "Кольцо эффектов"),
        LEAVES(Tab.WORLD, "Падающие листья"),
        STEAM(Tab.WORLD, "Пар в дождь"),
        DUST(Tab.WORLD, "Пыль в пещерах"),
        SPLASH(Tab.WORLD, "Брызги от предметов"),
        CRAFT(Tab.WORLD, "Предметы на верстаке"),
        TILT(Tab.CAMERA, "Наклон камеры"),
        SHAKE(Tab.CAMERA, "Тряска от взрывов"),
        ZOOM(Tab.CAMERA, "Зум (V)"),
        SLOTS(Tab.MENU, "Подсветка слотов"),
        BLUR(Tab.MENU, "Размытие фона"),
        FONT(Tab.MENU, "HD-шрифт"),
        SOUNDS(Tab.MENU, "Звук наведения"),
        RAINBOW(Tab.MENU, "Радужный цвет", false),
        ADAPTIVE(Tab.MENU, "Цвет по миру", false);

        public final Tab tab;
        public final String title;
        public final boolean def;
        public boolean on;

        Feature(Tab tab, String title) { this(tab, title, true); }

        Feature(Tab tab, String title, boolean def) {
            this.tab = tab;
            this.title = title;
            this.def = def;
            this.on = def;
        }
    }

    private static final int[] COLORS = {0x3B9CFF, 0x55FFFF, 0xFF55FF, 0x55FF55, 0xFFAA00, 0xFF5555, 0xFFFFFF};
    private static int colorIndex = 0;

    /** Числовые настройки: название, минимум, максимум, значение по умолчанию. */
    public enum Param {
        TILT_ANGLE("Наклон камеры", 0.5f, 6, 2),
        SHAKE_POWER("Сила тряски", 0.5f, 6, 3),
        ZOOM_LEVEL("Кратность зума", 1.5f, 8, 3.5f),
        WORLD_DENSITY("Листья и пар, %", 25, 200, 100),
        VIGNETTE_HEALTH("Виньетка от HP, %", 10, 80, 35),
        VIGNETTE_ALPHA("Яркость виньетки", 40, 220, 130),
        CIRCLE_SIZE("Размер кругов", 0.5f, 3, 1.2f),
        TRAIL_LENGTH("Длина шлейфа", 10, 80, 30),
        HAT_SIZE("Размер шляпы", 0.3f, 1.2f, 0.6f),
        CROSSHAIR_SIZE("Длина прицела", 2, 10, 4),
        ZOOM_SPEED("Скорость зума", 0.1f, 0.8f, 0.3f),
        FOOTPRINT_LIFE("Следы, секунд", 3, 40, 12),
        ANIM_TIME("Анимация меню, мс", 100, 400, 200),
        HUD_ALPHA("Плотность панелей", 40, 230, 144),
        AURORA_HEIGHT("Высота сияния", 25, 80, 45),
        AURORA_BRIGHT("Яркость сияния", 30, 220, 120),
        AURORA_SPEED("Скорость сияния", 0.2f, 3, 1),
        AURORA_BANDS("Число лент", 1, 5, 3),
        AURORA_PALETTE("Палитра сияния", 1, 3, 1);

        public final String title;
        public final float min, max, def;
        public float value;

        Param(String title, float min, float max, float def) {
            this.title = title;
            this.min = min;
            this.max = max;
            this.def = def;
            this.value = def;
        }

        public void set(float v) { value = Math.max(min, Math.min(max, v)); }
    }

    public static int color() {
        if (Feature.RAINBOW.on) {
            float hue = (System.currentTimeMillis() % 6000) / 6000f;
            return java.awt.Color.HSBtoRGB(hue, 0.65f, 1) & 0xFFFFFF;
        }
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (Feature.ADAPTIVE.on && level != null) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            if (player != null) {
                float temperature = level.getBiome(player.blockPosition()).value().getBaseTemperature();
                if (temperature < 0.3f) return 0x99DDFF;  // холодный биом
                if (temperature >= 1.5f) return 0xFFB050; // жаркий биом
            }
            long time = level.getDayTime() % 24000;
            if (time >= 13500 && time < 22500) return 0x6688FF; // ночь
            if (time >= 11500 || time < 1000) return 0xFFAA33;  // закат и рассвет
            return 0x55FFCC;                                    // день
        }
        return COLORS[colorIndex];
    }

    /** Цвет фона панелей с выбранной прозрачностью. */
    public static int panel() { return (int) Param.HUD_ALPHA.value << 24; }

    public static void nextColor() { colorIndex = (colorIndex + 1) % COLORS.length; }

    private static Path file() { return FMLPaths.CONFIGDIR.get().resolve("visuals.properties"); }

    public static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (var in = Files.newInputStream(file())) {
            p.load(in);
            for (Feature f : Feature.values()) {
                f.on = Boolean.parseBoolean(p.getProperty(f.name(), Boolean.toString(f.def)));
            }
            for (Param param : Param.values()) {
                param.set(Float.parseFloat(p.getProperty(param.name(), Float.toString(param.def))));
            }
            colorIndex = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (IOException | NumberFormatException e) {
            System.err.println("[visuals] Не удалось прочитать настройки: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Feature f : Feature.values()) p.setProperty(f.name(), Boolean.toString(f.on));
        for (Param param : Param.values()) p.setProperty(param.name(), Float.toString(param.value));
        p.setProperty("color", Integer.toString(colorIndex));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "Visuals");
        } catch (IOException e) {
            System.err.println("[visuals] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}
