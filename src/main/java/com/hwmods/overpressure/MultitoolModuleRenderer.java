package com.hwmods.overpressure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.registries.DeferredItem;

public final class MultitoolModuleRenderer {
    private static final Mount[] MOUNTS = {
        new Mount(DrillModule.HEADLAMP, ModBlocks.DRILL_HEADLAMP, 7.5, 13.1, 12, 0.43),
        new Mount(DrillModule.VACUUM, ModBlocks.DRILL_VACUUM, 7.5, 2.8, 11.5, 0.44),
        new Mount(DrillModule.FILTERED_VACUUM, ModBlocks.DRILL_FILTERED_VACUUM, 7.5, 2.8, 11.5, 0.44),
        new Mount(DrillModule.RECEIVER, ModBlocks.DRILL_ADVANCED_RECEIVER, 7.5, 12.8, 6, 0.46),
        new Mount(DrillModule.CARGO_DOCK, ModBlocks.DRILL_CARGO_DOCK, 7.5, 2.2, 5, 0.43)
    };

    private MultitoolModuleRenderer() {}

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (Mount mount : MOUNTS) {
            event.register(mount.model());
        }
    }

    public static void render(ItemRenderer renderer, ItemStack stack, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, boolean mirror) {
        if (PneumaticMultitoolItem.from(stack) == null) return;
        var models = Minecraft.getInstance().getModelManager();
        for (Mount mount : MOUNTS) {
            if (!PneumaticMultitoolItem.hasDrillModule(stack, mount.module())) continue;
            var model = models.getModel(mount.model());
            pose.pushPose();
            pose.translate((mirror ? 16 - mount.x() : mount.x()) / 16, mount.y() / 16, mount.z() / 16);
            pose.scale((float) mount.scale(), (float) mount.scale(), (float) mount.scale());
            // The module fronts face -Z in their models; the tool's working end faces +Z.
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(-0.5, -0.5, -0.5);
            renderer.renderModelLists(mirror ? new MirroredMultitoolModel(model) : model, stack, light, overlay,
                    pose, buffers.getBuffer(Sheets.cutoutBlockSheet()));
            pose.popPose();
        }
    }

    private record Mount(DrillModule module, DeferredItem<?> item, double x, double y, double z, double scale) {
        ModelResourceLocation model() {
            return ModelResourceLocation.standalone(
                    ResourceLocation.fromNamespaceAndPath(item.getId().getNamespace(), "item/" + item.getId().getPath()));
        }
    }
}
