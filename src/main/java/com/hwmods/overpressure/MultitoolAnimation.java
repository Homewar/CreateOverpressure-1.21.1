package com.hwmods.overpressure;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.model.CompositeModel;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

public final class MultitoolAnimation implements IClientItemExtensions {
    static final ModelResourceLocation CHAIN_TOOTH = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "item/chain_tooth"));
    private static double phase;
    private static double step;
    private static int coastTicks;
    private static int cuttingTicks;
    private static float previousPose;
    private static float miningPose;
    private static ItemStack activeTool = ItemStack.EMPTY;
    private static PneumaticMultitoolItem.Attachment activeHead = PneumaticMultitoolItem.Attachment.NONE;

    private MultitoolAnimation() {}

    static void registerHandPose(RegisterClientExtensionsEvent event) {
        event.registerItem(new MultitoolAnimation(), ModBlocks.COPPER_MULTITOOL_CORE.get(),
                ModBlocks.IRON_MULTITOOL_CORE.get(), ModBlocks.PNEUMATIC_MULTITOOL_CORE.get(),
                ModBlocks.DIAMOND_MULTITOOL_CORE.get(), ModBlocks.NETHERITE_MULTITOOL_CORE.get());
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
            float partialTick, float equipProgress, float swingProgress) {
        if (arm != player.getMainArm() || stack != activeTool || previousPose == 0 && miningPose == 0) {
            return false;
        }
        float progress = Mth.lerp(partialTick, previousPose, miningPose);
        float blend = progress * progress * (3 - 2 * progress);
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        boolean saw = activeHead == PneumaticMultitoolItem.Attachment.SAW;
        // Start at the vanilla hand offset. Turn the cutting edge across the view
        // while keeping the housing below the crosshair and the hose on the grip.
        pose.translate(side * (0.56F - 0.08F * blend), -0.52F - 0.6F * equipProgress + 0.09F * blend,
                -0.72F - 0.12F * blend);
        pose.mulPose(Axis.YP.rotationDegrees(side * (saw ? 35 : 29) * blend));
        pose.mulPose(Axis.XP.rotationDegrees((saw ? -1 : 0) * blend));
        pose.mulPose(Axis.ZP.rotationDegrees(side * (saw ? -12 : -6) * blend));
        return true;
    }

    static void tick(Minecraft client) {
        ItemStack held = client.player == null ? ItemStack.EMPTY : client.player.getMainHandItem();
        if (PneumaticMultitoolItem.from(held) == null || client.level == null) {
            activeTool = ItemStack.EMPTY;
            previousPose = miningPose = 0;
            step = 0;
            coastTicks = 0;
            cuttingTicks = 0;
            return;
        }
        var head = PneumaticMultitoolItem.selected(held);
        if (held.getItem() != activeTool.getItem() || head != activeHead) {
            previousPose = miningPose = 0;
            step = 0;
            phase = 0;
            coastTicks = 0;
            cuttingTicks = 0;
        }
        activeTool = held;
        activeHead = head;
        phase = (phase + step) % 1.0;
        if (client.screen == null && head != PneumaticMultitoolItem.Attachment.NONE
                && client.options.keyAttack.isDown()) {
            coastTicks = 3;
            if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && held.getDestroySpeed(client.level.getBlockState(hit.getBlockPos())) > 1.0F) {
                // Keep the faster speed across short gaps between instantly broken blocks.
                cuttingTicks = 3;
            } else {
                cuttingTicks = Math.max(0, cuttingTicks - 1);
            }
        } else if (coastTicks > 0) {
            coastTicks--;
            cuttingTicks = 0;
        }
        previousPose = miningPose;
        miningPose = Mth.clamp(miningPose + (coastTicks > 0 ? 0.5F : -0.25F), 0, 1);
        double rate = 0.035 + PneumaticMultitoolItem.speedSetting(held) * 0.0007;
        boolean saw = head == PneumaticMultitoolItem.Attachment.SAW;
        double idleMultiplier = saw ? 3.0 : 0.4;
        double cuttingMultiplier = saw ? 15.0 : 1.35;
        step = coastTicks == 0 ? 0 : rate * (cuttingTicks > 0 ? cuttingMultiplier : idleMultiplier);
    }

    public static boolean renderMovingPart(ItemRenderer renderer, BakedModel model, BakedModel pass, ItemStack stack,
            ItemDisplayContext context, boolean mirror, int light, int overlay, PoseStack pose, VertexConsumer buffer) {
        if (step == 0 || !(model instanceof CompositeModel.Baked composite) || composite.getPart("moving") != pass
                || stack != activeTool || !(context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        double turn = phase + step * client.getTimer().getGameTimeDeltaPartialTick(false);
        if (activeHead == PneumaticMultitoolItem.Attachment.DRILL) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0);
            pose.mulPose(Axis.ZP.rotationDegrees((float) turn * (mirror ? -360 : 360)));
            pose.translate(-0.5, -0.5, 0);
            renderer.renderModelLists(mirror ? new MirroredMultitoolModel(pass) : pass, stack, light, overlay, pose, buffer);
            pose.popPose();
            return true;
        }
        if (activeHead != PneumaticMultitoolItem.Attachment.SAW) return false;
        BakedModel tooth = client.getModelManager().getModel(CHAIN_TOOTH);
        if (mirror) tooth = new MirroredMultitoolModel(tooth);
        renderChain(renderer, tooth, stack, light, overlay, pose, buffer, turn);
        return true;
    }

    // Model pixels after the assembled saw's 180 degree Y rotation.
    private static void renderChain(ItemRenderer renderer, BakedModel tooth, ItemStack stack, int light, int overlay,
            PoseStack pose, VertexConsumer buffer, double turn) {
        double radius = 2.8;
        double straight = 8;
        double arc = Math.PI * radius;
        double length = 2 * straight + arc;
        double pitch = length / 12;
        for (int i = 0; i < 12; i++) {
            double distance = (i + turn % 1) * pitch;
            double angle = Math.clamp((distance - straight) / radius, 0, Math.PI);
            double z = distance < straight ? distance : straight + radius * Math.sin(angle)
                    - Math.max(0, distance - straight - arc);
            double y = 7.475 + radius * Math.cos(angle);
            pose.pushPose();
            pose.translate(0.5, y / 16, (22.75 + z) / 16);
            pose.mulPose(Axis.XP.rotation((float) angle));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(-0.5, -10.275 / 16, -8.325 / 16);
            renderer.renderModelLists(tooth, stack, light, overlay, pose, buffer);
            pose.popPose();
        }
    }
}
