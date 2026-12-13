package com.hwmods.overpressure.mixin;

import com.hwmods.overpressure.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class AbyssalHelmetMixin {
    // At this point the armor model has received the wearer's current head pose.
    @Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;setPartVisibility(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V",
                    shift = At.Shift.AFTER), cancellable = true)
    private void overpressure$renderHelmet(PoseStack pose, MultiBufferSource buffers, LivingEntity wearer,
            EquipmentSlot slot, int light, HumanoidModel<?> model, float swing, float amount, float partialTick,
            float age, float yaw, float pitch, CallbackInfo callback) {
        if (slot != EquipmentSlot.HEAD) return;
        var helmet = wearer.getItemBySlot(slot);
        if (!helmet.is(ModBlocks.ABYSSAL_HELMET.get())) return;
        pose.pushPose();
        if (model.young) {
            pose.translate(0, 0.5, 0);
            pose.scale(0.75F, 0.75F, 0.75F);
        }
        model.head.translateAndRotate(pose);
        pose.translate(0, -0.25, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(180));
        Minecraft.getInstance().getItemRenderer().renderStatic(helmet, ItemDisplayContext.NONE,
                light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, buffers,
                wearer.level(), wearer.getId());
        pose.popPose();
        callback.cancel();
    }
}
