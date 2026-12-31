package com.example.visuals;

import com.example.visuals.Settings.Feature;
import com.example.visuals.Settings.Param;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;

/** Эффекты мира, камеры и экрана. */
public class Effects {
    private static final KeyMapping ZOOM = new KeyMapping("Плавный зум",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "Visuals");

    // Текущее и прошлое значения нужны для плавности между тиками
    private static float roll, prevRoll;
    private static float zoom = 1, prevZoom = 1;
    private static float shake, prevShake;

    public static void init() {
        var modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(ZOOM));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("vignette",
                (gui, g, partialTick, width, height) -> drawVignette(g, width, height)));

        MinecraftForge.EVENT_BUS.addListener(Effects::onTick);
        MinecraftForge.EVENT_BUS.addListener(Effects::onCamera);
        MinecraftForge.EVENT_BUS.addListener(Effects::onFov);
        MinecraftForge.EVENT_BUS.addListener(Effects::onSound);
    }

    private static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) return;

        prevRoll = roll;
        prevZoom = zoom;
        prevShake = shake;
        float targetRoll = Feature.TILT.on ? -mc.player.input.leftImpulse * Param.TILT_ANGLE.value : 0;
        roll += (targetRoll - roll) * 0.25f;
        float targetZoom = Feature.ZOOM.on && ZOOM.isDown() ? 1 / Param.ZOOM_LEVEL.value : 1;
        zoom += (targetZoom - zoom) * Param.ZOOM_SPEED.value;
        shake *= 0.85f;

        spawnParticles(mc);
    }

    // Проверяем случайные блоки вокруг игрока, чтобы не нагружать игру
    private static void spawnParticles(Minecraft mc) {
        if (!Feature.LEAVES.on && !Feature.STEAM.on) return;
        RandomSource random = mc.level.random;
        int attempts = (int) (1.5f * Param.WORLD_DENSITY.value);
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = mc.player.blockPosition().offset(
                    random.nextInt(25) - 12, random.nextInt(13) - 4, random.nextInt(25) - 12);
            BlockState state = mc.level.getBlockState(pos);
            double x = pos.getX() + random.nextDouble();
            double z = pos.getZ() + random.nextDouble();

            if (Feature.LEAVES.on && state.getBlock() instanceof LeavesBlock
                    && mc.level.getBlockState(pos.below()).isAir() && random.nextInt(4) == 0) {
                // Цвет частицы берётся от листвы с учётом биома
                mc.level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, state),
                        x, pos.getY() - 0.05, z, 0, 0, 0);
            }
            if (Feature.STEAM.on
                    && (state.is(Blocks.MAGMA_BLOCK) || state.getFluidState().is(FluidTags.LAVA))
                    && mc.level.isRainingAt(pos.above())) {
                mc.level.addParticle(ParticleTypes.CLOUD, x, pos.getY() + 1.05, z, 0, 0.03, 0);
            }
        }
    }

    private static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        float partial = (float) e.getPartialTick();
        if (Feature.TILT.on) {
            e.setRoll(e.getRoll() + Mth.lerp(partial, prevRoll, roll));
        }
        if (Feature.SHAKE.on) {
            float power = Mth.lerp(partial, prevShake, shake);
            if (power > 0.05f) {
                double time = System.nanoTime() / 1.0e9;
                e.setYaw(e.getYaw() + (float) Math.sin(time * 47) * power);
                e.setPitch(e.getPitch() + (float) Math.sin(time * 61) * power);
            }
        }
    }

    private static void onFov(ViewportEvent.ComputeFov e) {
        if (!Feature.ZOOM.on || !e.usedConfiguredFov()) return;
        e.setFOV(e.getFOV() * Mth.lerp((float) e.getPartialTick(), prevZoom, zoom));
    }

    // Взрывы определяем по их звуку
    private static void onSound(PlaySoundEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.SHAKE.on || mc.player == null || e.getSound() == null) return;
        if (!e.getSound().getLocation().getPath().equals("entity.generic.explode")) return;
        double distance = Math.sqrt(mc.player.distanceToSqr(
                e.getSound().getX(), e.getSound().getY(), e.getSound().getZ()));
        if (distance < 24) shake = Math.max(shake, (float) (Param.SHAKE_POWER.value * (1 - distance / 24)));
    }

    private static void drawVignette(GuiGraphics g, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.VIGNETTE.on || mc.player == null || mc.options.hideGui) return;
        float health = mc.player.getHealth() / mc.player.getMaxHealth();
        float limit = Param.VIGNETTE_HEALTH.value / 100;
        if (health >= limit) return;
        float strength = 1 - health / limit;

        // Набор рамок: чем ближе к краю, тем плотнее цвет
        for (int i = 0; i < 24; i++) {
            int alpha = (int) (strength * Param.VIGNETTE_ALPHA.value * (1 - i / 24f) * (1 - i / 24f));
            int color = (alpha << 24) | 0xAA0000;
            int o = i * 2;
            g.fill(o, o, width - o, o + 2, color);
            g.fill(o, height - o - 2, width - o, height - o, color);
            g.fill(o, o + 2, o + 2, height - o - 2, color);
            g.fill(width - o - 2, o + 2, width - o, height - o - 2, color);
        }
    }
}
