package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.example.visuals.Settings.Tab;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.function.Supplier;

/** Меню со вкладками, открывается правым Shift. */
public class MenuScreen extends Screen {
    private static Tab tab = Tab.SCREEN;
    private long openedAt;
    private float underline = -1;

    public MenuScreen() { super(Component.literal("Visuals")); }

    private static Component text(String s) {
        var c = Component.literal(s);
        return Feature.FONT.on
                ? c.withStyle(Style.EMPTY.withFont(new ResourceLocation("visuals", "hd")))
                : c;
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        int left = width / 2 - 160;
        int top = height / 2 - 115;

        int i = 0;
        for (Tab t : Tab.values()) {
            addRenderableWidget(new FlatButton(left + 6 + i++ * 44, top + 20, 43,
                    () -> t.title, () -> tab == t, () -> {
                        tab = t;
                        rebuildWidgets();
                    }));
        }

        int row = 0;
        for (Feature f : Feature.values()) {
            if (f.tab != tab) continue;
            addRenderableWidget(new FlatButton(left + 5, top + 48 + row++ * 22, 190,
                    () -> f.title, () -> f.on, () -> f.on = !f.on));
        }

        addRenderableWidget(new FlatButton(left + 203, top + 180, 112,
                () -> "Сменить цвет", () -> true, Settings::nextColor));
        addRenderableWidget(new FlatButton(left + 203, top + 204, 112,
                () -> "Параметры...", () -> true, () -> minecraft.setScreen(new ParamScreen(this))));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = Math.min(1, (System.currentTimeMillis() - openedAt) / Param.ANIM_TIME.value);
        float eased = 1 - (1 - t) * (1 - t) * (1 - t);

        g.fill(0, 0, width, height, (int) (eased * 90) << 24);
        g.pose().pushPose();
        g.pose().translate(0, (1 - eased) * 40, 0);

        int accent = 0xFF000000 | Settings.color();
        int left = width / 2 - 160;
        int top = height / 2 - 115;
        g.fill(left, top, left + 320, top + 230, 0xB0101418);
        g.fill(left, top, left + 320, top + 1, accent);
        g.drawCenteredString(font, text("VISUALS"), width / 2, top + 7, accent);

        // Живой предпросмотр: модель игрока медленно поворачивается
        g.fill(left + 203, top + 48, left + 315, top + 174, 0x40FFFFFF);
        if (minecraft.player != null) {
            float look = (float) Math.sin(System.currentTimeMillis() / 900.0) * 80;
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, left + 259, top + 164, 50, look, 0, minecraft.player);
        }
        super.render(g, mouseX, mouseY, partialTick);
        // Черта плавно переезжает под выбранную вкладку
        float target = left + 6 + tab.ordinal() * 44;
        underline = underline < 0 ? target : underline + (target - underline) * 0.25f;
        g.fill((int) underline, top + 41, (int) underline + 43, top + 43, accent);
        g.pose().popPose();
    }

    @Override
    public void removed() { Settings.save(); }

    @Override
    public boolean isPauseScreen() { return false; }

    /** Плоская кнопка: при наведении подсвечивается, чуть увеличивается и щёлкает. */
    private static class FlatButton extends AbstractButton {
        private final Supplier<String> title;
        private final Supplier<Boolean> state;
        private final Runnable action;
        private float hover;
        private boolean wasHovered;

        FlatButton(int x, int y, int width, Supplier<String> title, Supplier<Boolean> state, Runnable action) {
            super(x, y, width, 20, Component.literal(title.get()));
            this.title = title;
            this.state = state;
            this.action = action;
        }

        @Override
        public void onPress() { action.run(); }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            boolean hovered = isHoveredOrFocused();
            if (hovered && !wasHovered && Feature.SOUNDS.on) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(
                        SoundEvents.NOTE_BLOCK_HAT.value(), 1.8f, 0.15f));
            }
            wasHovered = hovered;
            hover += ((hovered ? 1 : 0) - hover) * 0.2f;

            float cx = getX() + width / 2f;
            float cy = getY() + height / 2f;
            float scale = 1 + 0.04f * hover;
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().scale(scale, scale, 1);
            g.pose().translate(-cx, -cy, 0);

            int x = getX();
            int y = getY();
            boolean on = state.get();
            g.fill(x, y, x + width, y + height, ((int) (30 + 50 * hover) << 24) | 0xFFFFFF);
            g.fill(x, y, x + 2, y + height, on ? (0xFF000000 | Settings.color()) : 0xFF555555);
            g.drawCenteredString(mc.font, text(title.get()), x + width / 2, y + 6,
                    on ? 0xFFFFFFFF : 0xFF888888);
            g.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
