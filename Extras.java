package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.NamedGuiOverlay;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Рябь на воде, блики витражей, инерция HUD и угольки с огня. */
public class Extras {
    private static class Ripple {
        final Vec3 pos;
        int age;
        Ripple(Vec3 pos) { this.pos = pos; }
    }

    private static class Glint {
        final double x, y, z;
        final int color;
        Glint(double x, double y, double z, int color) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.color = color;
        }
    }

    private static final int RIPPLE_LIFE = 24;
    private static final List<Ripple> ripples = new ArrayList<>();
    private static final List<Glint> glints = new ArrayList<>();
    private static float swayX, swayY, lastYaw, lastPitch;
    private static int ticks;

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener(Extras::onTick);
        MinecraftForge.EVENT_BUS.addListener(Extras::onRender);
        MinecraftForge.EVENT_BUS.addListener(Extras::onHit);
        // Низкий приоритет: сюда доходят только не отменённые элементы
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (RenderGuiOverlayEvent.Pre e) -> {
            if (!moves(e.getOverlay())) return;
            e.getGuiGraphics().pose().pushPose();
            if (Feature.HUD_SWAY.on) e.getGuiGraphics().pose().translate(swayX, swayY, 0);
        });
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Post e) -> {
            if (moves(e.getOverlay())) e.getGuiGraphics().pose().popPose();
        });
    }

    private static boolean moves(NamedGuiOverlay overlay) {
        String id = overlay.id().toString();
        return id.equals("visuals:hud") || id.equals("visuals:overlay")
                || id.equals("visuals:hotbar")
                || overlay == VanillaGuiOverlay.HOTBAR.type()
                || overlay == VanillaGuiOverlay.PLAYER_HEALTH.type()
                || overlay == VanillaGuiOverlay.FOOD_LEVEL.type()
                || overlay == VanillaGuiOverlay.ARMOR_LEVEL.type()
                || overlay == VanillaGuiOverlay.EXPERIENCE_BAR.type();
    }

    private static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            ripples.clear();
            glints.clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;

        // HUD чуть отстаёт от поворота камеры и плавно возвращается
        float yaw = mc.player.getYRot();
        float pitch = mc.player.getXRot();
        float targetX = Mth.clamp(-Mth.wrapDegrees(yaw - lastYaw) * 0.3f, -6, 6);
        float targetY = Mth.clamp(-(pitch - lastPitch) * 0.3f, -4, 4);
        swayX += (targetX - swayX) * 0.35f;
        swayY += (targetY - swayY) * 0.35f;
        lastYaw = yaw;
        lastPitch = pitch;

        ripple(mc);
        if (ticks % 40 == 0) findGlints(mc);
    }

    private static void ripple(Minecraft mc) {
        ripples.forEach(r -> r.age++);
        ripples.removeIf(r -> r.age > RIPPLE_LIFE);
        if (!Feature.RIPPLE.on || ticks % 6 != 0 || !mc.player.isInWater() || mc.player.isUnderWater()
                || mc.player.getDeltaMovement().horizontalDistanceSqr() < 0.0004) return;
        BlockPos pos = mc.player.blockPosition();
        for (int i = 0; i < 3 && mc.level.getFluidState(pos).is(FluidTags.WATER); i++) {
            pos = pos.above();
        }
        ripples.add(new Ripple(new Vec3(mc.player.getX(), pos.getY() - 0.09, mc.player.getZ())));
    }

    // Раз в секунду ищем цветное стекло рядом и пол под ним
    private static void findGlints(Minecraft mc) {
        glints.clear();
        if (!Feature.GLASS_LIGHT.on || mc.level.getDayTime() % 24000 >= 12500) return;
        BlockPos center = mc.player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -1, -8), center.offset(8, 6, 8))) {
            if (!(mc.level.getBlockState(pos).getBlock() instanceof StainedGlassBlock glass)) continue;
            if (!mc.level.canSeeSky(pos.above())) continue;
            BlockPos below = pos.below();
            for (int i = 0; i < 8 && mc.level.getBlockState(below).isAir(); i++) {
                below = below.below();
            }
            if (mc.level.getBlockState(below).isAir() || below.equals(pos.below())) continue;
            float[] c = glass.getColor().getTextureDiffuseColors();
            int color = ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
            glints.add(new Glint(below.getX(), below.getY() + 1.005, below.getZ(), color));
            if (glints.size() >= 100) break;
        }
    }

    private static void onHit(PlayerInteractEvent.LeftClickBlock e) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.EMBERS.on || mc.level == null || e.getEntity() != mc.player) return;
        BlockPos pos = e.getPos();
        // Горит сам блок или огонь сверху на нём
        if (!mc.level.getBlockState(pos).is(BlockTags.FIRE)
                && !mc.level.getBlockState(pos.above()).is(BlockTags.FIRE)) return;
        RandomSource random = mc.level.random;
        for (int i = 0; i < 8; i++) {
            mc.level.addParticle(ParticleTypes.LAVA, pos.getX() + random.nextDouble(),
                    pos.getY() + 1.1, pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }

    private static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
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

        if (Feature.GLASS_LIGHT.on && !glints.isEmpty()) {
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Glint g : glints) {
                vertex(b, m, g.x, g.y, g.z, g.color, 70);
                vertex(b, m, g.x, g.y, g.z + 1, g.color, 70);
                vertex(b, m, g.x + 1, g.y, g.z + 1, g.color, 70);
                vertex(b, m, g.x + 1, g.y, g.z, g.color, 70);
            }
            Tesselator.getInstance().end();
        }

        if (Feature.RIPPLE.on) {
            for (Ripple r : ripples) {
                float progress = Math.min(1, (r.age + e.getPartialTick()) / RIPPLE_LIFE);
                double radius = 0.3 + progress * 1.1;
                int alpha = (int) (120 * (1 - progress));
                BufferBuilder b = Tesselator.getInstance().getBuilder();
                b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
                for (int i = 0; i <= 40; i++) {
                    double a = Math.PI * 2 * i / 40;
                    double cos = Math.cos(a);
                    double sin = Math.sin(a);
                    vertex(b, m, r.pos.x + cos * radius, r.pos.y, r.pos.z + sin * radius, 0xDDF4FF, alpha);
                    vertex(b, m, r.pos.x + cos * (radius - 0.08), r.pos.y, r.pos.z + sin * (radius - 0.08), 0xDDF4FF, 0);
                }
                Tesselator.getInstance().end();
            }
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static void vertex(BufferBuilder b, Matrix4f m, double x, double y, double z, int color, int alpha) {
        b.vertex(m, (float) x, (float) y, (float) z)
                .color((color >> 16) & 255, (color >> 8) & 255, color & 255, alpha)
                .endVertex();
    }
}
