package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.joml.Matrix4f;

import java.util.*;

/** Пыль, брызги, следы, кольца эффектов, верстак, иней и размытие. */
public class WorldExtras {
    private static class Print {
        final Vec3 pos;
        final float yaw;
        int age;
        Print(Vec3 pos, float yaw) { this.pos = pos; this.yaw = yaw; }
    }

    private static final List<Print> prints = new ArrayList<>();
    private static Set<Integer> wetItems = new HashSet<>();
    private static Vec3 lastPrint = Vec3.ZERO;
    private static boolean leftFoot;
    private static boolean blurLoaded;
    private static BlockPos table;

    public static void init() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("frost",
                (gui, g, partialTick, width, height) -> drawFrost(g, width, height)));
        MinecraftForge.EVENT_BUS.addListener(WorldExtras::onTick);
        MinecraftForge.EVENT_BUS.addListener(WorldExtras::onRender);
        MinecraftForge.EVENT_BUS.addListener(WorldExtras::onScreen);
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("heat",
                (gui, g, partialTick, width, height) -> drawHeat(g, width, height)));
    }

    private static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        updateBlur(mc);
        if (mc.player == null || mc.level == null) {
            prints.clear();
            wetItems.clear();
            table = null;
            return;
        }

        // Запоминаем верстак, на который смотрел игрок при открытии
        if (mc.player.containerMenu instanceof CraftingMenu) {
            if (table == null && mc.hitResult instanceof BlockHitResult hit
                    && mc.level.getBlockState(hit.getBlockPos()).is(Blocks.CRAFTING_TABLE)) {
                table = hit.getBlockPos();
            }
        } else {
            table = null;
        }

        if (mc.isPaused()) return;
        dust(mc);
        splashes(mc);
        footprints(mc);
    }

    private static void updateBlur(Minecraft mc) {
        boolean want = Feature.BLUR.on && mc.level != null
                && (mc.screen instanceof MenuScreen
                || mc.screen instanceof PauseScreen
                || mc.screen instanceof AbstractContainerScreen<?>);
        if (want && mc.gameRenderer.currentEffect() == null) {
            mc.gameRenderer.loadEffect(new ResourceLocation("shaders/post/blur.json"));
            blurLoaded = true;
        } else if (!want && blurLoaded) {
            mc.gameRenderer.shutdownEffect();
            blurLoaded = false;
        }
    }

    private static void dust(Minecraft mc) {
        if (!Feature.DUST.on || mc.level.canSeeSky(mc.player.blockPosition())
                || mc.player.getY() > 60) return;
        RandomSource random = mc.level.random;
        for (int i = 0; i < 20; i++) {
            BlockPos pos = mc.player.blockPosition().offset(
                    random.nextInt(13) - 6, random.nextInt(7) - 2, random.nextInt(13) - 6);
            // Пылинки видны только в освещённом воздухе
            int light = Math.max(mc.level.getBrightness(LightLayer.SKY, pos),
                    mc.level.getBrightness(LightLayer.BLOCK, pos));
            if (light >= 9 && mc.level.getBlockState(pos).isAir() && random.nextInt(3) == 0) {
                mc.level.addParticle(ParticleTypes.WHITE_ASH,
                        pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                        pos.getZ() + random.nextDouble(), 0, 0, 0);
            }
        }
    }

    private static void splashes(Minecraft mc) {
        if (!Feature.SPLASH.on) return;
        Set<Integer> now = new HashSet<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity) || !entity.isInWater()) continue;
            now.add(entity.getId());
            if (!wetItems.contains(entity.getId()) && entity.tickCount > 2) {
                for (int i = 0; i < 12; i++) {
                    mc.level.addParticle(ParticleTypes.SPLASH,
                            entity.getX() + (mc.level.random.nextDouble() - 0.5) * 0.6,
                            entity.getY() + 0.3,
                            entity.getZ() + (mc.level.random.nextDouble() - 0.5) * 0.6,
                            0, 0.1, 0);
                }
            }
        }
        wetItems = now;
    }

    private static void footprints(Minecraft mc) {
        prints.forEach(p -> p.age++);
        prints.removeIf(p -> p.age > Param.FOOTPRINT_LIFE.value * 20);
        if (!Feature.FOOTPRINTS.on || !mc.player.onGround()
                || mc.player.position().distanceTo(lastPrint) < 0.7) return;

        BlockState inside = mc.level.getBlockState(mc.player.blockPosition());
        BlockState below = mc.level.getBlockState(mc.player.getOnPos());
        boolean snowLayer = inside.is(Blocks.SNOW);
        if (!snowLayer && !below.is(BlockTags.SAND) && !below.is(Blocks.SNOW_BLOCK)) return;

        float yaw = (float) Math.toRadians(mc.player.getYRot());
        double side = leftFoot ? 0.14 : -0.14;
        leftFoot = !leftFoot;
        lastPrint = mc.player.position();
        prints.add(new Print(lastPrint.add(Math.cos(yaw) * side,
                snowLayer ? 0.14 : 0.01, Math.sin(yaw) * side), yaw));
    }

    private static void onRender(RenderLevelStageEvent e) {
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
        if (Feature.FOOTPRINTS.on) drawPrints(m);
        if (Feature.BUFFS.on) drawBuffs(m, mc, e.getPartialTick());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();

        if (Feature.CRAFT.on && table != null) drawCraft(pose, mc);
        pose.popPose();
    }

    private static void drawPrints(Matrix4f m) {
        if (prints.isEmpty()) return;
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Print p : prints) {
            int alpha = (int) (90 * Math.max(0, 1 - p.age / (Param.FOOTPRINT_LIFE.value * 20)));
            double fx = -Math.sin(p.yaw) * 0.16;
            double fz = Math.cos(p.yaw) * 0.16;
            double sx = Math.cos(p.yaw) * 0.09;
            double sz = Math.sin(p.yaw) * 0.09;
            double[][] corners = {{fx + sx, fz + sz}, {fx - sx, fz - sz}, {-fx - sx, -fz - sz}, {-fx + sx, -fz + sz}};
            for (double[] c : corners) {
                b.vertex(m, (float) (p.pos.x + c[0]), (float) p.pos.y, (float) (p.pos.z + c[1]))
                        .color(30, 25, 20, alpha).endVertex();
            }
        }
        Tesselator.getInstance().end();
    }

    // Кольца цвета активных эффектов вокруг игрока
    private static void drawBuffs(Matrix4f m, Minecraft mc, float partialTick) {
        if (mc.options.getCameraType().isFirstPerson() || mc.player.isInvisible()) return;
        Vec3 base = mc.player.getPosition(partialTick);
        int index = 0;
        for (MobEffectInstance effect : mc.player.getActiveEffects()) {
            int color = effect.getEffect().getColor();
            double y = base.y + 0.3 + index++ * 0.25;
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= 40; i++) {
                double a = Math.PI * 2 * i / 40;
                for (double r : new double[]{0.6, 0.52}) {
                    b.vertex(m, (float) (base.x + Math.cos(a) * r), (float) y, (float) (base.z + Math.sin(a) * r))
                            .color((color >> 16) & 255, (color >> 8) & 255, color & 255, 170).endVertex();
                }
            }
            Tesselator.getInstance().end();
        }
    }

    // Уменьшенные предметы из сетки крафта лежат на верстаке
    private static void drawCraft(PoseStack pose, Minecraft mc) {
        if (!(mc.player.containerMenu instanceof CraftingMenu menu)) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, table.above());
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = menu.getSlot(slot + 1).getItem();
            if (stack.isEmpty()) continue;
            pose.pushPose();
            pose.translate(table.getX() + 0.2 + (slot % 3) * 0.3, table.getY() + 1.02,
                    table.getZ() + 0.2 + (slot / 3) * 0.3);
            pose.scale(0.6f, 0.6f, 0.6f);
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GROUND, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
            pose.popPose();
        }
        buffers.endBatch();
    }

    // Мягкая пульсирующая рамка вокруг слота под курсором
    private static void onScreen(ScreenEvent.Render.Post e) {
        if (!Feature.SLOTS.on || !(e.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        var slot = screen.getSlotUnderMouse();
        if (slot == null) return;
        int x = screen.getGuiLeft() + slot.x - 2;
        int y = screen.getGuiTop() + slot.y - 2;
        int alpha = 160 + (int) (60 * Math.sin(System.currentTimeMillis() / 200.0));
        int color = (alpha << 24) | Settings.color();
        GuiGraphics g = e.getGuiGraphics();
        g.fill(x, y, x + 20, y + 1, color);
        g.fill(x, y + 19, x + 20, y + 20, color);
        g.fill(x, y + 1, x + 1, y + 19, color);
        g.fill(x + 19, y + 1, x + 20, y + 19, color);
    }

    // Тёплый колеблющийся оттенок снизу экрана (без искажения картинки)
    private static void drawHeat(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.HEAT.on || mc.player == null || mc.level == null || mc.options.hideGui) return;
        BlockPos pos = mc.player.blockPosition();
        boolean hot = mc.level.dimension() == Level.NETHER
                || (mc.level.getBiome(pos).value().getBaseTemperature() >= 1.5f
                && mc.level.getDayTime() % 24000 < 12500 && mc.level.canSeeSky(pos));
        if (!hot) return;
        int alpha = 35 + (int) (12 * Math.sin(System.currentTimeMillis() / 350.0));
        g.fillGradient(0, height / 2, width, height, 0x00FF8020, (alpha << 24) | 0xFF8020);
    }

    private static void drawFrost(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.FROST.on || mc.player == null || mc.options.hideGui) return;
        float frozen = mc.player.getPercentFrozen();
        if (frozen <= 0) return;
        for (int i = 0; i < 16; i++) {
            int alpha = (int) (frozen * 120 * (1 - i / 16f));
            int color = (alpha << 24) | 0xCCEEFF;
            int o = i * 2;
            g.fill(o, o, width - o, o + 2, color);
            g.fill(o, height - o - 2, width - o, height - o, color);
            g.fill(o, o + 2, o + 2, height - o - 2, color);
            g.fill(width - o - 2, o + 2, width - o, height - o - 2, color);
        }
    }
}
