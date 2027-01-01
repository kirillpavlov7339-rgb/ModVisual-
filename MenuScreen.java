package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.example.visuals.Settings.Tab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Меню: категории слева, карточки функций справа. */
public class MenuScreen extends Screen {
    private static final int CARD_HEIGHT = 46;
    private static Tab tab = Tab.SCREEN;
    private static boolean onlyEnabled;

    private EditBox search;
    private String query = "";
    private long openedAt;
    private float scroll, shownScroll, marker = -1;
    private Object hovered;
    // Меню рисуется в своих координатах 400x236, затем масштабируется и сдвигается
    private static final int left = 0, top = 0, panelWidth = 400, panelHeight = 236;
    private float scale = 1, originX, originY;
    private boolean dragging;
    // Положение каждого переключателя: 0 выключен, 1 включён
    private final java.util.Map<Feature, Float> toggles = new java.util.EnumMap<>(Feature.class);
    private long lastFrame;
    private float step;

    public MenuScreen() { super(Component.literal("Visuals")); }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        place();

        search = new EditBox(font, left + panelWidth - 138, top + 10, 126, 12, Component.literal("Поиск"));
        search.setBordered(false);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            scroll = 0;
        });
        addRenderableWidget(search);
    }

    @Override
    public void tick() { search.tick(); }

    // Масштаб и положение с учётом перетаскивания; шапка не уходит за экран
    private void place() {
        scale = Math.min(Param.MENU_SCALE.value / 100,
                Math.min((width - 8f) / panelWidth, (height - 8f) / panelHeight));
        float centerX = (width - panelWidth * scale) / 2;
        float centerY = (height - panelHeight * scale) / 2;
        originX = Math.max(0, Math.min(width - panelWidth * scale, centerX + Settings.menuX));
        originY = Math.max(0, Math.min(height - 30 * scale, centerY + Settings.menuY));
        Settings.menuX = originX - centerX;
        Settings.menuY = originY - centerY;
    }

    private double localX(double x) { return (x - originX) / scale; }

    private double localY(double y) { return (y - originY) / scale; }

    private List<Feature> visible() {
        List<Feature> list = new ArrayList<>();
        String q = query.toLowerCase();
        for (Feature f : Feature.values()) {
            boolean match = q.isEmpty() ? f.tab == tab : f.title.toLowerCase().contains(q);
            if (match && (!onlyEnabled || f.on)) list.add(f);
        }
        return list;
    }

    // ---------- Геометрия ----------

    private int gridX() { return left + 92; }
    private int gridY() { return top + 56; }
    private int gridWidth() { return panelWidth - 98; }
    private int gridHeight() { return panelHeight - 62; }
    private int cardWidth() { return (gridWidth() - 6) / 2; }
    private int tabY(int i) { return top + 40 + i * 17; }
    private int bottomY() { return top + panelHeight - 40; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- Отрисовка ----------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = Math.min(1, (System.currentTimeMillis() - openedAt) / Param.ANIM_TIME.value);
        float eased = 1 - (1 - t) * (1 - t) * (1 - t);
        int slide = (int) ((1 - eased) * 30);
        int accent = 0xFF000000 | Settings.color();
        Object nowHovered = null;
        long now = System.currentTimeMillis();
        step = lastFrame == 0 ? 0 : (now - lastFrame) / Param.ANIM_TIME.value;
        lastFrame = now;

        place();
        g.pose().pushPose();
        g.pose().translate(originX, originY + slide, 0);
        g.pose().scale(scale, scale, 1);
        mouseX = (int) localX(mouseX);
        int my = (int) localY(mouseY - slide);

        // Шапка
        Ui.glass(g, left, top, panelWidth, 30);
        Ui.round(g, left + 8, top + 6, 18, 18, 5, accent);
        Ui.draw(g, "V", left + 14, top + 11, 10, 1, 0xFFFFFFFF);
        Ui.draw(g, "Visuals", left + 32, top + 11, 80, 1.1f, 0xFFFFFFFF);
        Ui.round(g, left + panelWidth - 144, top + 6, 136, 18, 5, 0x14FFFFFF);
        if (query.isEmpty() && !search.isFocused()) {
            Ui.draw(g, "Поиск...", left + panelWidth - 136, top + 11, 100, 0.9f, 0xFF6B6B75);
        }

        // Категории
        Ui.glass(g, left, top + 34, 86, panelHeight - 34);
        float target = tabY(tab.ordinal());
        marker = marker < 0 ? target : marker + (target - marker) * 0.3f;
        Ui.round(g, left + 4, (int) marker, 78, 15, 5, (Settings.color() & 0xFFFFFF) | 0x50000000);
        g.fill(left + 4, (int) marker + 3, left + 6, (int) marker + 12, accent);
        for (Tab item : Tab.values()) {
            int y = tabY(item.ordinal());
            boolean over = inside(mouseX, my, left + 4, y, 78, 15);
            if (over) nowHovered = item;
            Ui.draw(g, item.title, left + 11, y + 4, 66, 0.9f,
                    item == tab || over ? 0xFFFFFFFF : 0xFFA1A1AA);
        }
        button(g, left + 4, bottomY(), "Цвет", mouseX, my);
        button(g, left + 4, bottomY() + 19, "Параметры", mouseX, my);

        // Заголовок и фильтр
        Ui.glass(g, left + 86 + 2, top + 34, panelWidth - 88, panelHeight - 34);
        Ui.draw(g, query.isEmpty() ? tab.title : "Поиск", gridX() + 2, top + 40, 120, 1.3f, 0xFFFFFFFF);
        boolean aim = tab == Tab.AIM && query.isEmpty();
        int filterX = left + panelWidth - 108;
        if (!aim) {
        Ui.round(g, filterX, top + 38, 102, 15, 5, 0x14FFFFFF);
        Ui.round(g, onlyEnabled ? filterX + 34 : filterX, top + 38, onlyEnabled ? 68 : 34, 15, 5,
                (Settings.color() & 0xFFFFFF) | 0x70000000);
        Ui.draw(g, "Все", filterX + 10, top + 42, 20, 0.85f, 0xFFFFFFFF);
        Ui.draw(g, "Включены", filterX + 44, top + 42, 52, 0.85f, 0xFFFFFFFF);
        }

        // Карточки
        List<Feature> list = aim ? List.of() : visible();
        int rows = (list.size() + 1) / 2;
        float max = Math.max(0, rows * (CARD_HEIGHT + 5) - gridHeight());
        scroll = Math.max(0, Math.min(max, scroll));
        shownScroll += (scroll - shownScroll) * 0.3f;

        g.enableScissor((int) (originX + gridX() * scale), (int) (originY + slide + gridY() * scale),
                (int) (originX + (gridX() + gridWidth()) * scale),
                (int) (originY + slide + (gridY() + gridHeight()) * scale));
        for (int i = 0; i < list.size(); i++) {
            Feature f = list.get(i);
            int x = gridX() + (i % 2) * (cardWidth() + 6);
            int y = gridY() + (i / 2) * (CARD_HEIGHT + 5) - (int) shownScroll;
            boolean over = inside(mouseX, my, x, y, cardWidth(), CARD_HEIGHT)
                    && inside(mouseX, my, gridX(), gridY(), gridWidth(), gridHeight());
            if (over) nowHovered = f;
            // Карточки за пределами списка не рисуем
            if (y + CARD_HEIGHT >= gridY() && y <= gridY() + gridHeight()) card(g, f, x, y, over, accent);
        }
        g.disableScissor();
        if (aim) {
            Object over = crosshairTab(g, mouseX, my, accent);
            if (over != null) nowHovered = over;
        } else if (list.isEmpty()) Ui.draw(g, "Ничего не найдено", gridX() + 4, gridY() + 6, 150, 1, 0xFFA1A1AA);
        if (max > 0) {
            int bar = (int) (gridHeight() * gridHeight() / (gridHeight() + max));
            int y = gridY() + (int) ((gridHeight() - bar) * shownScroll / max);
            g.fill(left + panelWidth - 4, y, left + panelWidth - 2, y + bar, accent);
        }

        super.render(g, mouseX, my, partialTick);

        // Модель игрока, если сбоку хватает места
        if (originX >= 75 * scale && minecraft.player != null) {
            float look = (float) Math.sin(System.currentTimeMillis() / 900.0) * 60;
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, -38, panelHeight - 30, 45, look, 0, minecraft.player);
        }
        g.pose().popPose();

        if (nowHovered != null && !nowHovered.equals(hovered) && Feature.SOUNDS.on) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.NOTE_BLOCK_HAT.value(), 1.8f, 0.12f));
        }
        hovered = nowHovered;
    }

    private int tileX(int i) { return gridX() + (i % 4) * 76; }
    private int tileY(int i) { return gridY() + 26 + (i / 4) * 74; }

    // Выключатель сверху и восемь плиток с превью
    private Object crosshairTab(GuiGraphics g, int mouseX, int mouseY, int accent) {
        Feature f = Feature.CROSSHAIR;
        Object over = null;
        boolean onSwitch = inside(mouseX, mouseY, gridX(), gridY(), gridWidth(), 20);
        if (onSwitch) over = f;
        Ui.round(g, gridX(), gridY(), gridWidth(), 20, 6, onSwitch ? 0x22FFFFFF : 0x0EFFFFFF);
        Ui.draw(g, f.title, gridX() + 7, gridY() + 6, 150, 0.95f, 0xFFFFFFFF);
        int sx = gridX() + gridWidth() - 27;
        toggle(g, f, sx, gridY() + 5, accent);

        for (int i = 0; i < Settings.CROSSHAIRS.length; i++) {
            int x = tileX(i);
            int y = tileY(i);
            boolean hover = inside(mouseX, mouseY, x, y, 72, 70);
            if (hover) over = i;
            boolean selected = Settings.crosshair == i;
            Ui.round(g, x, y, 72, 70, 6, hover ? 0x22FFFFFF : 0x0EFFFFFF);
            if (selected) g.renderOutline(x, y, 72, 70, accent);
            VisualsClient.shape(g, x + 36, y + 28, Math.round(Param.CROSSHAIR_SIZE.value), i,
                    selected ? accent : 0xFFFFFFFF);
            Ui.draw(g, Settings.CROSSHAIRS[i], x + 5, y + 57, 62, 0.8f, 0xFFA1A1AA);
        }
        return over;
    }

    // Переключатель: кружок плавно едет, фон плавно меняет цвет
    private void toggle(GuiGraphics g, Feature f, int x, int y, int accent) {
        float p = toggles.getOrDefault(f, f.on ? 1f : 0f);
        p = f.on ? Math.min(1, p + step) : Math.max(0, p - step);
        toggles.put(f, p);
        float eased = p * p * (3 - 2 * p);
        Ui.round(g, x, y, 21, 11, 5, mix(0xFF3A3A42, accent, eased));
        // Сдвиг через pose, чтобы движение не шло рывками по пикселям
        g.pose().pushPose();
        g.pose().translate(x + 1 + 10 * eased, y + 1, 0);
        Ui.round(g, 0, 0, 9, 9, 4, 0xFFFFFFFF);
        g.pose().popPose();
    }

    private static int mix(int from, int to, float k) {
        int result = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >> shift) & 255;
            int b = (to >> shift) & 255;
            result |= (int) (a + (b - a) * k) << shift;
        }
        return result;
    }

    private void button(GuiGraphics g, int x, int y, String label, int mouseX, int mouseY) {
        boolean over = inside(mouseX, mouseY, x, y, 78, 16);
        Ui.round(g, x, y, 78, 16, 5, over ? 0x28FFFFFF : 0x14FFFFFF);
        Ui.draw(g, label, x + 8, y + 4, 64, 0.9f, 0xFFFFFFFF);
    }

    private void card(GuiGraphics g, Feature f, int x, int y, boolean over, int accent) {
        int w = cardWidth();
        Ui.round(g, x, y, w, CARD_HEIGHT, 6, over ? 0x22FFFFFF : 0x0EFFFFFF);
        g.fill(x + 6, y, x + w - 6, y + 1, over ? accent : 0x18FFFFFF);
        Ui.draw(g, f.title, x + 7, y + 7, w - 38, 0.95f, 0xFFFFFFFF);

        // Переключатель
        int sx = x + w - 27;
        toggle(g, f, sx, y + 5, accent);

        float scale = 0.7f;
        List<FormattedCharSequence> lines = font.split(Ui.text(describe(f)), (int) ((w - 14) / scale));
        g.pose().pushPose();
        g.pose().translate(x + 7, y + 22, 0);
        g.pose().scale(scale, scale, 1);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.drawString(font, lines.get(i), 0, i * 11, 0xFFA1A1AA, false);
        }
        g.pose().popPose();
    }

    private static String describe(Feature f) {
        return switch (f) {
            case BOOST -> "Снижает графику ради FPS.";
            case HOTBAR -> "Тёмный хотбар с полосками.";
            case SPIRITS -> "Частицы при движении (F5).";
            case HOME -> "Тёмный стартовый экран.";
            case TARGET -> "Здоровье существа под прицелом.";
            case KEYS -> "Показывает нажатые клавиши.";
            case CROSSHAIR -> "Прицел в цвете темы.";
            case VIGNETTE -> "Красные края при низком здоровье.";
            case FROST -> "Иней, когда вы замерзаете.";
            case HEAT -> "Тёплый оттенок в жарких местах.";
            case WATERMARK -> "FPS, TPS, пинг и время сверху.";
            case ACTIVE_LIST -> "Включённые эффекты справа.";
            case PARTICLES -> "Больше частиц при ударе.";
            case SWING -> "Цветная дуга при взмахе мечом.";
            case CRIT -> "Искры при критическом ударе.";
            case EMBERS -> "Угольки при ударе по огню.";
            case CIRCLES -> "Расходящиеся круги при прыжке.";
            case TRAIL -> "Цветная лента за игроком.";
            case HAT -> "Шляпа при виде от третьего лица.";
            case FOOTPRINTS -> "Следы на песке и снегу.";
            case BUFFS -> "Кольца цвета активных эффектов.";
            case HAND_GLOW -> "Пятно света с факелом в руке.";
            case LEAVES -> "Листья опадают с деревьев.";
            case STEAM -> "Пар над лавой и магмой.";
            case DUST -> "Пылинки в освещённых пещерах.";
            case SPLASH -> "Брызги, когда предмет падает в воду.";
            case CRAFT -> "Ингредиенты видны на верстаке.";
            case SMOKE -> "Дым костра сносит ветром.";
            case SKY_COLOR -> "Оттенок выбирается в «Цвет».";
            case AURORA -> "Переливающиеся ленты в небе.";
            case AURORA_COLD -> "Сияние лишь там, где холодно.";
            case AURORA_ALWAYS -> "Сияние в любое время.";
            case TILT -> "Камера кренится при движении вбок.";
            case SHAKE -> "Камера дрожит от взрывов рядом.";
            case ZOOM -> "Плавное приближение на V.";
            case SLOTS -> "Рамка вокруг слота в инвентаре.";
            case BLUR -> "Размывает мир позади меню.";
            case FONT -> "Гладкий шрифт в меню.";
            case SOUNDS -> "Тихий щелчок при наведении.";
            case RAINBOW -> "Цвет темы плавно меняется.";
            case ADAPTIVE -> "Цвет зависит от биома и времени.";
            case HUD_SWAY -> "HUD качается при поворотах.";
            case RIPPLE -> "Круги на воде, когда плывёте.";
            case GLASS_LIGHT -> "Цветные пятна под витражами.";
        };
    }

    // ---------- Управление ----------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        mouseX = localX(mouseX);
        mouseY = localY(mouseY);
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        // Перетаскивание за шапку, кроме поля поиска
        if (inside(mouseX, mouseY, 0, 0, panelWidth - 146, 30)) {
            dragging = true;
            return true;
        }
        for (Tab item : Tab.values()) {
            if (inside(mouseX, mouseY, left + 4, tabY(item.ordinal()), 78, 15)) {
                tab = item;
                search.setValue("");
                scroll = shownScroll = 0;
                return true;
            }
        }
        if (inside(mouseX, mouseY, left + 4, bottomY(), 78, 16)) {
            minecraft.setScreen(new ColorScreen(this));
            return true;
        }
        if (inside(mouseX, mouseY, left + 4, bottomY() + 19, 78, 16)) {
            minecraft.setScreen(new ParamScreen(this));
            return true;
        }
        int filterX = left + panelWidth - 108;
        if (tab == Tab.AIM && query.isEmpty()) {
            if (inside(mouseX, mouseY, gridX(), gridY(), gridWidth(), 20)) {
                Feature.CROSSHAIR.on = !Feature.CROSSHAIR.on;
                return true;
            }
            for (int i = 0; i < Settings.CROSSHAIRS.length; i++) {
                if (inside(mouseX, mouseY, tileX(i), tileY(i), 72, 70)) {
                    Settings.crosshair = i;
                    Feature.CROSSHAIR.on = true;
                    return true;
                }
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (inside(mouseX, mouseY, filterX, top + 38, 102, 15)) {
            onlyEnabled = mouseX >= filterX + 34;
            scroll = 0;
            return true;
        }
        if (inside(mouseX, mouseY, gridX(), gridY(), gridWidth(), gridHeight())) {
            List<Feature> list = visible();
            for (int i = 0; i < list.size(); i++) {
                int x = gridX() + (i % 2) * (cardWidth() + 6);
                int y = gridY() + (i / 2) * (CARD_HEIGHT + 5) - (int) shownScroll;
                if (inside(mouseX, mouseY, x, y, cardWidth(), CARD_HEIGHT)) {
                    list.get(i).on = !list.get(i).on;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!dragging) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        Settings.menuX += (float) dragX;
        Settings.menuY += (float) dragY;
        place();
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(localX(mouseX), localY(mouseY), button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll -= (float) delta * 26;
        return true;
    }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
