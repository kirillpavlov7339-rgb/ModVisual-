package com.example.visuals;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("visuals")
public class VisualsMod {
    public VisualsMod() {
        // Мод только клиентский: на выделенном сервере ничего не делает
        if (FMLEnvironment.dist == Dist.CLIENT) VisualsClient.init();
    }
}
