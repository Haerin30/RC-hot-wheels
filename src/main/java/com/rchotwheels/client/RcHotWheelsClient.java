package com.rchotwheels.client;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.registry.ModBlockEntities;
import com.rchotwheels.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = RcHotWheelsMod.MODID, dist = Dist.CLIENT)
public class RcHotWheelsClient {
    public RcHotWheelsClient(IEventBus modEventBus) {
        modEventBus.addListener(this::registerLayerDefinitions);
        modEventBus.addListener(this::registerEntityRenderers);
        modEventBus.addListener(this::registerKeyMappings);
        modEventBus.addListener(this::registerGuiLayers);

        NeoForge.EVENT_BUS.register(RcClientController.class);
        NeoForge.EVENT_BUS.register(RcSoundManager.class);
        NeoForge.EVENT_BUS.register(CardUnboxAnimation.class);
    }

    private void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RcCarModel.LAYER_LOCATION, RcCarModel::createBodyLayer);
        event.registerLayerDefinition(RcMilitaryModel.LAYER_LOCATION, RcMilitaryModel::createBodyLayer);
        event.registerLayerDefinition(CardedDisplayModel.CARD_LAYER, CardedDisplayModel::createCardLayer);
        event.registerLayerDefinition(CardedDisplayModel.BLISTER_LAYER, CardedDisplayModel::createBlisterLayer);
    }

    private void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RC_CAR.get(), RcCarRenderer::new);
        event.registerEntityRenderer(ModEntities.RC_MILITARY.get(), RcMilitaryRenderer::new);
        event.registerEntityRenderer(ModEntities.RC_SHELL.get(), RcShellRenderer::new);
        event.registerEntityRenderer(ModEntities.CARDED_DISPLAY.get(), CardedDisplayRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.RC_GLASS_CASE.get(), RcGlassCaseRenderer::new);
    }

    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ModKeyMappings.TOGGLE_RC_CAMERA);
        event.register(ModKeyMappings.RECALL_RC_CAR);
    }

    private void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(RcHotWheelsMod.id("rc_hud"), RcHudOverlay::render);
    }
}
