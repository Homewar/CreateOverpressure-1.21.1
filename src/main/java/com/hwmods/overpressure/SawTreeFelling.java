package com.hwmods.overpressure;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

import com.hwmods.overpressure.mixin.TreeCutterTreeAccessor;
import com.simibubi.create.content.kinetics.saw.TreeCutter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class SawTreeFelling {
    private static final ThreadLocal<ServerPlayer> FELLING_PLAYER = new ThreadLocal<>();
    private static final int SEARCH_RADIUS = 12;

    private SawTreeFelling() {}

    static boolean isFelling(Player player) {
        return FELLING_PLAYER.get() == player;
    }

    public static void afterCut(ServerPlayer player, BlockPos cut, BlockState state) {
        var tool = player.getMainHandItem();
        if (FELLING_PLAYER.get() != null || !state.is(BlockTags.LOGS)
                || PneumaticMultitoolItem.from(tool) == null
                || PneumaticMultitoolItem.selected(tool) != PneumaticMultitoolItem.Attachment.SAW) {
            return;
        }

        ServerLevel level = player.serverLevel();
        Set<BlockPos> section = trunkSection(level, cut, state);
        // Create checks for logs still supporting the canopy. Look at the world
        // as it would be after the entire cross section has been cut.
        var tree = (TreeCutterTreeAccessor) TreeCutter.findTree(new TreeSearch(level, cut, section), cut, state);
        var leaves = tree.overpressure$getLeaves().stream()
                .filter(pos -> isNaturalLeaf(level.getBlockState(pos))).toList();
        if (leaves.isEmpty()) return;

        FELLING_PLAYER.set(player);
        try {
            // Use the ordinary server break path so protection and drop hooks run for each block.
            for (BlockPos pos : section) {
                if (!pos.equals(cut) && level.getBlockState(pos).is(state.getBlock())) {
                    if (!player.gameMode.destroyBlock(pos) || level.getBlockState(pos).is(state.getBlock())) {
                        return;
                    }
                }
            }
            for (BlockPos pos : tree.overpressure$getLogs()) {
                if (!pos.equals(cut) && level.getBlockState(pos).is(BlockTags.LOGS)) {
                    player.gameMode.destroyBlock(pos);
                }
            }
            for (BlockPos pos : leaves) {
                if (isNaturalLeaf(level.getBlockState(pos))) {
                    player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            FELLING_PLAYER.remove();
        }
    }

    static int trunkWidth(BlockGetter level, BlockPos cut, BlockState state) {
        return trunkSection(level, cut, state).size();
    }

    private static Set<BlockPos> trunkSection(BlockGetter level, BlockPos cut, BlockState state) {
        Set<BlockPos> section = new LinkedHashSet<>();
        section.add(cut);
        if (!isUprightLog(state, state) || !isUprightLog(level.getBlockState(cut.above()), state)) {
            return section;
        }
        var pending = new ArrayDeque<BlockPos>();
        pending.add(cut);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = pos.relative(side);
                if (section.contains(neighbor) || !withinHorizontalRange(cut, neighbor)
                        || level instanceof net.minecraft.world.level.Level world && !world.hasChunkAt(neighbor)) {
                    continue;
                }
                if (isUprightLog(level.getBlockState(neighbor), state)
                        && isUprightLog(level.getBlockState(neighbor.above()), state)) {
                    section.add(neighbor);
                    pending.add(neighbor);
                }
            }
        }
        return section;
    }

    private static boolean isUprightLog(BlockState candidate, BlockState origin) {
        return candidate.is(origin.getBlock()) && (!candidate.hasProperty(RotatedPillarBlock.AXIS)
                || candidate.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y);
    }

    private static boolean withinHorizontalRange(BlockPos cut, BlockPos pos) {
        return Math.abs(pos.getX() - cut.getX()) <= SEARCH_RADIUS && Math.abs(pos.getZ() - cut.getZ()) <= SEARCH_RADIUS;
    }

    private static boolean isNaturalLeaf(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT)
                && !state.getValue(LeavesBlock.PERSISTENT);
    }

    private record TreeSearch(ServerLevel level, BlockPos cut, Set<BlockPos> section) implements BlockGetter {
        @Override
        public BlockState getBlockState(BlockPos pos) {
            if (section.contains(pos) || !withinHorizontalRange(cut, pos)
                    || Math.abs(pos.getY() - cut.getY()) > 32 || !level.hasChunkAt(pos)) {
                return Blocks.AIR.defaultBlockState();
            }
            return level.getBlockState(pos);
        }

        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public FluidState getFluidState(BlockPos pos) { return Fluids.EMPTY.defaultFluidState(); }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }
}
