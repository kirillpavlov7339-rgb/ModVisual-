package com.example.visuals;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Что включено и какой цвет. Сохраняется в config/visuals.properties. */
public class Settings {
    public enum Tab {
        SCREEN("Экран"), AIM("Прицелы"), PLAYER("Игрок"), COMBAT("Бой"), WORLD("Мир"), SKY("Небо"), CAMERA("Камера"), MENU("Меню"), FPS("FPS");

        public final String title;

        Tab(String title) { this.title = title; }
    }

    public enum Feature {
        BOOST(Tab.FPS, "Оптимизация", false),
        TARGET(Tab.SCREEN, "Панель цели"),
        KEYS(Tab.SCREEN, "Клавиши WASD"),
        CROSSHAIR(Tab.AIM, "Свой прицел"),
        VIGNETTE(Tab.SCREEN, "Виньетка урона"),
        FROST(Tab.SCREEN, "Иней при замерзании"),
        HEAT(Tab.SCREEN, "Тёплая дымка"),
        WATERMARK(Tab.SCREEN, "Панель FPS и пинга"),
        ACTIVE_LIST(Tab.SCREEN, "Список функций"),
        HUD_SWAY(Tab.SCREEN, "Инерция HUD"),
        HOTBAR(Tab.SCREEN, "Свой хотбар"),
        SPIRITS(Tab.PLAYER, "Души за игроком"),
        HOME(Tab.MENU, "Своё главное меню"),
        PARTICLES(Tab.COMBAT, "Частицы удара"),
        SWING(Tab.COMBAT, "След меча"),
        CRIT(Tab.COMBAT, "Вспышка крита"),
        EMBERS(Tab.COMBAT, "Угольки с горящих"),
        HAND_GLOW(Tab.PLAYER, "Свечение от предмета"),
        SMOKE(Tab.WORLD, "Дым костра с ветром"),
        RIPPLE(Tab.WORLD, "Рябь на воде"),
        GLASS_LIGHT(Tab.WORLD, "Блики витражей"),
        SKY_COLOR(Tab.SKY, "Свой цвет неба", false),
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
        BLUR(Tab.MENU, "Размытие фона", false),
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

    private static final int[] COLORS = {0x8B7CFF, 0x3B9CFF, 0x55FFFF, 0xFF55FF, 0x55FF55, 0xFFAA00, 0xFF5555, 0xB0B0B8, 0xFF7AB6, 0x2DD4BF};
    // Фон меню: графит, синий, фиолетовый, зелёный, бордовый
    public static final int[] BACKGROUNDS = {0x121215, 0x10203F, 0x21163A, 0x0E2620, 0x2E1218};
    private static int backgroundIndex = 0;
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
        AURORA_PALETTE("Палитра сияния", 1, 3, 1),
        MENU_SCALE("Размер меню, %", 45, 100, 65),
        SKY_STRENGTH("Цвет неба, сила %", 20, 95, 75);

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

    public static final String[] CROSSHAIRS = {
            "Крест", "Точка", "Круг", "Крест + точка", "Т-образный", "Косой", "Уголок", "Круг + точка"};
    /** Выбранный вид прицела, номер в CROSSHAIRS. */
    public static int crosshair = 0;

    public static float menuX, menuY;

    // Небо: цвет в зените и у горизонта
    public static final int[][] SKIES = {
            {0x3A1C71, 0xFFAF7B}, {0x6A4C93, 0xFFB7D5}, {0x050818, 0x3B1E6D}, {0x1FA2A6, 0xC8FFE0}, {0x0B5ED7, 0x9BE7FF},
            {0x25040A, 0xD7263D}, {0x0F2027, 0x2C7A5B}, {0x2B1055, 0xFF5FA2}, {0x41295A, 0xFF8008}, {0x1B1B2F, 0x8A8FA8}};
    private static int skyIndex = 0;

    public static int skyIndex() { return skyIndex; }

    public static void setSky(int index) {
        skyIndex = index;
        Feature.SKY_COLOR.on = true;
    }

    private static int cachedColor;
    private static long cachedAt;

    // Цвет запрашивается тысячи раз за кадр, поэтому пересчитываем раз в 50 мс
    public static int color() {
        long now = System.currentTimeMillis();
        if (now - cachedAt >= 50) {
            cachedAt = now;
            cachedColor = computeColor();
        }
        return cachedColor;
    }

    private static int computeColor() {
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

    public static int[] colors() { return COLORS; }

    public static int colorIndex() { return colorIndex; }

    public static int backgroundIndex() { return backgroundIndex; }

    public static void setColor(int index) {
        colorIndex = index;
        // Иначе радуга или цвет по миру перекрыли бы выбор
        Feature.RAINBOW.on = false;
        Feature.ADAPTIVE.on = false;
        cachedAt = 0;
    }

    public static void setBackground(int index) { backgroundIndex = index; }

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
            backgroundIndex = Math.floorMod(Integer.parseInt(p.getProperty("background", "0")), BACKGROUNDS.length);
            skyIndex = Math.floorMod(Integer.parseInt(p.getProperty("sky", "0")), SKIES.length);
            menuX = Float.parseFloat(p.getProperty("menuX", "0"));
            menuY = Float.parseFloat(p.getProperty("menuY", "0"));
            crosshair = Math.floorMod(Integer.parseInt(p.getProperty("crosshair", "0")), CROSSHAIRS.length);
            colorIndex = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (IOException | NumberFormatException e) {
            System.err.println("[visuals] Не удалось прочитать настройки: " + e.getMessage());
        }
    }

    public static void save() {
        Properties p = new Properties();
        for (Feature f : Feature.values()) p.setProperty(f.name(), Boolean.toString(f.on));
        for (Param param : Param.values()) p.setProperty(param.name(), Float.toString(param.value));
        p.setProperty("background", Integer.toString(backgroundIndex));
        p.setProperty("sky", Integer.toString(skyIndex));
        p.setProperty("menuX", Float.toString(menuX));
        p.setProperty("menuY", Float.toString(menuY));
        p.setProperty("crosshair", Integer.toString(crosshair));
        p.setProperty("color", Integer.toString(colorIndex));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "Visuals");
        } catch (IOException e) {
            System.err.println("[visuals] Не удалось сохранить настройки: " + e.getMessage());
        }
    }
}
