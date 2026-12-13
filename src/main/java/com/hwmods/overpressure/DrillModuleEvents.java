package com.hwmods.overpressure;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Overpressure.MODID)
public final class DrillModuleEvents {
    private static final double VACUUM_RADIUS = 5.0;

    private DrillModuleEvents() {}

    @SubscribeEvent
    static void sawAttackAttributes(ItemAttributeModifierEvent event) {
        ItemStack tool = event.getItemStack();
        if (PneumaticMultitoolItem.from(tool) == null
                || PneumaticMultitoolItem.selected(tool) != PneumaticMultitoolItem.Attachment.SAW) {
            return;
        }
        var sword = Items.NETHERITE_SWORD.components().get(DataComponents.ATTRIBUTE_MODIFIERS);
        for (var entry : sword.modifiers()) {
            if (entry.attribute().equals(Attributes.ATTACK_DAMAGE) || entry.attribute().equals(Attributes.ATTACK_SPEED)) {
                event.addModifier(entry.attribute(), entry.modifier(), entry.slot());
            }
        }
    }

    @SubscribeEvent
    static void followPlayer(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DrillLightBlock.updateLight(player.serverLevel(), player);
            attractItems(player);
        }
    }

    private static boolean hasVacuum(ItemStack tool) {
        return PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.VACUUM)
                || PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.FILTERED_VACUUM);
    }

    private static ItemStack collector(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return ItemStack.EMPTY;
        if (hasVacuum(player.getMainHandItem())) return player.getMainHandItem();
        return hasVacuum(player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
    }

    private static boolean accepts(ItemStack tool, ServerPlayer player, ItemEntity item) {
        return item.isAlive() && !item.hasPickUpDelay()
                && (item.getTarget() == null || item.getTarget().equals(player.getUUID()))
                && (!PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.FILTERED_VACUUM)
                    || PneumaticMultitoolItem.filterMatches(tool, item.getItem()));
    }

    static void attractItems(ServerPlayer player) {
        ItemStack tool = collector(player);
        if (tool.isEmpty()) return;
        Vec3 target = player.getBoundingBox().getCenter();
        var area = player.getBoundingBox().inflate(VACUUM_RADIUS);
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, area)) {
            if (item.distanceToSqr(player) > VACUUM_RADIUS * VACUUM_RADIUS || !accepts(tool, player, item)) {
                continue;
            }
            Vec3 delta = target.subtract(item.position());
            if (delta.lengthSqr() < 0.25) continue;
            // Blend toward the player and slow down near the pickup area.
            Vec3 velocity = delta.scale(Math.min(0.45, 0.65 / delta.length()));
            item.setDeltaMovement(item.getDeltaMovement().lerp(velocity, 0.45));
            item.hasImpulse = true;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void collectIntoCargo(ItemEntityPickupEvent.Pre event) {
        if (event.canPickup().isFalse() || !(event.getPlayer() instanceof ServerPlayer player)) return;
        ItemStack tool = collector(player);
        ItemEntity item = event.getItemEntity();
        if (tool.isEmpty() || !PneumaticMultitoolItem.hasActiveDrillModule(tool, DrillModule.CARGO_DOCK)
                || !accepts(tool, player, item)) return;
        ItemStack storage = PneumaticMultitoolItem.cargo(tool, player.registryAccess());
        ItemStack stack = item.getItem();
        ItemStack remaining = PortableDrillStorage.insert(storage, stack);
        int inserted = stack.getCount() - remaining.getCount();
        if (inserted <= 0) return;
        PneumaticMultitoolItem.setCargo(tool, storage, player.registryAccess());
        // Vanilla holds this stack reference during Pre and picks up any remainder.
        stack.shrink(inserted);
        if (stack.isEmpty()) {
            player.take(item, inserted);
            item.discard();
            event.setCanPickup(TriState.FALSE);
        } else {
            item.setItem(stack);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void storeMinedDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player)) return;
        ItemStack held = player.getMainHandItem();
        if (!held.is(event.getTool().getItem()) || !collector(player).isEmpty()
                || !PneumaticMultitoolItem.hasActiveDrillModule(held, DrillModule.CARGO_DOCK)) return;
        ItemStack storage = PneumaticMultitoolItem.cargo(held, player.registryAccess());
        if (storage.isEmpty()) return;
        ItemStack before = storage.copy();
        event.getDrops().removeIf(drop -> {
            ItemStack remaining = PortableDrillStorage.insert(storage, drop.getItem());
            if (remaining.isEmpty()) return true;
            drop.setItem(remaining);
            return false;
        });
        if (!ItemStack.matches(before, storage)) {
            PneumaticMultitoolItem.setCargo(held, storage, player.registryAccess());
        }
    }
}
