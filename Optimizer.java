package com.example.visuals;

import com.example.visuals.Settings.Feature;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Оптимизация: временно снижает настройки графики и отключает тяжёлые эффекты мода.
 * Прежние значения хранятся в файле, поэтому восстанавливаются и после перезапуска.
 */
public class Optimizer {
    private static final Feature[] HEAVY = {
            Feature.LEAVES, Feature.STEAM, Feature.DUST, Feature.SMOKE, Feature.GLASS_LIGHT, Feature.BLUR};

    private static Path backup() { return FMLPaths.CONFIGDIR.get().resolve("visuals-boost.properties"); }

    public static void init() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) return;
            // Файл с копией настроек означает, что оптимизация уже применена
            boolean applied = Files.exists(backup());
            if (Feature.BOOST.on == applied) return;
            try {
                if (Feature.BOOST.on) apply(); else restore();
            } catch (IOException | RuntimeException ex) {
                System.err.println("[visuals] Оптимизация не сработала: " + ex.getMessage());
                Feature.BOOST.on = applied;
            }
        });
    }

    private static void apply() throws IOException {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        Properties p = new Properties();
        p.setProperty("distance", Integer.toString(o.renderDistance().get()));
        p.setProperty("simulation", Integer.toString(o.simulationDistance().get()));
        p.setProperty("graphics", o.graphicsMode().get().name());
        p.setProperty("clouds", o.cloudStatus().get().name());
        p.setProperty("particles", o.particles().get().name());
        p.setProperty("shadows", Boolean.toString(o.entityShadows().get()));
        p.setProperty("ao", Boolean.toString(o.ambientOcclusion().get()));
        p.setProperty("blend", Integer.toString(o.biomeBlendRadius().get()));
        p.setProperty("entities", Double.toString(o.entityDistanceScaling().get()));
        for (Feature f : HEAVY) p.setProperty(f.name(), Boolean.toString(f.on));
        // Сначала сохраняем копию, потом что-то меняем
        try (var out = Files.newOutputStream(backup())) {
            p.store(out, "Settings before boost");
        }

        o.renderDistance().set(Math.min(o.renderDistance().get(), 8));
        o.simulationDistance().set(Math.min(o.simulationDistance().get(), 5));
        o.graphicsMode().set(GraphicsStatus.FAST);
        o.cloudStatus().set(CloudStatus.OFF);
        if (o.particles().get() == ParticleStatus.ALL) o.particles().set(ParticleStatus.DECREASED);
        o.entityShadows().set(false);
        o.ambientOcclusion().set(false);
        o.biomeBlendRadius().set(0);
        o.entityDistanceScaling().set(Math.min(o.entityDistanceScaling().get(), 0.75));
        for (Feature f : HEAVY) f.on = false;
        finish(mc);
    }

    private static void restore() throws IOException {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        Properties p = new Properties();
        try (var in = Files.newInputStream(backup())) {
            p.load(in);
        }
        o.renderDistance().set(Integer.parseInt(p.getProperty("distance")));
        o.simulationDistance().set(Integer.parseInt(p.getProperty("simulation")));
        o.graphicsMode().set(GraphicsStatus.valueOf(p.getProperty("graphics")));
        o.cloudStatus().set(CloudStatus.valueOf(p.getProperty("clouds")));
        o.particles().set(ParticleStatus.valueOf(p.getProperty("particles")));
        o.entityShadows().set(Boolean.parseBoolean(p.getProperty("shadows")));
        o.ambientOcclusion().set(Boolean.parseBoolean(p.getProperty("ao")));
        o.biomeBlendRadius().set(Integer.parseInt(p.getProperty("blend")));
        o.entityDistanceScaling().set(Double.parseDouble(p.getProperty("entities")));
        for (Feature f : HEAVY) f.on = Boolean.parseBoolean(p.getProperty(f.name()));
        Files.delete(backup());
        finish(mc);
    }

    private static void finish(Minecraft mc) {
        mc.options.save();
        if (mc.level != null) mc.levelRenderer.allChanged();
        Settings.save();
    }
}
