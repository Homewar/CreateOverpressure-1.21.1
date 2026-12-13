package com.hwmods.overpressure.mixin;

import com.hwmods.overpressure.PneumaticMultitoolItem;
import com.hwmods.overpressure.SawTreeFelling;
import com.hwmods.overpressure.DrillAreaMining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class MultitoolServerMiningMixin {
    @Shadow @Final protected ServerPlayer player;
    @Unique private BlockPos overpressure$cutPos;
    @Unique private Direction overpressure$cutFace;
    @Unique private boolean overpressure$areaMining;

    @Inject(method = "removeBlock", at = @At("RETURN"))
    private void overpressure$fellAfterCut(BlockPos pos, BlockState state, boolean canHarvest,
            CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && (canHarvest || player.isCreative())) {
            SawTreeFelling.afterCut(player, pos, state);
            if (!overpressure$areaMining && pos.equals(overpressure$cutPos)) {
                overpressure$areaMining = true;
                try {
                    DrillAreaMining.afterBreak(player, pos, state, overpressure$cutFace);
                } finally {
                    overpressure$areaMining = false;
                }
            }
        }
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void overpressure$blockUnpoweredMining(BlockPos pos, ServerboundPlayerActionPacket.Action action,
            Direction face, int maxBuildHeight, int sequence, CallbackInfo callback) {
        if (action != ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) {
            return;
        }
        var stack = player.getMainHandItem();
        var tool = PneumaticMultitoolItem.from(stack);
        var level = player.serverLevel();
        if (tool == null || !player.canInteractWithBlock(pos, 1.0)
                || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return;
        }
        PneumaticMultitoolItem.updateHeldPower(stack, player);
        if (!tool.canAttackBlock(level.getBlockState(pos), level, pos, player)) {
            callback.cancel();
            return;
        }
        overpressure$cutPos = pos.immutable();
        overpressure$cutFace = face;
    }
    @Redirect(method = "handleBlockBreakAction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z"))
    private boolean overpressure$useMiningProgress(ServerPlayerGameMode mode) {
        return mode.isCreative() && PneumaticMultitoolItem.from(player.getMainHandItem()) == null;
    }
}
