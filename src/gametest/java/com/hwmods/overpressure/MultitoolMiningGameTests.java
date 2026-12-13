package com.hwmods.overpressure;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Overpressure.MODID)
@PrefixGameTestTemplate(false)
public class MultitoolMiningGameTests {
    @GameTest(template = "routing_empty")
    public static void expanderMinesOnlyTheSelectedPlane(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AreaTest"));
        var tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        CustomData.update(DataComponents.CUSTOM_DATA, tool, root -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean("DrillInstalled", true);
            data.putInt("DrillModules", DrillModule.AREA_MINING.bit());
            data.putInt("ReserveBlocks", 16);
            root.put("OverpressureMultitool", data);
        });
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var center = helper.absolutePos(new BlockPos(10, 5, 10));
        player.setPos(center.getX() + 0.5, center.getY(), center.getZ() - 2);
        for (var face : new net.minecraft.core.Direction[] {
                net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.UP, net.minecraft.core.Direction.EAST}) {
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        level.setBlockAndUpdate(center.offset(x, y, z), Blocks.STONE.defaultBlockState());
                    }
                }
            }
            level.removeBlock(center, false);
            DrillAreaMining.afterBreak(player, center, Blocks.STONE.defaultBlockState(), face);
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        boolean inPlane = switch (face.getAxis()) {
                            case X -> x == 0;
                            case Y -> y == 0;
                            case Z -> z == 0;
                        };
                        helper.assertTrue(level.getBlockState(center.offset(x, y, z)).isAir() == inPlane,
                                "The expander should remove exactly the selected 3x3 plane");
                    }
                }
            }
            CustomData.update(DataComponents.CUSTOM_DATA, tool,
                    root -> root.getCompound("OverpressureMultitool").putInt("ReserveBlocks", 16));
        }
        player.setShiftKeyDown(true);
        level.setBlockAndUpdate(center.east(), Blocks.STONE.defaultBlockState());
        DrillAreaMining.afterBreak(player, center, Blocks.STONE.defaultBlockState(), net.minecraft.core.Direction.UP);
        helper.assertTrue(level.getBlockState(center.east()).is(Blocks.STONE), "Sneaking should keep adjacent blocks");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void sawFellsTreeAfterSlowCut(GameTestHelper helper) {
        BlockPos base = new BlockPos(10, 5, 10);
        BlockPos beam = base.east(4);
        BlockPos thickBase = base.south(8);
        for (int height = 0; height < 4; height++) {
            helper.setBlock(base.above(height), Blocks.OAK_LOG);
        }
        helper.setBlock(base.above(4), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        helper.setBlock(base.above(3).west(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
        helper.setBlock(beam, Blocks.OAK_LOG);
        helper.setBlock(beam.above(), Blocks.OAK_LOG);
        helper.setBlock(beam.above(2), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                for (int y = 0; y < 4; y++) {
                    helper.setBlock(thickBase.offset(x, y, z), Blocks.SPRUCE_LOG);
                }
                helper.setBlock(thickBase.offset(x, 4, z),
                        Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
            }
        }

        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SawTest"));
        var tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        CustomData.update(DataComponents.CUSTOM_DATA, tool, root -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean("SawInstalled", true);
            data.putBoolean("Powered", true);
            data.putBoolean("InConnectorRange", true);
            data.putFloat("ConnectorSpeed", 20.0F);
            data.putInt("ReserveBlocks", 4);
            root.put("OverpressureMultitool", data);
        });
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.setOnGround(true);
        var cut = helper.absolutePos(base);
        float progress = level.getBlockState(cut).getDestroyProgress(player, level, cut);
        helper.assertTrue(progress == 1.0F / 40, "A fully powered saw should need 40 ticks per log");
        var thickCut = helper.absolutePos(thickBase.south().east());
        float thickProgress = level.getBlockState(thickCut).getDestroyProgress(player, level, thickCut);
        helper.assertTrue(thickProgress == progress / 4, "A two-by-two trunk should take four times as long");
        helper.assertTrue(player.gameMode.destroyBlock(thickCut), "A corner log should finish the entire thick cut");
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                for (int y = 0; y <= 4; y++) {
                    helper.assertBlockPresent(Blocks.AIR, thickBase.offset(x, y, z));
                }
            }
        }
        helper.assertTrue(player.gameMode.destroyBlock(cut), "The saw should finish the cut");
        for (int height = 0; height <= 4; height++) {
            helper.assertBlockPresent(Blocks.AIR, base.above(height));
        }
        helper.assertBlockPresent(Blocks.AIR, base.above(3).west());
        helper.assertTrue(PneumaticMultitoolItem.reserveBlocks(tool) == 2, "Each complete cut should spend one charge");

        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(beam)), "The saw should cut the first beam block");
        helper.assertBlockPresent(Blocks.OAK_LOG, beam.above());
        helper.assertBlockPresent(Blocks.OAK_LEAVES, beam.above(2));
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void miningProgressTracksPressureAndSpeedSetting(GameTestHelper helper) {
        BlockPos target = new BlockPos(3, 5, 3);
        helper.setBlock(target, Blocks.DIRT);
        var state = helper.getBlockState(target);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setOnGround(true);
        ItemStack tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);

        float lowPressure = progress(helper, target, state, player, tool, 10.0F, 100, true);
        float mediumPressure = progress(helper, target, state, player, tool, 15.0F, 100, true);
        float highPressure = progress(helper, target, state, player, tool, 20.0F, 100, true);
        float lowSetting = progress(helper, target, state, player, tool, 20.0F, 10, true);
        float tank = progress(helper, target, state, player, tool, 20.0F, 100, false);
        helper.assertTrue(lowPressure > 0 && lowPressure < mediumPressure && mediumPressure < highPressure,
                "Mining progress should increase with tube speed");
        helper.assertTrue(lowSetting > 0 && lowSetting < highPressure,
                "The speed slider should slow down mining");
        helper.assertTrue(Math.abs(lowPressure - 0.063F) < 0.0001F, "Minimum flow should keep the previous mining rate");
        helper.assertTrue(highPressure == 1.0F && tank < 1.0F,
                "Only maximum network flow at full throttle should break instantly");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void pumpRpmSetsMultitoolFlow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 5, 3);
        helper.setBlock(pos, ModBlocks.ITEM_PUMP.get());
        var pump = (ItemPumpBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        pump.setSpeed(127);
        helper.assertTrue(pump.getMultitoolFlowSpeed() == 0, "A pump below 128 RPM should not power the tool");
        pump.setSpeed(128);
        helper.assertTrue(pump.getMultitoolFlowSpeed() == 10, "128 RPM should supply 10 blocks per second");
        pump.setSpeed(256);
        helper.assertTrue(pump.getMultitoolFlowSpeed() == 20, "256 RPM should supply maximum flow");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void connectedToolRaisesCreateStress(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 5, 3);
        helper.setBlock(pos, ModBlocks.ITEM_PUMP.get());
        var pump = (ItemPumpBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        pump.setSpeed(128);
        pump.setNetwork(pump.getBlockPos().asLong());
        var network = pump.getOrCreateNetwork();
        float baseline = pump.calculateStressApplied();
        float extra = Config.MULTITOOL_PUMP_EXTRA_STRESS.get().floatValue();
        helper.assertTrue(network.getActualStressOf(pump) == baseline * 128, "Idle pump should have its base load");

        pump.requestToolLoad();
        pump.requestToolLoad();
        helper.assertTrue(network.getActualStressOf(pump) == (baseline + extra) * 128,
                "A connected tool should update the Create network without stacking duplicate demand");
        helper.assertTrue(pump.getPotentialMultitoolFlowSpeed() == 10.0F,
                "Pump should remain the selected source during overload");
        helper.runAfterDelay(ItemPumpBlockEntity.TOOL_LOAD_GRACE_TICKS + 1, () -> {
            helper.assertTrue(pump.calculateStressApplied() == baseline,
                    "The extra load should expire after the tool disconnects");
            helper.succeed();
        });
    }

    @GameTest(template = "routing_empty")
    public static void unpoweredMultitoolCannotStartMining(GameTestHelper helper) {
        BlockPos target = new BlockPos(3, 5, 3);
        helper.setBlock(target, Blocks.DIRT);
        var level = helper.getLevel();
        var pos = helper.absolutePos(target);
        var state = level.getBlockState(pos);
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        var tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        CustomData.update(DataComponents.CUSTOM_DATA, tool, root -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean("DrillInstalled", true);
            root.put("OverpressureMultitool", data);
        });

        var item = ModBlocks.PNEUMATIC_MULTITOOL_CORE.get();
        helper.assertTrue(!item.canAttackBlock(state, level, pos, player), "Even creative mining needs pressure");
        helper.assertTrue(state.getDestroyProgress(player, level, pos) == 0.0F, "An empty tool should make no progress");

        CustomData.update(DataComponents.CUSTOM_DATA, tool, root ->
                root.getCompound("OverpressureMultitool").putInt("ReserveBlocks", 1));
        helper.assertTrue(item.canAttackBlock(state, level, pos, player), "The internal reserve should still allow mining");
        helper.succeed();
    }

    private static float progress(GameTestHelper helper, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.entity.player.Player player,
            ItemStack tool, float speed, int setting, boolean connected) {
        CustomData.update(DataComponents.CUSTOM_DATA, tool, root -> {
            CompoundTag data = new CompoundTag();
            data.putBoolean("DrillInstalled", true);
            data.putBoolean("Powered", true);
            data.putBoolean("InConnectorRange", connected);
            data.putFloat("ConnectorSpeed", speed);
            root.put("OverpressureMultitool", data);
        });
        PneumaticMultitoolItem.setSpeedSetting(tool, setting);
        return state.getDestroyProgress(player, helper.getLevel(), helper.absolutePos(pos));
    }
}
