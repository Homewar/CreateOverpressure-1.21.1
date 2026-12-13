package com.hwmods.overpressure;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.armor.BacktankUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3f;

@GameTestHolder(Overpressure.MODID)
@PrefixGameTestTemplate(false)
public class OxygenPillarGameTests {
    @GameTest(template = "routing_empty")
    public static void nearestPoweredPillarWinsEvenWithAnExtraRelay(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos near = helper.absolutePos(new BlockPos(12, 5, 20));
        BlockPos far = helper.absolutePos(new BlockPos(18, 5, 20));
        BlockPos isolated = helper.absolutePos(new BlockPos(3, 5, 20));
        BlockPos connector = new BlockPos(24, 5, 20);
        helper.assertTrue(OxygenPillarEntity.place(level, near, Direction.UP, false), "Place the nearest relay");
        helper.assertTrue(OxygenPillarEntity.place(level, far, Direction.UP, false), "Place the relay closest to the connector");
        helper.assertTrue(OxygenPillarEntity.place(level, isolated, Direction.UP, false), "Place an unpowered relay");
        helper.setBlock(connector, ModBlocks.PNEUMATIC_CONNECTOR.get());
        helper.setBlock(connector.south(), ModBlocks.CREATIVE_ITEM_PUMP.get().defaultBlockState()
                .setValue(ItemPumpBlock.FACING, Direction.NORTH));

        helper.runAfterDelay(10, () -> {
            Vec3 origin = Vec3.atCenterOf(near).add(1, 0, 0);
            var air = PneumaticAirNetwork.findPillarSupply(level, origin);
            var tool = PneumaticAirNetwork.findToolSupply(level, origin, MultitoolTier.DIAMOND.range());
            helper.assertTrue(air != null && air.entryPillar().blockPosition().equals(near),
                    "Breathing should use the nearest powered relay even if its route has an extra hop");
            helper.assertTrue(tool != null && tool.entryPillar() == air.entryPillar() && tool.connector() == air.connector(),
                    "The multitool should enter through the same relay even when the connector is in direct range");

            var beyondIsolated = PneumaticAirNetwork.findPillarSupply(level, Vec3.atCenterOf(isolated).add(2, 0, 0));
            helper.assertTrue(beyondIsolated != null && beyondIsolated.entryPillar() == air.entryPillar(),
                    "The closest relay should be skipped if it has no supply");
            var direct = PneumaticAirNetwork.findToolSupply(level, Vec3.atCenterOf(helper.absolutePos(connector)),
                    MultitoolTier.COPPER.range());
            helper.assertTrue(direct != null && direct.entryPillar() == null && direct.connector() == air.connector(),
                    "The multitool should still connect directly if no relay is in range");
            helper.succeed();
        });
    }

    @GameTest(template = "routing_empty")
    public static void wallPillarKeepsItsMountFace(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos wall = new BlockPos(3, 5, 3);
        helper.setBlock(wall, Blocks.STONE);
        Direction face = Direction.EAST;
        BlockPos pos = helper.absolutePos(wall.relative(face));
        helper.assertTrue(OxygenPillarEntity.place(level, pos, face, false), "The pillar should attach beside the wall");
        var pillar = level.getEntitiesOfClass(OxygenPillarEntity.class, new AABB(pos)).getFirst();
        var loaded = new OxygenPillarEntity(ModEntities.OXYGEN_PILLAR.get(), level);
        loaded.load(pillar.saveWithoutId(new CompoundTag()));
        helper.assertTrue(loaded.mountFace() == face, "The wall attachment must survive a save and load");

        for (Direction direction : Direction.values()) {
            var up = direction.getRotation().transform(new Vector3f(0, 1, 0));
            var normal = direction.getNormal();
            helper.assertTrue(up.distance(normal.getX(), normal.getY(), normal.getZ()) < 0.0001,
                    "The model and port must point away from " + direction + " mounts");
        }
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void divingSuitUsesPillarAir(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var tank = AllItems.COPPER_BACKTANK.asStack();
        player.setItemSlot(EquipmentSlot.HEAD, AllItems.COPPER_DIVING_HELMET.asStack());
        player.setItemSlot(EquipmentSlot.CHEST, tank);

        BlockPos water = new BlockPos(3, 6, 3);
        helper.setBlock(water, Blocks.WATER);
        BlockPos waterPos = helper.absolutePos(water);
        player.setPos(waterPos.getX() + 0.5, waterPos.getY() + 0.5 - player.getEyeHeight(), waterPos.getZ() + 0.5);
        var pillar = new OxygenPillarEntity(ModEntities.OXYGEN_PILLAR.get(), level);
        pillar.setPos(player.getX() + 2, player.getY(), player.getZ());
        level.addFreshEntity(pillar);

        helper.setBlock(water, Blocks.WATER);
        player.baseTick();
        tank.set(AllDataComponents.BACKTANK_AIR, 0);
        var standalone = NeoForge.EVENT_BUS.post(new LivingBreatheEvent(player, false, 1, 0));
        helper.assertTrue(!standalone.canBreathe(), "A standalone pillar should not supply air");

        BlockPos connector = new BlockPos(5, 5, 5);
        BlockPos pump = connector.south();
        helper.setBlock(connector, ModBlocks.PNEUMATIC_CONNECTOR.get());
        helper.setBlock(pump, ModBlocks.CREATIVE_ITEM_PUMP.get().defaultBlockState()
                .setValue(ItemPumpBlock.FACING, Direction.NORTH));

        // Allow the connector to refresh, then check on Create's consumption tick.
        long delay = 40 - Math.floorMod(level.getGameTime(), 20);
        helper.runAfterDelay(delay, () -> {
            helper.setBlock(water, Blocks.WATER);
            player.baseTick();
            helper.assertTrue(player.isEyeInFluidType(NeoForgeMod.WATER_TYPE.value()), "The player's helmet should be submerged");
            tank.set(AllDataComponents.BACKTANK_AIR, 60);
            var near = NeoForge.EVENT_BUS.post(new LivingBreatheEvent(player, false, 1, 0));
            helper.assertTrue(near.canBreathe() && BacktankUtil.getAir(tank) == 60, "The pillar should supply air without draining the tank");
            var supply = PneumaticAirNetwork.findPillarSupply(level, player.position());
            helper.assertTrue(supply != null && supply.entryPillar() == pillar,
                    "The breathing hose should use the pillar that leads to the pump");
            var distantPlayer = pillar.position().add(0.0, 0.0, -12.0);
            var gold = PneumaticAirNetwork.findToolSupply(level, distantPlayer, MultitoolTier.GOLD.range());
            var diamond = PneumaticAirNetwork.findToolSupply(level, distantPlayer, MultitoolTier.DIAMOND.range());
            helper.assertTrue((gold == null || gold.connector() != supply.connector())
                    && diamond != null && diamond.connector() == supply.connector(),
                    "A pillar 12 blocks away should reach diamond but not gold cores");

            tank.set(AllDataComponents.BACKTANK_AIR, 0);
            var empty = NeoForge.EVENT_BUS.post(new LivingBreatheEvent(player, false, 1, 0));
            helper.assertTrue(empty.canBreathe(), "A powered pillar should also supply an empty suit");

            player.setItemSlot(EquipmentSlot.HEAD, ModBlocks.ABYSSAL_HELMET.toStack());
            var helmet = NeoForge.EVENT_BUS.post(new LivingBreatheEvent(player, false, 1, 0));
            helper.assertTrue(helmet.canBreathe(), "The abyssal helmet should accept pillar air with an empty tank");

            helper.setBlock(pump, Blocks.AIR);
            tank.set(AllDataComponents.BACKTANK_AIR, 60);
            var disconnected = NeoForge.EVENT_BUS.post(new LivingBreatheEvent(player, false, 1, 0));
            helper.assertTrue(disconnected.canBreathe() && BacktankUtil.getAir(tank) == 59,
                    "Create should resume consuming air when the connected pump disappears");
            helper.succeed();
        });
    }
}
