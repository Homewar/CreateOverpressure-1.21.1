package com.hwmods.overpressure;

import java.util.ArrayList;
import java.util.List;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Overpressure.MODID)
@PrefixGameTestTemplate(false)
public class DrillModuleGameTests {
    @GameTest(template = "routing_empty")
    public static void onlySelectedSawUsesSwordAttributes(GameTestHelper helper) {
        var player = fakePlayer(helper);
        var tool = drill();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.getInventory().setItem(1, ModBlocks.PNEUMATIC_CHAINSAW_ATTACHMENT.toStack());
        var original = tool.getAttributeModifiers().modifiers();
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.SAW);
        helper.assertTrue(tool.getAttributeModifiers().modifiers().equals(original), "An inactive saw should not boost the drill");
        PneumaticMultitoolItem.cycle(player, InteractionHand.MAIN_HAND);
        var sword = Items.NETHERITE_SWORD.getDefaultInstance().getAttributeModifiers().modifiers();
        helper.assertTrue(!sword.isEmpty() && tool.getAttributeModifiers().modifiers().equals(sword),
                "The selected saw should match an unenchanted netherite sword");
        PneumaticMultitoolItem.cycle(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(tool.getAttributeModifiers().modifiers().equals(original), "Switching back should clear the bonus");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void radialMenuFollowsAttachmentChanges(GameTestHelper helper) {
        var player = fakePlayer(helper);
        var tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.getInventory().setItem(1, ModBlocks.PNEUMATIC_DRILL_ATTACHMENT.toStack());
        var menu = openSettings(player);
        var slot = menu.getSlot(DrillSettingsMenu.UPGRADE_START);
        helper.assertTrue(menu.stillValid(player) && slot.isActive(), "Bare cores should expose their upgrade slots");
        menu.setCarried(ModBlocks.DRILL_FILTERED_VACUUM.toStack());
        menu.clicked(slot.index, 0, ClickType.PICKUP, player);
        menu.positionBranch(8, 45, 48);
        menu.setCarried(Items.DIAMOND.getDefaultInstance());
        menu.clicked(8, 0, ClickType.PICKUP, player);
        menu.setCarried(ItemStack.EMPTY);
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        menu.loadDrill(player);
        helper.assertTrue(slot.hasItem() && menu.getSlot(8).isActive(), "Installing the drill should preserve the branch");
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        menu.loadDrill(player);
        helper.assertTrue(menu.getSlot(8).isActive() && menu.getSlot(8).getItem().is(Items.DIAMOND),
                "The repositioned filter should retain its samples after reattaching");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void upgradesStayOnTheCore(GameTestHelper helper) {
        FakePlayer player = fakePlayer(helper);
        ItemStack tool = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.getInventory().setItem(1, ModBlocks.PNEUMATIC_DRILL_ATTACHMENT.toStack());
        var upgrade = ModBlocks.DRILL_VACUUM.toStack();
        upgrade.set(DataComponents.CUSTOM_NAME, Component.literal("Collector"));
        int slot = DrillSettingsMenu.UPGRADE_START + 2;
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        var menu = openSettings(player);
        menu.setCarried(upgrade.copyWithCount(2));
        menu.clicked(slot, 0, ClickType.PICKUP, player);
        helper.assertTrue(PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.VACUUM), "Collector should be installed");
        helper.assertTrue(menu.getCarried().getCount() == 1, "The slot should accept one item");
        menu.clicked(DrillSettingsMenu.UPGRADE_START, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().getCount() == 1, "A second collector of the same kind should be rejected");
        menu.setCarried(ModBlocks.DRILL_FILTERED_VACUUM.toStack());
        menu.clicked(DrillSettingsMenu.UPGRADE_START, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(ModBlocks.DRILL_FILTERED_VACUUM.get()), "The two collectors should still conflict");
        menu.setCarried(Items.DIAMOND.getDefaultInstance());
        menu.clicked(DrillSettingsMenu.UPGRADE_START, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.DIAMOND), "An unrelated item should be rejected");
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        helper.assertTrue(PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.VACUUM)
                && !tool.getItem().canAttackBlock(Blocks.STONE.defaultBlockState(), helper.getLevel(), BlockPos.ZERO, player),
                "A bare core should keep upgrades active without mining");
        player.getInventory().setItem(2, ModBlocks.PNEUMATIC_CHAINSAW_ATTACHMENT.toStack());
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.SAW);
        helper.assertTrue(PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.VACUUM)
                && PneumaticMultitoolItem.selected(tool) == PneumaticMultitoolItem.Attachment.SAW,
                "The saw should use the same upgrades");
        var attachment = player.getInventory().getItem(1);
        helper.assertTrue(PneumaticMultitoolItem.moduleCount(attachment) == 0, "Detached heads must not duplicate modules");
        var registries = helper.getLevel().registryAccess();
        player.getInventory().setItem(1, ItemStack.parse(registries, attachment.save(registries)).orElseThrow());
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        helper.assertTrue(PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.VACUUM), "Reattached drill should retain upgrades");
        menu = openSettings(player);
        helper.assertTrue(menu.getSlot(DrillSettingsMenu.UPGRADE_START).getItem().isEmpty()
                && ItemStack.matches(menu.getSlot(slot).getItem(), upgrade), "The drill should keep the exact item and its slot");
        menu.clicked(slot, 0, ClickType.PICKUP, player);
        helper.assertTrue(ItemStack.matches(menu.getCarried(), upgrade)
                && !PneumaticMultitoolItem.hasDrillModule(tool, DrillModule.VACUUM), "Removing the module should return the original stack");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void vacuumPullsNearbyItemsAndLeavesOverflow(GameTestHelper helper) {
        FakePlayer player = fakePlayer(helper);
        ItemStack tool = drill(DrillModule.VACUUM);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        for (int slot = 1; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 63));
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var drop = new ItemEntity(helper.getLevel(), pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.COBBLESTONE, 3));
        var drops = new ArrayList<>(List.of(drop));
        NeoForge.EVENT_BUS.post(new BlockDropsEvent(helper.getLevel(), pos,
                Blocks.STONE.defaultBlockState(), null, drops, player, tool));
        player.setPos(pos.getX() + 4, pos.getY(), pos.getZ());
        helper.assertTrue(drops.size() == 1 && drop.getItem().getCount() == 3, "Mining should spawn the whole drop");
        var level = helper.getLevel();
        var nearby = new ItemEntity(level, player.getX(), player.getY(), player.getZ() + 5, new ItemStack(Items.DIAMOND));
        var distant = new ItemEntity(level, player.getX() + 4, player.getY(), player.getZ() + 4, new ItemStack(Items.APPLE));
        for (var item : List.of(drop, nearby, distant)) {
            item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            level.addFreshEntity(item);
        }
        DrillModuleEvents.attractItems(player);
        helper.assertTrue(drop.getDeltaMovement().x > 0 && nearby.getDeltaMovement().z < 0
                && distant.getDeltaMovement().lengthSqr() == 0, "Pull loose items within a five-block sphere");
        drop.playerTouch(player);
        helper.assertTrue(player.getInventory().getItem(1).getCount() == 64, "Collector should fill the partial stack");
        helper.assertTrue(drop.isAlive() && drop.getItem().getCount() == 2, "Overflow should stay in the world");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void filteredVacuumRoutesOnlyListedDropsToCargo(GameTestHelper helper) {
        var player = fakePlayer(helper);
        var level = helper.getLevel();
        var tool = drill(DrillModule.FILTERED_VACUUM, DrillModule.CARGO_DOCK);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var menu = openSettings(player);
        menu.setCarried(Items.COBBLESTONE.getDefaultInstance());
        menu.clicked(8, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.COBBLESTONE)
                && PneumaticMultitoolItem.filterSample(tool, 8).is(Items.COBBLESTONE),
                "The ninth filter slot should copy the sample without consuming it");
        menu.setCarried(Items.SHULKER_BOX.getDefaultInstance());
        menu.clicked(DrillSettingsMenu.CARGO_SLOT, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty()
                && PneumaticMultitoolItem.cargo(tool, level.registryAccess()).is(Items.SHULKER_BOX),
                "The cargo slot should store the real container on the drill");
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var accepted = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.COBBLESTONE, 3));
        var rejected = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.GRAVEL, 2));
        var drops = new ArrayList<>(List.of(accepted, rejected));
        NeoForge.EVENT_BUS.post(new BlockDropsEvent(level, pos,
                Blocks.STONE.defaultBlockState(), null, drops, player, tool.copy()));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ());
        for (var item : drops) {
            item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            level.addFreshEntity(item);
        }
        DrillModuleEvents.attractItems(player);
        helper.assertTrue(accepted.getDeltaMovement().x > 0 && rejected.getDeltaMovement().lengthSqr() == 0,
                "Only allowlisted items should move");
        accepted.playerTouch(player);
        var storage = PneumaticMultitoolItem.cargo(tool, level.registryAccess());
        helper.assertTrue(storage.getOrDefault(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY)
                .copyOne().getCount() == 3, "Matched drops should go to the docked shulker box");
        helper.assertTrue(!accepted.isAlive() && rejected.isAlive() && rejected.getItem().getCount() == 2,
                "Drops outside the allowlist should stay at the block");
        menu.clicked(DrillSettingsMenu.UPGRADE_START + 1, 0, ClickType.PICKUP, player);
        helper.assertTrue(player.getInventory().contains(storage) && PneumaticMultitoolItem.cargo(tool, level.registryAccess()).isEmpty(),
                "Removing the dock should return the filled container");
        helper.assertTrue(!menu.getSlot(DrillSettingsMenu.CARGO_SLOT).isActive(), "Removing the dock should hide the cargo slot");
        menu.clicked(DrillSettingsMenu.UPGRADE_START + 2, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(DrillSettingsMenu.CARGO_SLOT).isActive(), "Installing the dock in any slot should enable cargo");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void smithingUpgradePreservesModulesAndStorage(GameTestHelper helper) {
        var level = helper.getLevel();
        var before = drill(DrillModule.FILTERED_VACUUM, DrillModule.CARGO_DOCK);
        PneumaticMultitoolItem.setDrillUpgrades(before, ItemContainerContents.fromItems(List.of(
                DrillModule.FILTERED_VACUUM.item().getDefaultInstance(), ItemStack.EMPTY,
                DrillModule.CARGO_DOCK.item().getDefaultInstance())));
        PneumaticMultitoolItem.setFilterSample(before, 0, Items.DIAMOND.getDefaultInstance());
        var box = Items.SHULKER_BOX.getDefaultInstance();
        box.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(
                List.of(new ItemStack(Items.DIAMOND, 5))));
        PneumaticMultitoolItem.setCargo(before, box, level.registryAccess());
        var recipe = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(Overpressure.MODID, "diamond_multitool_upgrade"))
                .orElseThrow().value();
        var input = new SmithingRecipeInput(ItemStack.EMPTY, before, ModBlocks.DIAMOND_CORE_UPGRADE.toStack());
        @SuppressWarnings("unchecked")
        var smithing = (net.minecraft.world.item.crafting.Recipe<SmithingRecipeInput>) recipe;
        helper.assertTrue(smithing.matches(input, level), "The gold core should match the diamond smithing recipe");
        helper.assertTrue(!smithing.matches(new SmithingRecipeInput(ItemStack.EMPTY, before, Items.DIAMOND.getDefaultInstance()), level),
                "A bare diamond must no longer upgrade the core");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var table = new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
        table.getSlot(1).set(before);
        table.getSlot(2).set(ModBlocks.DIAMOND_CORE_UPGRADE.toStack());
        var after = table.getSlot(3).getItem();
        helper.assertTrue(PneumaticMultitoolItem.from(after).tier() == MultitoolTier.DIAMOND, "Smithing should upgrade the tier");
        helper.assertTrue(PneumaticMultitoolItem.hasDrillModule(after, DrillModule.FILTERED_VACUUM)
                && PneumaticMultitoolItem.drillUpgrades(after).getStackInSlot(2).is(ModBlocks.DRILL_CARGO_DOCK.get())
                && PneumaticMultitoolItem.filterSample(after, 0).is(Items.DIAMOND)
                && ItemStack.matches(PneumaticMultitoolItem.cargo(after, level.registryAccess()), box),
                "Smithing should preserve the drill and its settings");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void copperCoreEnforcesOneModule(GameTestHelper helper) {
        var player = fakePlayer(helper);
        var tool = ModBlocks.COPPER_MULTITOOL_CORE.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.getInventory().setItem(1, ModBlocks.PNEUMATIC_DRILL_ATTACHMENT.toStack());
        player.getInventory().setItem(2, ModBlocks.DRILL_HEADLAMP.toStack());
        player.getInventory().setItem(3, ModBlocks.DRILL_CARGO_DOCK.toStack());
        PneumaticMultitoolItem.toggle(player, InteractionHand.MAIN_HAND, PneumaticMultitoolItem.Attachment.DRILL);
        var menu = openSettings(player);
        int hotbarStart = menu.slots.size() - 9;
        menu.clicked(hotbarStart + 2, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(hotbarStart + 3, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(PneumaticMultitoolItem.moduleCount(tool) == 1
                && player.getInventory().getItem(2).isEmpty() && player.getInventory().getItem(3).is(ModBlocks.DRILL_CARGO_DOCK.get()),
                "A full copper core must reject a new module without consuming it");
        menu.clicked(DrillSettingsMenu.UPGRADE_START, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(PneumaticMultitoolItem.moduleCount(tool) == 0
                && player.getInventory().contains(ModBlocks.DRILL_HEADLAMP.toStack()), "Shift-click should return the installed upgrade");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void receiverReducesBacktankAirUse(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        ItemStack tank = AllItems.COPPER_BACKTANK.asStack();
        player.setItemSlot(EquipmentSlot.CHEST, tank);
        var item = ModBlocks.PNEUMATIC_MULTITOOL_CORE.get();
        tank.set(AllDataComponents.BACKTANK_AIR, 300);
        item.mineBlock(drill(), helper.getLevel(), Blocks.DIRT.defaultBlockState(), pos, player);
        int normalCost = 300 - BacktankUtil.getAir(tank);
        tank.set(AllDataComponents.BACKTANK_AIR, 300);
        item.mineBlock(drill(DrillModule.RECEIVER), helper.getLevel(), Blocks.DIRT.defaultBlockState(), pos, player);
        int upgradedCost = 300 - BacktankUtil.getAir(tank);
        helper.assertTrue(normalCost > 1 && Math.abs(upgradedCost * 2 - normalCost) <= 1,
                "The receiver should halve tank air use, within whole-unit rounding");
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void headlampExpiresAndRestoresWater(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 6, 3));
        player.setPos(pos.getX() + 0.5, pos.getY() + 0.5 - player.getEyeHeight(), pos.getZ() + 0.5);
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        player.setItemInHand(InteractionHand.OFF_HAND, drill(DrillModule.HEADLAMP));
        DrillLightBlock.updateLight(level, player);
        var light = level.getBlockState(pos);
        helper.assertTrue(light.is(ModBlocks.DRILL_LIGHT.get()) && light.getLightEmission(level, pos) == 14
                && light.getFluidState().isSource(), "Held lamp should emit light in water");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(level.getBlockState(pos).is(Blocks.WATER), "Lamp should expire and restore the water source");
            helper.succeed();
        });
    }

    @GameTest(template = "routing_empty")
    public static void headlampKeepsLightDuringMovement(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, drill(DrillModule.HEADLAMP));
        BlockPos first = helper.absolutePos(new BlockPos(10, 6, 10));
        BlockPos next = first.east();
        double eyeY = first.getY() + 0.5 - player.getEyeHeight();
        double z = first.getZ() + 0.5;
        var light = ModBlocks.DRILL_LIGHT.get();
        player.setPos(first.getX() + 0.90, eyeY, z);
        DrillLightBlock.updateLight(level, player);

        helper.runAfterDelay(3, () -> {
            player.setPos(next.getX() + 0.05, eyeY, z);
            DrillLightBlock.updateLight(level, player);
        });
        helper.runAfterDelay(7, () -> {
            helper.assertTrue(level.getBlockState(first).is(light) && level.getBlockState(next).isAir(),
                    "Small movement across a block boundary should keep the existing light");
            player.setPos(next.getX() + 0.50, eyeY, z);
            DrillLightBlock.updateLight(level, player);
        });
        helper.runAfterDelay(9, () -> helper.assertTrue(
                level.getBlockState(first).is(light) && level.getBlockState(next).is(light),
                "Both sources should light the handoff so moving does not leave a dark tick"));
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(level.getBlockState(first).isAir() && level.getBlockState(next).is(light),
                    "Only the new light should remain after the handoff");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            DrillLightBlock.updateLight(level, player);
        });
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(level.getBlockState(next).isAir(), "Putting away the drill should remove the remaining light");
            helper.succeed();
        });
    }

    private static FakePlayer fakePlayer(GameTestHelper helper) {
        return new FakePlayer(helper.getLevel(), new GameProfile(java.util.UUID.randomUUID(), "DrillModuleTest"));
    }

    private static DrillSettingsMenu openSettings(FakePlayer player) {
        int slots = PneumaticMultitoolItem.from(player.getMainHandItem()).tier().slots();
        return new DrillSettingsMenu(1, player.getInventory(), InteractionHand.MAIN_HAND, slots);
    }

    private static ItemStack drill(DrillModule... modules) {
        ItemStack stack = ModBlocks.PNEUMATIC_MULTITOOL_CORE.toStack();
        int flags = 0;
        for (DrillModule module : modules) {
            flags |= module.bit();
        }
        CompoundTag data = new CompoundTag();
        data.putBoolean("DrillInstalled", true);
        data.putInt("DrillModules", flags);
        data.putFloat("ConnectorSpeed", 20.0F);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.put("OverpressureMultitool", data));
        return stack;
    }
}
