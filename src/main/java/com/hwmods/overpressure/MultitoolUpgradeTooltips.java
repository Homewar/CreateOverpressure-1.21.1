package com.hwmods.overpressure;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Overpressure.MODID)
public final class MultitoolUpgradeTooltips {
    private MultitoolUpgradeTooltips() {}

    @SubscribeEvent
    static void describeUpgrade(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        Item item = stack.getItem();
        if (DrillModule.from(stack) != null || item == ModBlocks.ABYSSAL_HELMET.get()
                || item == ModBlocks.PNEUMATIC_DRILL_ATTACHMENT.get()
                || item == ModBlocks.PNEUMATIC_CHAINSAW_ATTACHMENT.get()
                || item == ModBlocks.IRON_CORE_UPGRADE.get()
                || item == ModBlocks.GOLD_CORE_UPGRADE.get() || item == ModBlocks.DIAMOND_CORE_UPGRADE.get()
                || item == ModBlocks.NETHERITE_CORE_UPGRADE.get()) {
            event.getToolTip().add(Component.translatable(item.getDescriptionId() + ".description")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
