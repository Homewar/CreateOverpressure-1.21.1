package com.hwmods.overpressure;

import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.AllItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Overpressure.MODID)
@PrefixGameTestTemplate(false)
public class RecipeGameTests {
    @GameTest(template = "routing_empty")
    public static void survivalRecipesResolve(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var outputs = new java.util.HashSet<String>();
        for (var holder : manager.getRecipes()) {
            if (!holder.id().getNamespace().equals(Overpressure.MODID)) continue;
            var result = holder.value().getResultItem(level.registryAccess());
            helper.assertTrue(!result.isEmpty(), "Empty result for " + holder.id());
            outputs.add(BuiltInRegistries.ITEM.getKey(result.getItem()).getPath());
            if (!(holder.value() instanceof CraftingRecipe recipe)) continue;
            var items = recipe.getIngredients().stream().map(ingredient ->
                    ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy()).toList();
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : Math.min(3, items.size());
            var grid = new java.util.ArrayList<>(items);
            while (grid.size() % width != 0) grid.add(ItemStack.EMPTY);
            var input = CraftingInput.of(width, grid.size() / width, grid);
            var matches = manager.getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(matches.size() == 1 && matches.getFirst().id().equals(holder.id()),
                    "Recipe conflict for " + holder.id() + " with " + matches.stream().map(h -> h.id()).toList());
        }
        for (var entry : ModBlocks.ITEMS.getEntries()) {
            String name = entry.getId().getPath();
            if (name.equals("creative_item_pump") || name.equals("curvature_pneumatic_tube")) continue;
            helper.assertTrue(outputs.contains(name), "Missing survival recipe for " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "routing_empty")
    public static void smithingProgression(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack core = ModBlocks.COPPER_MULTITOOL_CORE.toStack();
        var upgrades = java.util.List.of(ModBlocks.IRON_CORE_UPGRADE, ModBlocks.GOLD_CORE_UPGRADE,
                ModBlocks.DIAMOND_CORE_UPGRADE, ModBlocks.NETHERITE_CORE_UPGRADE);
        for (int i = 0; i < upgrades.size(); i++) {
            var template = i == 3 ? Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE.getDefaultInstance() : ItemStack.EMPTY;
            var input = new SmithingRecipeInput(template, core, upgrades.get(i).toStack());
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level).orElseThrow();
            core = recipe.value().assemble(input, level.registryAccess());
            helper.assertTrue(PneumaticMultitoolItem.from(core).tier() == MultitoolTier.values()[i + 1],
                    "Unexpected upgrade at step " + i);
        }
        var helmet = AllItems.NETHERITE_DIVING_HELMET.asStack();
        helmet.setDamageValue(37);
        helmet.set(DataComponents.CUSTOM_NAME, Component.literal("Test"));
        var input = new SmithingRecipeInput(AllItems.BRASS_SHEET.asStack(), helmet, BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:framed_glass")).getDefaultInstance());
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level).orElseThrow();
        var result = recipe.value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(ModBlocks.ABYSSAL_HELMET.get()) && result.getDamageValue() == 37
                && result.getHoverName().equals(helmet.getHoverName()), "Helmet smithing should preserve components");
        helper.succeed();
    }
}

