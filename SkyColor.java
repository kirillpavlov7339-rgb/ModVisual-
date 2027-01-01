package com.example.visuals;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import org.joml.Matrix4f;

/** Свой градиент неба и такой же оттенок тумана у горизонта. */
public class SkyColor {
    public static void init() {
        // Высокий приоритет: небо красится раньше, чем рисуется полярное сияние
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, SkyColor::onSky);
        MinecraftForge.EVENT_BUS.addListener(SkyColor::onFog);
    }

    private static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return Feature.SKY_COLOR.on && mc.level != null && mc.level.dimension() == Level.OVERWORLD;
    }

    // Ночью выбранные цвета темнее
    private static float light(float partial) {
        float night = Math.min(1, Minecraft.getInstance().level.getStarBrightness(partial) * 2);
        return 1 - 0.65f * night;
    }

    private static void onFog(ViewportEvent.ComputeFogColor e) {
        if (!active() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        int horizon = Settings.SKIES[Settings.skyIndex()][1];
        float light = light((float) e.getPartialTick());
        float k = Param.SKY_STRENGTH.value / 100;
        e.setRed(Mth.lerp(k, e.getRed(), ((horizon >> 16) & 255) / 255f * light));
        e.setGreen(Mth.lerp(k, e.getGreen(), ((horizon >> 8) & 255) / 255f * light));
        e.setBlue(Mth.lerp(k, e.getBlue(), (horizon & 255) / 255f * light));
    }

    private static void onSky(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || !active()) return;
        int[] sky = Settings.SKIES[Settings.skyIndex()];
        float light = light(e.getPartialTick());
        int alpha = (int) (Param.SKY_STRENGTH.value * 2.55f);
        Matrix4f m = e.getPoseStack().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        // Купол из колец: от чуть ниже горизонта до зенита
        for (int ring = -2; ring < 9; ring++) {
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= 32; i++) {
                double around = Math.PI * 2 * i / 32;
                for (int step = ring; step <= ring + 1; step++) {
                    double up = Math.PI / 2 * step / 9;
                    float mix = Mth.clamp(step / 6f, 0, 1);
                    b.vertex(m, (float) (Math.cos(around) * Math.cos(up) * 90), (float) (Math.sin(up) * 90),
                                    (float) (Math.sin(around) * Math.cos(up) * 90))
                            .color(channel(sky, 16, mix, light), channel(sky, 8, mix, light),
                                    channel(sky, 0, mix, light), alpha)
                            .endVertex();
                }
            }
            Tesselator.getInstance().end();
        }

        drawBodies(e.getPoseStack(), e.getPartialTick());

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");

    // Купол закрывает светила, поэтому рисуем их заново поверх него
    private static void drawBodies(PoseStack pose, float partial) {
        var level = Minecraft.getInstance().level;
        float clear = 1 - level.getRainLevel(partial);
        float time = level.getTimeOfDay(partial);
        double height = Math.cos(time * Math.PI * 2);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90));
        pose.mulPose(Axis.XP.rotationDegrees(time * 360));
        Matrix4f m = pose.last().pose();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder b = Tesselator.getInstance().getBuilder();

        int stars = (int) (255 * level.getStarBrightness(partial) * clear);
        if (stars > 0) {
            RandomSource random = RandomSource.create(10842L);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < 600; i++) {
                Vector3f dir = new Vector3f(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1,
                        random.nextFloat() * 2 - 1).normalize();
                Vector3f side = dir.cross(0, 1, 0, new Vector3f()).normalize();
                Vector3f up = dir.cross(side, new Vector3f());
                float size = 0.1f + random.nextFloat() * 0.1f;
                side.mul(size);
                up.mul(size);
                Vector3f c = dir.mul(100, new Vector3f());
                star(b, m, c.x - side.x - up.x, c.y - side.y - up.y, c.z - side.z - up.z, stars);
                star(b, m, c.x + side.x - up.x, c.y + side.y - up.y, c.z + side.z - up.z, stars);
                star(b, m, c.x + side.x + up.x, c.y + side.y + up.y, c.z + side.z + up.z, stars);
                star(b, m, c.x - side.x + up.x, c.y - side.y + up.y, c.z - side.z + up.z, stars);
            }
            Tesselator.getInstance().end();
        }

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1, 1, 1, clear);
        if (height > -0.1) {
            RenderSystem.setShaderTexture(0, SUN);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            b.vertex(m, -30, 100, -30).uv(0, 0).endVertex();
            b.vertex(m, 30, 100, -30).uv(1, 0).endVertex();
            b.vertex(m, 30, 100, 30).uv(1, 1).endVertex();
            b.vertex(m, -30, 100, 30).uv(0, 1).endVertex();
            Tesselator.getInstance().end();
        }
        if (height < 0.1) {
            int phase = level.getMoonPhase();
            float u0 = (phase % 4) / 4f, u1 = u0 + 0.25f, v0 = (phase / 4 % 2) / 2f, v1 = v0 + 0.5f;
            RenderSystem.setShaderTexture(0, MOON);
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            b.vertex(m, -20, -100, 20).uv(u1, v1).endVertex();
            b.vertex(m, 20, -100, 20).uv(u0, v1).endVertex();
            b.vertex(m, 20, -100, -20).uv(u0, v0).endVertex();
            b.vertex(m, -20, -100, -20).uv(u1, v0).endVertex();
            Tesselator.getInstance().end();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        pose.popPose();
    }

    private static void star(BufferBuilder b, Matrix4f m, float x, float y, float z, int alpha) {
        b.vertex(m, x, y, z).color(255, 255, 255, alpha).endVertex();
    }

    private static int channel(int[] sky, int shift, float mix, float light) {
        return (int) (Mth.lerp(mix, (sky[1] >> shift) & 255, (sky[0] >> shift) & 255) * light);
    }
}
