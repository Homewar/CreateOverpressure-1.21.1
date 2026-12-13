package com.hwmods.overpressure.mixin;

import com.hwmods.overpressure.DrillLightBlock;
import com.hwmods.overpressure.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Feed one dynamic light to packs using Iris' heldBlockLightValue uniform. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.IdMapUniforms$HeldItemSupplier", remap = false)
public abstract class IrisHelmetLightMixin {
    @Shadow @Final private InteractionHand hand;

    @Inject(method = "getLightValue()I", at = @At("RETURN"), cancellable = true, require = 0)
    private void overpressure$helmetLight(CallbackInfoReturnable<Integer> result) {
        if (hand != InteractionHand.MAIN_HAND) return;
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.getCameraEntity() != player || !player.isAlive() || player.isSpectator()
                || !player.getItemBySlot(EquipmentSlot.HEAD).is(ModBlocks.ABYSSAL_HELMET.get())) return;
        if (client.hasSingleplayerServer()) DrillLightBlock.markShaderLight(player);
        result.setReturnValue(Math.max(result.getReturnValueI(), DrillLightBlock.LIGHT_LEVEL));
    }
}
