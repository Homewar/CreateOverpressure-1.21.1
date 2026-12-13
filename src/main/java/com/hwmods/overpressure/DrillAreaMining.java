package com.hwmods.overpressure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class DrillAreaMining {
    private DrillAreaMining() {}

    public static void afterBreak(ServerPlayer player, BlockPos center, BlockState original, Direction face) {
        ItemStack tool = player.getMainHandItem();
        var item = PneumaticMultitoolItem.from(tool);
        if (item == null || face == null || player.isShiftKeyDown()
                || PneumaticMultitoolItem.selected(tool) != PneumaticMultitoolItem.Attachment.DRILL
                || !PneumaticMultitoolItem.hasDrillModule(tool, DrillModule.AREA_MINING)) {
            return;
        }
        var level = player.serverLevel();
        float hardness = original.getDestroySpeed(level, center);
        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                if (first == 0 && second == 0) continue;
                BlockPos pos = switch (face.getAxis()) {
                    case X -> center.offset(0, first, second);
                    case Y -> center.offset(first, 0, second);
                    case Z -> center.offset(first, second, 0);
                };
                if (!level.hasChunkAt(pos) || !player.canInteractWithBlock(pos, 1.0)) continue;
                BlockState state = level.getBlockState(pos);
                float strength = state.getDestroySpeed(level, pos);
                if (state.isAir() || strength < 0 || strength > Math.max(1, hardness) * 3
                        || !item.isCorrectToolForDrops(tool, state)) {
                    continue;
                }
                if (!item.canAttackBlock(state, level, pos, player)) return;
                player.gameMode.destroyBlock(pos);
            }
        }
    }
}
