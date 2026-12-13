package com.hwmods.overpressure;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A shared temporary light for the diving helmet and multitool lamp. */
public final class DrillLightBlock extends LightBlock {
    private static final int CHECK_INTERVAL = 2;
    private static final int HANDOFF_TICKS = 4;
    private static final double ANCHOR_MARGIN = 0.20;
    public static final int LIGHT_LEVEL = 14;
    private static volatile java.util.UUID shaderPlayer;
    private static volatile long shaderLightUntil;

    // Only the integrated server shares this state. Expire it when the pack stops polling the uniform.
    public static void markShaderLight(Player player) {
        shaderPlayer = player.getUUID();
        shaderLightUntil = System.nanoTime() + 1_000_000_000L;
    }
    private static final int UPDATE_LIGHT = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;
    private static final Map<Player, LightAnchor> ANCHORS = new WeakHashMap<>();

    public DrillLightBlock(Properties properties) {
        super(properties);
    }

    static void updateLight(ServerLevel level, Player player) {
        LightAnchor anchor = ANCHORS.get(player);
        BlockPos current = anchor != null && anchor.level() == level ? anchor.current() : null;
        BlockPos pos = hasHeadlamp(player) ? lightPosition(level, player, current) : null;
        if (pos == null) {
            ANCHORS.remove(player);
            return;
        }
        DrillLightBlock light = ModBlocks.DRILL_LIGHT.get();
        BlockState previous = level.getBlockState(pos);
        if (!previous.is(light)) {
            BlockState lit = light.defaultBlockState().setValue(LEVEL, LIGHT_LEVEL)
                    .setValue(WATERLOGGED, previous.is(Blocks.WATER));
            if (!level.setBlock(pos, lit, UPDATE_LIGHT)) {
                return;
            }
        }
        if (!pos.equals(current)) {
            // Let the new source propagate before the nearby old source goes out.
            BlockPos fading = current != null && pos.distSqr(current) <= 4.0 ? current : null;
            ANCHORS.put(player, new LightAnchor(level, pos, fading, level.getGameTime() + HANDOFF_TICKS));
        }
    }

    private static boolean hasHeadlamp(Player player) {
        if (player.getUUID().equals(shaderPlayer) && System.nanoTime() < shaderLightUntil
                && player.getItemBySlot(EquipmentSlot.HEAD).is(ModBlocks.ABYSSAL_HELMET.get())
                && player.level().getServer().getPlayerCount() == 1) return false;
        return player.isAlive() && !player.isSpectator()
                && (player.getItemBySlot(EquipmentSlot.HEAD).is(ModBlocks.ABYSSAL_HELMET.get())
                || PneumaticMultitoolItem.hasActiveDrillModule(player.getMainHandItem(), DrillModule.HEADLAMP)
                || PneumaticMultitoolItem.hasActiveDrillModule(player.getOffhandItem(), DrillModule.HEADLAMP));
    }

    private static BlockPos lightPosition(ServerLevel level, Player player, BlockPos current) {
        Vec3 eyePosition = player.getEyePosition();
        BlockPos eye = BlockPos.containing(eyePosition);
        boolean eyeCanHoldLight = canHoldLight(level, eye);
        Vec3 preferredPoint = eyeCanHoldLight ? eyePosition : player.position();
        if (current != null && new AABB(current).inflate(ANCHOR_MARGIN).contains(preferredPoint)
                && canHoldLight(level, current)) {
            return current;
        }
        if (eyeCanHoldLight) {
            return eye;
        }
        BlockPos feet = player.blockPosition();
        return canHoldLight(level, feet) ? feet : null;
    }

    private static boolean canHoldLight(ServerLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.is(ModBlocks.DRILL_LIGHT.get()) || state.isAir()
                || state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        super.onPlace(state, level, pos, previous, moved);
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, CHECK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        long now = level.getGameTime();
        for (var entry : ANCHORS.entrySet()) {
            Player player = entry.getKey();
            LightAnchor anchor = entry.getValue();
            if (anchor.level() == level && player.level() == level && player.distanceToSqr(pos.getCenter()) < 16.0
                    && (pos.equals(anchor.current()) || now < anchor.handoffUntil() && pos.equals(anchor.fading()))
                    && hasHeadlamp(player)) {
                level.scheduleTick(pos, this, CHECK_INTERVAL);
                return;
            }
        }
        level.setBlock(pos, state.getFluidState().createLegacyBlock(), UPDATE_LIGHT);
    }

    private record LightAnchor(ServerLevel level, BlockPos current, BlockPos fading, long handoffUntil) {}
}
