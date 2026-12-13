package com.hwmods.overpressure.mixin;

import com.hwmods.overpressure.PneumaticMultitoolItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MultitoolSawAttackMixin {
    @Shadow
    private boolean startAttack() {
        throw new AssertionError();
    }

    @Inject(method = "continueAttack", at = @At("TAIL"))
    private void overpressure$repeatSawAttack(boolean leftClick, CallbackInfo callback) {
        if (!leftClick) return;
        Minecraft client = (Minecraft) (Object) this;
        var player = client.player;
        if (player == null || player.isSpectator() || player.isUsingItem()
                || !(client.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()
                || player.getAttackStrengthScale(0.5F) < 1.0F) {
            return;
        }
        var held = player.getMainHandItem();
        if (PneumaticMultitoolItem.from(held) != null
                && PneumaticMultitoolItem.selected(held) == PneumaticMultitoolItem.Attachment.SAW) {
            startAttack();
        }
    }
}
