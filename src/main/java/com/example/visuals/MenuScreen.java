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
    private int left, top, panelWidth, panelHeight;

    public MenuScreen() { super(Component.literal("Visuals")); }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        panelWidth = Math.min(400, width - 12);
        panelHeight = Math.min(236, height - 8);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;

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
    private int tabY(int i) { return top + 40 + i * 21; }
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

        g.fill(0, 0, width, height, (int) (eased * 70) << 24 | 0x081020);
        g.pose().pushPose();
        g.pose().translate(0, slide, 0);
        int my = mouseY - slide;

        // Шапка
        Ui.glass(g, left, top, panelWidth, 30);
        Ui.round(g, left + 8, top + 6, 18, 18, 5, accent);
        Ui.draw(g, "V", left + 14, top + 11, 10, 1, 0xFFFFFFFF);
        Ui.draw(g, "Visuals", left + 32, top + 11, 80, 1.1f, 0xFFFFFFFF);
        Ui.round(g, left + panelWidth - 144, top + 6, 136, 18, 5, 0x80081430);
        if (query.isEmpty() && !search.isFocused()) {
            Ui.draw(g, "Поиск...", left + panelWidth - 136, top + 11, 100, 0.9f, 0xFF7F93B8);
        }

        // Категории
        Ui.glass(g, left, top + 34, 86, panelHeight - 34);
        float target = tabY(tab.ordinal());
        marker = marker < 0 ? target : marker + (target - marker) * 0.3f;
        Ui.round(g, left + 4, (int) marker, 78, 19, 5, (Settings.color() & 0xFFFFFF) | 0x50000000);
        g.fill(left + 4, (int) marker + 4, left + 6, (int) marker + 15, accent);
        for (Tab item : Tab.values()) {
            int y = tabY(item.ordinal());
            boolean over = inside(mouseX, my, left + 4, y, 78, 19);
            if (over) nowHovered = item;
            int count = 0;
            for (Feature f : Feature.values()) if (f.tab == item) count++;
            Ui.draw(g, item.title, left + 11, y + 6, 54, 0.9f,
                    item == tab || over ? 0xFFFFFFFF : 0xFFAFC2E8);
            Ui.draw(g, String.valueOf(count), left + 70, y + 6, 12, 0.8f, 0xFF7F93B8);
        }
        button(g, left + 4, bottomY(), "Цвет", mouseX, my);
        button(g, left + 4, bottomY() + 19, "Параметры", mouseX, my);

        // Заголовок и фильтр
        Ui.glass(g, left + 86 + 2, top + 34, panelWidth - 88, panelHeight - 34);
        Ui.draw(g, query.isEmpty() ? tab.title : "Поиск", gridX() + 2, top + 40, 120, 1.3f, 0xFFFFFFFF);
        int filterX = left + panelWidth - 108;
        Ui.round(g, filterX, top + 38, 102, 15, 5, 0x80081430);
        Ui.round(g, onlyEnabled ? filterX + 34 : filterX, top + 38, onlyEnabled ? 68 : 34, 15, 5,
                (Settings.color() & 0xFFFFFF) | 0x70000000);
        Ui.draw(g, "Все", filterX + 10, top + 42, 20, 0.85f, 0xFFFFFFFF);
        Ui.draw(g, "Включены", filterX + 44, top + 42, 52, 0.85f, 0xFFFFFFFF);

        // Карточки
        List<Feature> list = visible();
        int rows = (list.size() + 1) / 2;
        float max = Math.max(0, rows * (CARD_HEIGHT + 5) - gridHeight());
        scroll = Math.max(0, Math.min(max, scroll));
        shownScroll += (scroll - shownScroll) * 0.3f;

        g.enableScissor(gridX(), gridY() + slide, gridX() + gridWidth(), gridY() + gridHeight() + slide);
        for (int i = 0; i < list.size(); i++) {
            Feature f = list.get(i);
            int x = gridX() + (i % 2) * (cardWidth() + 6);
            int y = gridY() + (i / 2) * (CARD_HEIGHT + 5) - (int) shownScroll;
            boolean over = inside(mouseX, my, x, y, cardWidth(), CARD_HEIGHT)
                    && inside(mouseX, my, gridX(), gridY(), gridWidth(), gridHeight());
            if (over) nowHovered = f;
            card(g, f, x, y, over, accent);
        }
        g.disableScissor();
        if (list.isEmpty()) Ui.draw(g, "Ничего не найдено", gridX() + 4, gridY() + 6, 150, 1, 0xFFAFC2E8);
        if (max > 0) {
            int bar = (int) (gridHeight() * gridHeight() / (gridHeight() + max));
            int y = gridY() + (int) ((gridHeight() - bar) * shownScroll / max);
            g.fill(left + panelWidth - 4, y, left + panelWidth - 2, y + bar, accent);
        }

        super.render(g, mouseX, my, partialTick);

        // Модель игрока, если сбоку хватает места
        if (left >= 60 && minecraft.player != null) {
            float look = (float) Math.sin(System.currentTimeMillis() / 900.0) * 60;
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, left / 2, top + panelHeight - 30, Math.min(50, left / 2), look, 0, minecraft.player);
        }
        g.pose().popPose();

        if (nowHovered != null && !nowHovered.equals(hovered) && Feature.SOUNDS.on) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                    SoundEvents.NOTE_BLOCK_HAT.value(), 1.8f, 0.12f));
        }
        hovered = nowHovered;
    }

    private void button(GuiGraphics g, int x, int y, String label, int mouseX, int mouseY) {
        boolean over = inside(mouseX, mouseY, x, y, 78, 16);
        Ui.round(g, x, y, 78, 16, 5, over ? 0x60A8CCFF : 0x80081430);
        Ui.draw(g, label, x + 8, y + 4, 64, 0.9f, 0xFFFFFFFF);
    }

    private void card(GuiGraphics g, Feature f, int x, int y, boolean over, int accent) {
        int w = cardWidth();
        Ui.round(g, x, y, w, CARD_HEIGHT, 6, over ? 0xA0345A96 : 0x80223C70);
        g.fill(x + 6, y, x + w - 6, y + 1, over ? accent : 0x50A8CCFF);
        Ui.draw(g, f.title, x + 7, y + 7, w - 38, 0.95f, 0xFFFFFFFF);

        // Переключатель
        int sx = x + w - 27;
        Ui.round(g, sx, y + 5, 21, 11, 5, f.on ? accent : 0xFF44516E);
        Ui.round(g, f.on ? sx + 11 : sx + 1, y + 6, 9, 9, 4, 0xFFFFFFFF);

        float scale = 0.7f;
        List<FormattedCharSequence> lines = font.split(Ui.text(describe(f)), (int) ((w - 14) / scale));
        g.pose().pushPose();
        g.pose().translate(x + 7, y + 22, 0);
        g.pose().scale(scale, scale, 1);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.drawString(font, lines.get(i), 0, i * 11, 0xFFAFC2E8, false);
        }
        g.pose().popPose();
    }

    private static String describe(Feature f) {
        return switch (f) {
            case HUD -> "FPS, координаты и направление.";
            case TARGET -> "Здоровье существа под прицелом.";
            case KEYS -> "Показывает нажатые клавиши.";
            case CROSSHAIR -> "Прицел в цвете темы.";
            case VIGNETTE -> "Красные края при низком здоровье.";
            case FROST -> "Иней, когда вы замерзаете.";
            case HEAT -> "Тёплый оттенок в жарких местах.";
            case WATERMARK -> "Название и время сверху.";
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
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        for (Tab item : Tab.values()) {
            if (inside(mouseX, mouseY, left + 4, tabY(item.ordinal()), 78, 19)) {
                tab = item;
                search.setValue("");
                scroll = shownScroll = 0;
                return true;
            }
        }
        if (inside(mouseX, mouseY, left + 4, bottomY(), 78, 16)) {
            Settings.nextColor();
            return true;
        }
        if (inside(mouseX, mouseY, left + 4, bottomY() + 19, 78, 16)) {
            minecraft.setScreen(new ParamScreen(this));
            return true;
        }
        int filterX = left + panelWidth - 108;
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
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll -= (float) delta * 26;
        return true;
    }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
