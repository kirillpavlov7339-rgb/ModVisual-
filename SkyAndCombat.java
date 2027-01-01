package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import org.joml.Matrix4f;

/** Полярное сияние, след меча, вспышка крита, угольки, дым и свечение. */
public class SkyAndCombat {
    // Палитры: цвет одного края ленты и другого
    private static final int[][] PALETTES = {
            {0x20FF90, 0x9040FF},   // изумруд и фиолет
            {0x9040FF, 0xFF60B0},   // фиолет и розовый
            {0x20FF90, 0xFF60B0}};  // изумруд и розовый

    private static final int SWING_LIFE = 6;
    private static int swingAge = SWING_LIFE;
    private static boolean wasSwinging;

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(SkyAndCombat::onTick);
        MinecraftForge.EVENT_BUS.addListener(SkyAndCombat::onAttack);
        MinecraftForge.EVENT_BUS.addListener(SkyAndCombat::onRender);
    }

    private static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) return;

        if (swingAge < SWING_LIFE) swingAge++;
        if (mc.player.swinging && !wasSwinging
                && mc.player.getMainHandItem().getItem() instanceof SwordItem) {
            swingAge = 0;
        }
        wasSwinging = mc.player.swinging;

        if (Feature.SMOKE.on) smoke(mc);
    }

    private static final java.util.List<BlockPos> campfires = new java.util.ArrayList<>();
    private static int smokeTicks;

    private static void smoke(Minecraft mc) {
        smokeTicks++;
        // Раз в секунду ищем горящие костры рядом
        if (smokeTicks % 20 == 0) {
            campfires.clear();
            BlockPos center = mc.player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -4, -12), center.offset(12, 4, 12))) {
                BlockState state = mc.level.getBlockState(pos);
                if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
                    campfires.add(pos.immutable());
                }
            }
        }
        if (smokeTicks % 5 != 0) return;
        // Ветер медленно меняет направление
        double angle = (mc.level.getGameTime() % 24000) / 600.0;
        for (BlockPos pos : campfires) {
            mc.level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    Math.cos(angle) * 0.02, 0.07, Math.sin(angle) * 0.02);
        }
    }

    private static void onAttack(AttackEntityEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || e.getEntity() != mc.player) return;
        Entity target = e.getTarget();
        RandomSource random = mc.level.random;
        double y = target.getY() + target.getBbHeight() * 0.6;

        boolean crit = mc.player.fallDistance > 0 && !mc.player.onGround() && !mc.player.isInWater()
                && mc.player.getAttackStrengthScale(0.5f) > 0.9f && !mc.player.isSprinting()
                && !mc.player.onClimbable() && !mc.player.isPassenger()
                && !mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
        if (Feature.CRIT.on && crit) {
            for (int i = 0; i < 14; i++) {
                mc.level.addParticle(ParticleTypes.END_ROD, target.getX(), y, target.getZ(),
                        random.nextGaussian() * 0.08, random.nextGaussian() * 0.08, random.nextGaussian() * 0.08);
            }
        }
        if (Feature.EMBERS.on && target.isOnFire()) {
            for (int i = 0; i < 8; i++) {
                mc.level.addParticle(ParticleTypes.LAVA, target.getX(), y, target.getZ(), 0, 0, 0);
            }
        }
    }

    private static void onRender(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        boolean sky = e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY;
        boolean world = e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (!sky && !world) return;

        float partial = e.getPartialTick();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();

        RenderSystem.enableBlend();
        // Сложение цветов даёт эффект свечения
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        if (sky) {
            // Небо рисуется вокруг камеры, поэтому без смещения по миру
            RenderSystem.disableDepthTest();
            if (Feature.AURORA.on) drawAurora(pose.last().pose(), mc, partial);
            RenderSystem.enableDepthTest();
        } else {
            RenderSystem.enableDepthTest();
            Vec3 cam = e.getCamera().getPosition();
            pose.translate(-cam.x, -cam.y, -cam.z);
            if (Feature.HAND_GLOW.on) drawGlow(pose.last().pose(), mc, partial);
            if (Feature.SWING.on) drawSwing(pose.last().pose(), mc, partial);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void drawAurora(Matrix4f m, Minecraft mc, float partial) {
        if (mc.level.dimension() != Level.OVERWORLD) return;
        float strength = 1;
        if (!Feature.AURORA_ALWAYS.on) {
            // Видно только ночью и в ясную погоду
            strength = Math.min(1, mc.level.getStarBrightness(partial) * 2) * (1 - mc.level.getRainLevel(partial));
        }
        if (Feature.AURORA_COLD.on
                && mc.level.getBiome(mc.player.blockPosition()).value().getBaseTemperature() >= 0.3f) {
            return;
        }
        if (strength <= 0.01f) return;

        double time = ((mc.level.getGameTime() % 72000) + partial) / 20.0 * Param.AURORA_SPEED.value;
        int[] colors = PALETTES[Math.round(Param.AURORA_PALETTE.value) - 1];
        int bands = Math.round(Param.AURORA_BANDS.value);
        for (int band = 0; band < bands; band++) {
            // Два слоя: от низа к яркой середине и от середины к прозрачному верху
            for (int layer = 0; layer < 2; layer++) {
                BufferBuilder b = Tesselator.getInstance().getBuilder();
                b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
                for (int i = 0; i <= 64; i++) {
                    double part = i / 64.0;
                    double a = band * 1.3 + part * Math.PI * 1.2;
                    double radius = 80 + band * 9 + Math.sin(a * 4 + time * 0.4 + band) * 7;
                    double low = Param.AURORA_HEIGHT.value + band * 5 + Math.sin(a * 3 + time * 0.6 + band) * 6;
                    double mid = low + 6;
                    double high = mid + 20 + Math.sin(a * 5 - time * 0.8) * 9;
                    double x = Math.cos(a) * radius;
                    double z = Math.sin(a) * radius;
                    double mix = 0.5 + 0.5 * Math.sin(a * 2 + time * 0.3 + band);
                    // Края ленты растворяются, по ней бегут яркие полосы
                    double fade = Math.sin(Math.PI * part) * (0.7 + 0.3 * Math.sin(a * 17 - time * 1.7));
                    int alpha = (int) (Param.AURORA_BRIGHT.value * strength * Math.max(0, fade));
                    vertex(b, m, x, layer == 0 ? low : mid, z, colors, mix, layer == 0 ? 0 : alpha);
                    vertex(b, m, x, layer == 0 ? mid : high, z, colors, mix, layer == 0 ? alpha : 0);
                }
                Tesselator.getInstance().end();
            }
        }
    }

    private static void vertex(BufferBuilder b, Matrix4f m, double x, double y, double z,
                               int[] colors, double mix, int alpha) {
        int r = (int) (((colors[0] >> 16) & 255) * (1 - mix) + ((colors[1] >> 16) & 255) * mix);
        int g = (int) (((colors[0] >> 8) & 255) * (1 - mix) + ((colors[1] >> 8) & 255) * mix);
        int bl = (int) ((colors[0] & 255) * (1 - mix) + (colors[1] & 255) * mix);
        b.vertex(m, (float) x, (float) y, (float) z).color(r, g, bl, alpha).endVertex();
    }

    private static boolean glows(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.isEnchanted()) return true;
        return stack.getItem() instanceof BlockItem item
                && item.getBlock().defaultBlockState().getLightEmission() > 0;
    }

    // Мягкое пятно света под ногами (настоящее освещение блоков не меняется)
    private static void drawGlow(Matrix4f m, Minecraft mc, float partial) {
        if (!mc.player.onGround()) return;
        ItemStack main = mc.player.getMainHandItem();
        ItemStack off = mc.player.getOffhandItem();
        if (!glows(main) && !glows(off)) return;
        boolean magic = main.isEnchanted() || off.isEnchanted();
        int[] colors = magic ? new int[]{0xA050FF, 0xA050FF} : new int[]{0xFFA040, 0xFFA040};
        Vec3 p = mc.player.getPosition(partial);

        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        vertex(b, m, p.x, p.y + 0.02, p.z, colors, 0, 70);
        for (int i = 0; i <= 40; i++) {
            double a = Math.PI * 2 * i / 40;
            vertex(b, m, p.x + Math.cos(a) * 2.2, p.y + 0.02, p.z + Math.sin(a) * 2.2, colors, 0, 0);
        }
        Tesselator.getInstance().end();
    }

    private static void drawSwing(Matrix4f m, Minecraft mc, float partial) {
        if (swingAge >= SWING_LIFE) return;
        float progress = Math.min(1, (swingAge + partial) / SWING_LIFE);
        Vec3 eye = mc.player.getEyePosition(partial);
        double yaw = Math.toRadians(mc.player.getViewYRot(partial));
        int accent = Settings.color();
        int[] colors = {accent, accent};

        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= 20; i++) {
            double part = i / 20.0;
            double a = yaw + Math.toRadians(60 - 120 * progress * part);
            double y = eye.y - 0.2 - 0.4 * progress * part;
            int alpha = (int) (150 * part * (1 - progress));
            vertex(b, m, eye.x - Math.sin(a) * 1.6, y, eye.z + Math.cos(a) * 1.6, colors, 0, alpha);
            vertex(b, m, eye.x - Math.sin(a) * 1.1, y, eye.z + Math.cos(a) * 1.1, colors, 0, 0);
        }
        Tesselator.getInstance().end();
    }
}
