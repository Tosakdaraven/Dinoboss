package com.jason.dinoboss.client;

import com.jason.dinoboss.DinoBossMod;
import com.jason.dinoboss.client.model.TiranoModel;
import com.jason.dinoboss.client.renderer.TiranoRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DinoBossMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DinoBossMod.TIRANO_DE_PEDRA.get(), TiranoRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(TiranoModel.LAYER, TiranoModel::createBodyLayer);
    }
}
