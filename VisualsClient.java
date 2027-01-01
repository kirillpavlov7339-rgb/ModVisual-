package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class VisualsClient {
    private static final KeyMapping MENU = new KeyMapping("Меню Visuals",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Visuals");

    private static final int CIRCLE_LIFE = 20; // тиков

    private static class Circle {
        final Vec3 pos;
        int age;
        Circle(Vec3 pos) { this.pos = pos; }
    }

    private static final List<Circle> circles = new ArrayList<>();
    private static final List<Vec3> trail = new ArrayList<>();
    private static boolean wasOnGround = true;
    private static float shownHealth = 0;

    public static void init() {
        Settings.load();
        Effects.init();
        WorldExtras.init();
        SkyAndCombat.init();
        Overlay.init();
        Extras.init();
        Optimizer.init();
        SkyColor.init();
        Hotbar.init();
        HomeScreen.init();
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(MENU));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("hud",
                (gui, g, partialTick, width, height) -> drawScreen(g, width, height)));

        MinecraftForge.EVENT_BUS.addListener(VisualsClient::onTick);
        MinecraftForge.EVENT_BUS.addListener(VisualsClient::onAttack);
        MinecraftForge.EVENT_BUS.addListener(VisualsClient::onWorldRender);
        MinecraftForge.EVENT_BUS.addListener(VisualsClient::onVanillaOverlay);
    }

    private static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        while (MENU.consumeClick()) mc.setScreen(new MenuScreen());

        if (mc.player == null) {
            circles.clear();
            trail.clear();
            return;
        }
        if (mc.isPaused()) return;

        boolean onGround = mc.player.onGround();
        if (wasOnGround && !onGround && mc.player.getDeltaMovement().y > 0) {
            circles.add(new Circle(mc.player.position()));
        }
        wasOnGround = onGround;

        circles.forEach(c -> c.age++);
        circles.removeIf(c -> c.age > CIRCLE_LIFE);

        // Души появляются за спиной, когда игрок бежит
        if (Feature.SPIRITS.on && !mc.options.getCameraType().isFirstPerson()
                && mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.005
                && mc.player.tickCount % 3 == 0) {
            var random = mc.level.random;
            mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.SOUL,
                    mc.player.getX() + (random.nextDouble() - 0.5) * 0.8,
                    mc.player.getY() + random.nextDouble() * 1.4,
                    mc.player.getZ() + (random.nextDouble() - 0.5) * 0.8, 0, 0.02, 0);
        }

        // После телепорта начинаем шлейф заново
        if (!trail.isEmpty() && trail.get(trail.size() - 1).distanceToSqr(mc.player.position()) > 64) trail.clear();
        trail.add(mc.player.position());
        while (trail.size() > (int) Param.TRAIL_LENGTH.value) trail.remove(0);
    }

    private static void onAttack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.PARTICLES.on || e.getEntity() != mc.player) return;
        mc.particleEngine.createTrackingEmitter(e.getTarget(), ParticleTypes.ENCHANTED_HIT);
        mc.particleEngine.createTrackingEmitter(e.getTarget(), ParticleTypes.CRIT);
    }

    private static void onVanillaOverlay(RenderGuiOverlayEvent.Pre e) {
        if (Feature.CROSSHAIR.on && !Minecraft.getInstance().options.renderDebug
                && Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && e.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()) {
            e.setCanceled(true);
        }
    }

    // ---------- Элементы на экране ----------

    private static void drawScreen(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;
        int accent = 0xFF000000 | Settings.color();

        if (Feature.CROSSHAIR.on && mc.options.getCameraType().isFirstPerson()) {
            crosshair(g, width / 2, height / 2, accent);
        }

        // Только цель под прицелом, сквозь стены не видно
        if (Feature.TARGET.on && mc.crosshairPickEntity instanceof LivingEntity target && !target.isInvisible()) {
            shownHealth += (target.getHealth() - shownHealth) * 0.15f;
            float ratio = Math.max(0, Math.min(1, shownHealth / target.getMaxHealth()));
            int x = width / 2 + 16;
            int y = height / 2 + 16;
            g.fill(x, y, x + 120, y + 32, Settings.panel());
            g.fill(x, y, x + 120, y + 1, accent);
            g.drawString(mc.font, Ui.text(target.getDisplayName().getString()), x + 5, y + 5, 0xFFFFFFFF);
            g.drawString(mc.font, Ui.text(String.format("%.1f HP", target.getHealth())), x + 5, y + 15, 0xFFAAAAAA);
            g.fill(x + 5, y + 26, x + 115, y + 29, 0xFF404040);
            g.fill(x + 5, y + 26, x + 5 + (int) (110 * ratio), y + 29, accent);
        }

        if (Feature.KEYS.on) {
            int x = width - 70; // справа, чтобы не закрывать чат
            int y = height - 80;
            key(g, x + 22, y, 20, "W", mc.options.keyUp.isDown());
            key(g, x, y + 22, 20, "A", mc.options.keyLeft.isDown());
            key(g, x + 22, y + 22, 20, "S", mc.options.keyDown.isDown());
            key(g, x + 44, y + 22, 20, "D", mc.options.keyRight.isDown());
            key(g, x, y + 44, 64, "SPACE", mc.options.keyJump.isDown());
        }
    }

    private static void crosshair(GuiGraphics g, int x, int y, int color) {
        int len = Math.round(Param.CROSSHAIR_SIZE.value);
        shape(g, x, y, len, Settings.crosshair, color);

        // Индикатор перезарядки атаки вместо стандартного
        Minecraft mc = Minecraft.getInstance();
        float charge = mc.player.getAttackStrengthScale(0);
        if (charge < 1 && mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.CROSSHAIR) {
            g.fill(x - 8, y + len + 8, x + 9, y + len + 10, 0x80000000);
            g.fill(x - 8, y + len + 8, x - 8 + (int) (17 * charge), y + len + 10, color);
        }
    }

    static void shape(GuiGraphics g, int x, int y, int len, int style, int color) {
        switch (style + 1) {
            case 2 -> g.fill(x - 1, y - 1, x + 2, y + 2, color);              // точка
            case 3 -> ring(g, x, y, len + 2, color);                          // круг
            case 4 -> {                                                       // крест с точкой
                cross(g, x, y, len, color, true);
                g.fill(x, y, x + 1, y + 1, color);
            }
            case 5 -> cross(g, x, y, len, color, false);                      // Т-образный
            case 6 -> {                                                       // косой
                for (int i = 2; i < 2 + len; i++) {
                    g.fill(x - i, y - i, x - i + 1, y - i + 1, color);
                    g.fill(x + i, y - i, x + i + 1, y - i + 1, color);
                    g.fill(x - i, y + i, x - i + 1, y + i + 1, color);
                    g.fill(x + i, y + i, x + i + 1, y + i + 1, color);
                }
            }
            case 7 -> {                                                       // уголок
                for (int i = 0; i <= len; i++) {
                    g.fill(x - i, y + i, x - i + 1, y + i + 2, color);
                    g.fill(x + i, y + i, x + i + 1, y + i + 2, color);
                }
            }
            case 8 -> {                                                       // круг с точкой
                ring(g, x, y, len + 2, color);
                g.fill(x, y, x + 1, y + 1, color);
            }
            default -> cross(g, x, y, len, color, true);
        }
    }

    private static void cross(GuiGraphics g, int x, int y, int len, int color, boolean top) {
        g.fill(x - 2 - len, y, x - 2, y + 1, color);
        g.fill(x + 3, y, x + 3 + len, y + 1, color);
        if (top) g.fill(x, y - 2 - len, x + 1, y - 2, color);
        g.fill(x, y + 3, x + 1, y + 3 + len, color);
    }

    private static void ring(GuiGraphics g, int x, int y, int r, int color) {
        for (int i = 0; i < 64; i++) {
            double a = Math.PI * 2 * i / 64;
            int px = x + (int) Math.round(Math.cos(a) * r);
            int py = y + (int) Math.round(Math.sin(a) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    private static void key(GuiGraphics g, int x, int y, int w, String text, boolean down) {
        g.fill(x, y, x + w, y + 20, down ? (0xC0000000 | Settings.color()) : Settings.panel());
        g.drawCenteredString(Minecraft.getInstance().font, Ui.text(text), x + w / 2, y + 6, 0xFFFFFFFF);
    }

    // ---------- Эффекты в мире ----------

    private static void onWorldRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        PoseStack pose = e.getPoseStack();
        Vec3 cam = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        if (Feature.CIRCLES.on) {
            for (Circle c : circles) drawCircle(m, c, e.getPartialTick());
        }
        if (Feature.TRAIL.on) drawTrail(m);
        if (Feature.HAT.on && !mc.options.getCameraType().isFirstPerson() && !mc.player.isInvisible()) {
            drawHat(m, mc.player.getPosition(e.getPartialTick()).add(0, mc.player.getBbHeight() + 0.05, 0));
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static BufferBuilder begin(VertexFormat.Mode mode) {
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(mode, DefaultVertexFormat.POSITION_COLOR);
        return b;
    }

    private static void vertex(BufferBuilder b, Matrix4f m, double x, double y, double z, int alpha) {
        int c = Settings.color();
        b.vertex(m, (float) x, (float) y, (float) z)
                .color((c >> 16) & 255, (c >> 8) & 255, c & 255, alpha)
                .endVertex();
    }

    private static void drawCircle(Matrix4f m, Circle c, float partialTick) {
        float progress = Math.min(1, (c.age + partialTick) / CIRCLE_LIFE);
        double radius = 0.3 + progress * Param.CIRCLE_SIZE.value;
        int alpha = (int) (200 * (1 - progress));
        BufferBuilder b = begin(VertexFormat.Mode.TRIANGLE_STRIP);
        for (int i = 0; i <= 48; i++) {
            double a = Math.PI * 2 * i / 48;
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            vertex(b, m, c.pos.x + cos * radius, c.pos.y + 0.02, c.pos.z + sin * radius, alpha);
            vertex(b, m, c.pos.x + cos * (radius - 0.15), c.pos.y + 0.02, c.pos.z + sin * (radius - 0.15), 0);
        }
        Tesselator.getInstance().end();
    }

    private static void drawTrail(Matrix4f m) {
        // Последнюю точку не рисуем, чтобы шлейф не перекрывал камеру
        int count = trail.size() - 1;
        if (count < 2) return;
        BufferBuilder b = begin(VertexFormat.Mode.TRIANGLE_STRIP);
        for (int i = 0; i < count; i++) {
            Vec3 p = trail.get(i);
            int alpha = 140 * i / count;
            vertex(b, m, p.x, p.y + 0.1, p.z, alpha);
            vertex(b, m, p.x, p.y + 0.6, p.z, alpha);
        }
        Tesselator.getInstance().end();
    }

    private static void drawHat(Matrix4f m, Vec3 top) {
        BufferBuilder b = begin(VertexFormat.Mode.TRIANGLE_FAN);
        vertex(b, m, top.x, top.y + 0.25, top.z, 220);
        for (int i = 0; i <= 48; i++) {
            double a = Math.PI * 2 * i / 48;
            vertex(b, m, top.x + Math.cos(a) * Param.HAT_SIZE.value, top.y, top.z + Math.sin(a) * Param.HAT_SIZE.value, 90);
        }
        Tesselator.getInstance().end();
    }
}
