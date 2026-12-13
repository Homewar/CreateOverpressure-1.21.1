package com.hwmods.overpressure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class PneumaticAirNetwork {
    private static final int LINK_RANGE = 8;
    private static final int LINK_RANGE_SQUARED = LINK_RANGE * LINK_RANGE;

    private PneumaticAirNetwork() {}

    static Supply findToolSupply(Level level, Vec3 origin, int range) {
        return findSupply(level, origin, range, true);
    }

    static Supply findPillarSupply(Level level, Vec3 origin) {
        return findSupply(level, origin, LINK_RANGE, false);
    }

    private static Supply findSupply(Level level, Vec3 origin, int entryRange, boolean forTool) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> discovered = new HashSet<>();
        int rangeSquared = entryRange * entryRange;
        var nearbyPillars = new ArrayList<>(level.getEntitiesOfClass(OxygenPillarEntity.class,
                new AABB(origin, origin).inflate(entryRange),
                pillar -> pillar.isAlive() && pillar.networkCenter().distanceToSqr(origin) <= rangeSquared));
        nearbyPillars.sort(Comparator
                .comparingDouble((OxygenPillarEntity pillar) -> pillar.networkCenter().distanceToSqr(origin))
                .thenComparing(OxygenPillarEntity::getUUID));
        for (OxygenPillarEntity pillar : nearbyPillars) {
            // Exhaust the closest pillar's connected network before considering another entry.
            enqueue(queue, discovered, pillar.blockPosition());
            var connector = findConnectedSupply(level, queue, discovered, forTool);
            if (connector != null) {
                return new Supply(connector, pillar);
            }
        }
        if (!forTool) {
            return null;
        }
        enqueueBlockLinks(level, origin, entryRange, false, queue, discovered);
        var connector = findConnectedSupply(level, queue, discovered, true);
        return connector == null ? null : new Supply(connector, null);
    }

    private static PneumaticConnectorBlockEntity findConnectedSupply(Level level, Queue<BlockPos> queue,
            Set<BlockPos> discovered, boolean forTool) {
        float bestSpeed = 0.0F;
        PneumaticConnectorBlockEntity supplier = null;
        while (!queue.isEmpty()) {
            BlockPos node = queue.remove();
            if (level.getBlockEntity(node) instanceof PneumaticConnectorBlockEntity connector) {
                float speed = forTool ? connector.getPotentialItemSpeed() : connector.getItemSpeed();
                if (speed > bestSpeed) {
                    bestSpeed = speed;
                    supplier = connector;
                }
            }
            for (OxygenPillarEntity relay : level.getEntitiesOfClass(OxygenPillarEntity.class,
                    new AABB(node).inflate(LINK_RANGE),
                    pillar -> pillar.isAlive() && node.distSqr(pillar.blockPosition()) <= LINK_RANGE_SQUARED)) {
                enqueue(queue, discovered, relay.blockPosition());
            }
            enqueueBlockLinks(level, Vec3.atCenterOf(node), LINK_RANGE, true, queue, discovered);
        }
        return supplier;
    }

    private static void enqueueBlockLinks(Level level, Vec3 origin, int radius, boolean includeLegacyPillars,
            Queue<BlockPos> queue, Set<BlockPos> discovered) {
        BlockPos min = BlockPos.containing(origin.subtract(radius, radius, radius));
        BlockPos max = BlockPos.containing(origin.add(radius, radius, radius));
        for (int cx = min.getX() >> 4; cx <= (max.getX() >> 4); cx++) {
            for (int cz = min.getZ() >> 4; cz <= (max.getZ() >> 4); cz++) {
                // Breathing checks run every tick, so never load chunks during the walk.
                var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                if (!includeLegacyPillars && chunk instanceof net.minecraft.world.level.chunk.LevelChunk fullChunk) {
                    for (var entry : fullChunk.getBlockEntities().entrySet()) {
                        if (entry.getValue() instanceof PneumaticConnectorBlockEntity
                                && Vec3.atCenterOf(entry.getKey()).distanceToSqr(origin) <= radius * radius) {
                            enqueue(queue, discovered, entry.getKey());
                        }
                    }
                    continue;
                }
                for (BlockPos neighbor : BlockPos.betweenClosed(
                        Math.max(min.getX(), cx << 4), min.getY(), Math.max(min.getZ(), cz << 4),
                        Math.min(max.getX(), (cx << 4) + 15), max.getY(), Math.min(max.getZ(), (cz << 4) + 15))) {
                    if (origin.distanceToSqr(neighbor.getX() + 0.5, neighbor.getY() + 0.5, neighbor.getZ() + 0.5) > radius * radius
                            || discovered.contains(neighbor)) {
                        continue;
                    }
                    var state = chunk.getBlockState(neighbor);
                    if (state.is(ModBlocks.PNEUMATIC_CONNECTOR.get())
                            || includeLegacyPillars && state.is(ModBlocks.OXYGEN_PILLAR.get())) {
                        enqueue(queue, discovered, neighbor);
                    }
                }
            }
        }
    }

    private static void enqueue(Queue<BlockPos> queue, Set<BlockPos> discovered, BlockPos pos) {
        BlockPos key = pos.immutable();
        if (discovered.add(key)) {
            queue.add(key);
        }
    }

    record Supply(PneumaticConnectorBlockEntity connector, OxygenPillarEntity entryPillar) {}

}
