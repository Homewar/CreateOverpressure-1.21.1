package com.hwmods.overpressure;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = Overpressure.MODID, dist = Dist.CLIENT)
public class OverpressureClient {
    public static final ModelResourceLocation GLOWING_PILLAR_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "block/glowing_oxygen_pillar"));
    public static final ModelResourceLocation PNEUMATIC_CAPSULE_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "entity/capsule/pneumo_capsule")
    );
    public static final ModelResourceLocation DEVIDER_BLOCK_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "block/devider/divider")
    );
    public static final ModelResourceLocation DEVIDER_MERGE_BLOCK_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "block/devider/divider_merge")
    );
    public static final ModelResourceLocation FILTER_PIPE_BLOCK_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "block/filter_pipe/filter_pipe")
    );
    public OverpressureClient(IEventBus modBus, ModContainer container) {
        ItemPumpRenderer.init();
        CurvaturePneumaticTubeRenderer.init();
        com.hwmods.overpressure.tube.TubeSectionRenderer.init();
        modBus.addListener(OverpressureClient::onClientSetup);
        modBus.addListener(OverpressureClient::registerRenderers);
        modBus.addListener(OverpressureClient::registerMenus);
        modBus.addListener(MultitoolAnimation::registerHandPose);
        modBus.addListener(OverpressureClient::registerAdditionalModels);
        modBus.addListener(OverpressureClient::modifyBakedModels);
        modBus.addListener(OverpressureClient::registerParticleProviders);
        modBus.addListener(OverpressureClient::registerTubeColors);

        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    static void registerTubeColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null
                        && level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube
                        ? 0xFF000000 | tube.getTubeColor() : -1,
                ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.CURVATURE_PNEUMATIC_TUBE.get(),
                ModBlocks.ANDESITE_ENCASED_PNEUMATIC_TUBE.get(), ModBlocks.BRASS_ENCASED_PNEUMATIC_TUBE.get(),
                ModBlocks.COPPER_ENCASED_PNEUMATIC_TUBE.get());
    }

    static void onClientSetup(FMLClientSetupEvent event) {
        // Register our Ponder scenes before Ponder compiles them at mod load complete.
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new OverpressurePonderPlugin());

    }

    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.OXYGEN_PILLAR.get(), OxygenPillarRenderer::new);
        event.registerBlockEntityRenderer(
                ModBlockEntities.PNEUMATIC_TUBE.get(),
                PneumaticTubeRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.CURVATURE_PNEUMATIC_TUBE.get(),
                CurvaturePneumaticTubeRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.PNEUMATIC_CONNECTION.get(),
                PneumaticConnectionRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.ITEM_PUMP.get(),
                ItemPumpRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.DEVIDER.get(),
                DeviderRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.FILTER_PIPE.get(),
                FilterPipeRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.VALVE.get(),
                PneumaticTubeRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.CLOG_SENSOR.get(),
                PneumaticTubeRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.CAPSULE_PORT.get(),
                CapsulePortRenderer::new
        );
        event.registerBlockEntityRenderer(
                ModBlockEntities.GRIND_RAIL.get(),
                GrindRailRenderer::new
        );
    }

    static void registerMenus(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(DrillSettingsMenu.TYPE.get(), MultitoolRadialScreen::new);
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        MultitoolModuleRenderer.registerModels(event);
        event.register(MultitoolAnimation.CHAIN_TOOTH);
        event.register(GLOWING_PILLAR_MODEL);
        event.register(PNEUMATIC_CAPSULE_MODEL);
        event.register(DEVIDER_BLOCK_MODEL);
        event.register(DEVIDER_MERGE_BLOCK_MODEL);
        event.register(FILTER_PIPE_BLOCK_MODEL);
    }

    static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticleTypes.WHITE_SPLASH.get(), WhiteSplashParticle.Provider::new);
    }

    static void modifyBakedModels(ModelEvent.ModifyBakingResult event) {
        event.getModels().replaceAll((location, model) -> {
            if (isPneumaticTubeModel(location)) {
                return new PneumaticTubeBracketedModel(model);
            }
            if (isCapsulePortModel(location)) {
                return new CapsulePortBakedModel(model);
            }
            return model;
        });
    }

    private static boolean isPneumaticTubeModel(ModelResourceLocation location) {
        return location.id().getNamespace().equals(Overpressure.MODID)
                && (location.id().getPath().equals("pneumatic_tube")
                || location.id().getPath().endsWith("_encased_pneumatic_tube"));
    }

    private static boolean isCapsulePortModel(ModelResourceLocation location) {
        return location.id().getNamespace().equals(Overpressure.MODID)
                && location.id().getPath().equals("capsule_port");
    }
}
