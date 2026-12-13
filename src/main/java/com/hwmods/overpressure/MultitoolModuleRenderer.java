package com.hwmods.overpressure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.registries.DeferredItem;

public final class MultitoolModuleRenderer {
    private static final ModelResourceLocation STOCK_HOUSING = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(ModBlocks.DRILL_ADVANCED_RECEIVER.getId().getNamespace(),
                    "item/drill_stock_housing"));
    private static final Mount[] MOUNTS = {
        new Mount(DrillModule.HEADLAMP, ModBlocks.DRILL_HEADLAMP, 7.5, 13.1, 12, 0.43),
        new Mount(DrillModule.VACUUM, ModBlocks.DRILL_VACUUM, 7.625, 1.85, 10.5, 0.46),
        new Mount(DrillModule.FILTERED_VACUUM, ModBlocks.DRILL_FILTERED_VACUUM, 7.625, 1.85, 10.5, 0.46),
        new Mount(DrillModule.RECEIVER, ModBlocks.DRILL_ADVANCED_RECEIVER, 8, 8, 8, 1),
        new Mount(DrillModule.CARGO_DOCK, ModBlocks.DRILL_CARGO_DOCK, 7.625, 7.1, 1.29, 0.78)
    };

    private MultitoolModuleRenderer() {}

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(STOCK_HOUSING);
        for (Mount mount : MOUNTS) {
            event.register(mount.model());
        }
    }

    public static void render(ItemRenderer renderer, ItemStack stack, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, boolean mirror) {
        if (PneumaticMultitoolItem.from(stack) == null) return;
        var models = Minecraft.getInstance().getModelManager();
        for (Mount mount : MOUNTS) {
            boolean installed = PneumaticMultitoolItem.hasDrillModule(stack, mount.module());
            if (!installed && mount.module() != DrillModule.RECEIVER) continue;
            var model = models.getModel(installed ? mount.model() : STOCK_HOUSING);
            pose.pushPose();
            pose.translate((mirror ? 16 - mount.x() : mount.x()) / 16, mount.y() / 16, mount.z() / 16);
            pose.scale((float) mount.scale(), (float) mount.scale(), (float) mount.scale());
            // The dock opens toward the rear (-Z). Only front-facing modules need a half turn.
            if (mount.module() != DrillModule.RECEIVER && mount.module() != DrillModule.CARGO_DOCK) {
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
            pose.translate(-0.5, -0.5, -0.5);
            renderer.renderModelLists(mirror ? new MirroredMultitoolModel(model) : model, stack, light, overlay,
                    pose, buffers.getBuffer(Sheets.cutoutBlockSheet()));
            if (mount.module() == DrillModule.CARGO_DOCK) {
                renderStorage(renderer, stack, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    private static void renderStorage(ItemRenderer renderer, ItemStack tool, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        ItemStack cargo = PneumaticMultitoolItem.cargo(tool, level.registryAccess());
        if (cargo.isEmpty() || PneumaticMultitoolItem.from(cargo) != null) return;

        // Local dock coordinates. The back plate ends at Z = 9.1, the jaws are 7 pixels apart.
        pose.translate(0.5, 0.5, 5.8 / 16);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(6.6F / 16, 6.6F / 16, 6.6F / 16);
        renderer.renderStatic(cargo, ItemDisplayContext.NONE, light, overlay, pose, buffers, level, 0);
    }

    private record Mount(DrillModule module, DeferredItem<?> item, double x, double y, double z, double scale) {
        ModelResourceLocation model() {
            String suffix = module == DrillModule.RECEIVER ? "_mounted" : "";
            return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                    item.getId().getNamespace(), "item/" + item.getId().getPath() + suffix));
        }
    }
}
