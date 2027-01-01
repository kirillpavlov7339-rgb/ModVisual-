package com.example.visuals;

import com.example.visuals.Settings.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** Тёмный хотбар с полосками здоровья, голода, брони и опыта. */
public class Hotbar {
    private static final int W = 182;

    public static void init() {
        FMLJavaModLoadingContext.get().getModEventBus().addListener(
                (RegisterGuiOverlaysEvent e) -> e.registerAboveAll("hotbar",
                        (gui, g, partialTick, width, height) -> draw(g, width, height)));
        // Скрываем стандартные элементы, которые заменяем
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre e) -> {
            var o = e.getOverlay();
            if (active() && (o == VanillaGuiOverlay.HOTBAR.type()
                    || o == VanillaGuiOverlay.PLAYER_HEALTH.type()
                    || o == VanillaGuiOverlay.FOOD_LEVEL.type()
                    || o == VanillaGuiOverlay.ARMOR_LEVEL.type()
                    || o == VanillaGuiOverlay.EXPERIENCE_BAR.type())) {
                e.setCanceled(true);
            }
        });
    }

    private static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return Feature.HOTBAR.on && mc.player != null && !mc.player.isSpectator();
    }

    private static void bar(GuiGraphics g, int x, int y, int w, float part, int color) {
        g.fill(x, y, x + w, y + 3, 0xC0101014);
        g.fill(x, y, x + (int) (w * Math.max(0, Math.min(1, part))), y + 3, color);
    }

    private static void draw(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.options.hideGui) return;
        var player = mc.player;
        int x = (width - W) / 2;
        int y = height - 24;

        Ui.glass(g, x, y, W, 22);
        int selected = player.getInventory().selected;
        Ui.round(g, x + 1 + selected * 20, y + 1, 20, 20, 4, 0x70000000 | Settings.color());
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().items.get(i);
            g.renderItem(stack, x + 3 + i * 20, y + 3);
            g.renderItemDecorations(mc.font, stack, x + 3 + i * 20, y + 3);
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty()) {
            Ui.glass(g, x - 26, y, 22, 22);
            g.renderItem(off, x - 23, y + 3);
            g.renderItemDecorations(mc.font, off, x - 23, y + 3);
        }

        if (mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        bar(g, x, y - 6, 88, player.getHealth() / player.getMaxHealth(), 0xFFFF6B81);
        float absorb = player.getAbsorptionAmount() / player.getMaxHealth();
        if (absorb > 0) g.fill(x, y - 6, x + (int) (88 * Math.min(1, absorb)), y - 4, 0xFFFFD83D);
        bar(g, x + 94, y - 6, 88, player.getFoodData().getFoodLevel() / 20f, 0xFFFFB463);
        if (player.getArmorValue() > 0) bar(g, x, y - 11, 88, player.getArmorValue() / 20f, 0xFF8FB8FF);
        bar(g, x, y - 1, W, player.experienceProgress, 0xFF7CE38B);
        if (player.experienceLevel > 0) {
            Ui.draw(g, String.valueOf(player.experienceLevel), width / 2 - 5, y - 15, 30, 0.9f, 0xFF7CE38B);
        }
    }
}
