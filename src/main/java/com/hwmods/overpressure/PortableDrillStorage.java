package com.hwmods.overpressure;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class PortableDrillStorage {
    private PortableDrillStorage() {}

    static boolean accepts(ItemStack storage) {
        return !storage.isEmpty() && PneumaticMultitoolItem.from(storage) == null
                && (storage.getItem() instanceof BundleItem || isShulker(storage)
                || storage.getCapability(Capabilities.ItemHandler.ITEM) != null);
    }

    static ItemStack insert(ItemStack storage, ItemStack drop) {
        if (storage.isEmpty() || drop.isEmpty() || !drop.canFitInsideContainerItems()) {
            return drop;
        }
        ItemStack remaining = drop.copy();
        if (storage.getItem() instanceof BundleItem) {
            var contents = new BundleContents.Mutable(storage.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY));
            int inserted = contents.tryInsert(remaining.copy());
            if (inserted > 0) {
                remaining.shrink(inserted);
                storage.set(DataComponents.BUNDLE_CONTENTS, contents.toImmutable());
            }
            return remaining;
        }
        var handler = storage.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null) {
            return ItemHandlerHelper.insertItemStacked(handler, remaining, false);
        }
        if (isShulker(storage)) {
            NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);
            storage.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(slots);
            for (ItemStack slot : slots) {
                if (!remaining.isEmpty() && ItemStack.isSameItemSameComponents(slot, remaining)) {
                    int count = Math.min(remaining.getCount(), slot.getMaxStackSize() - slot.getCount());
                    if (count > 0) {
                        slot.grow(count);
                        remaining.shrink(count);
                    }
                }
            }
            for (int i = 0; i < slots.size() && !remaining.isEmpty(); i++) {
                if (slots.get(i).isEmpty()) {
                    slots.set(i, remaining.split(remaining.getMaxStackSize()));
                }
            }
            if (remaining.getCount() < drop.getCount()) {
                storage.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            }
        }
        return remaining;
    }

    private static boolean isShulker(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock;
    }
}
