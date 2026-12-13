package com.hwmods.overpressure;

import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DrillSettingsMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Overpressure.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<DrillSettingsMenu>> TYPE =
            MENUS.register("drill_settings", () -> IMenuTypeExtension.create(DrillSettingsMenu::new));
    static final int CARGO_SLOT = PneumaticMultitoolItem.FILTER_SLOTS;
    static final int UPGRADE_START = CARGO_SLOT + 1;
    static final int INVENTORY_Y = 151;
    static final int CENTER_X = 150;
    static final int CENTER_Y = 60;

    final InteractionHand hand;
    private final Inventory inventory;
    private final ItemStack tool;
    private final int inventoryStart;
    private final SimpleContainer settings;

    private DrillSettingsMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readEnum(InteractionHand.class), buffer.readVarInt());
    }

    DrillSettingsMenu(int id, Inventory inventory, InteractionHand hand, int upgradeSlots) {
        super(TYPE.get(), id);
        this.hand = hand;
        this.inventory = inventory;
        this.tool = inventory.player.getItemInHand(hand);
        this.inventoryStart = UPGRADE_START + upgradeSlots;
        this.settings = new SimpleContainer(inventoryStart);

        if (!inventory.player.level().isClientSide) {
            loadDrill(inventory.player);
        }
        for (int i = 0; i <= CARGO_SLOT; i++) {
            addSlot(branchSlot(i, 0, 0));
        }
        for (int i = 0; i < upgradeSlots; i++) {
            int index = UPGRADE_START + i;
            int rowSize = (upgradeSlots + 1 - i % 2) / 2;
            int dx = (i / 2 * 2 - rowSize + 1) * 12;
            int dy = (i % 2 == 0 ? -1 : 1) * (42 - Math.abs(dx) / 3);
            addSlot(new Slot(settings, index, CENTER_X + dx - 8, CENTER_Y + dy - 8) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    DrillModule module = DrillModule.from(stack);
                    if (module == null) {
                        return false;
                    }
                    for (int slot = UPGRADE_START; slot < inventoryStart; slot++) {
                        if (slot != index && module.conflictsWith(DrillModule.from(settings.getItem(slot)))) {
                            return false;
                        }
                    }
                    return true;
                }

                @Override public int getMaxStackSize() { return 1; }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, CENTER_X - 80 + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            boolean locked = hand == InteractionHand.MAIN_HAND && column == inventory.selected;
            addSlot(new Slot(inventory, column, CENTER_X - 80 + column * 18, INVENTORY_Y + 58) {
                @Override public boolean mayPickup(Player player) { return !locked; }
                @Override public boolean mayPlace(ItemStack stack) { return !locked; }
            });
        }
    }

    ItemStack heldTool() {
        return inventory.player.getItemInHand(hand);
    }

    boolean hasDrill() {
        return PneumaticMultitoolItem.isInstalled(heldTool(), PneumaticMultitoolItem.Attachment.DRILL);
    }

    void loadDrill(Player player) {
        settings.clearContent();
        ItemContainerContents upgrades = PneumaticMultitoolItem.drillUpgrades(tool);
        for (int i = 0; i < upgrades.getSlots() && UPGRADE_START + i < inventoryStart; i++) {
            settings.setItem(UPGRADE_START + i, upgrades.getStackInSlot(i));
        }
        for (int i = 0; i < CARGO_SLOT; i++) {
            settings.setItem(i, PneumaticMultitoolItem.filterSample(tool, i));
        }
        settings.setItem(CARGO_SLOT, PneumaticMultitoolItem.cargo(tool, player.registryAccess()));
    }

    private Slot branchSlot(int index, int x, int y) {
        if (index == CARGO_SLOT) {
            return new Slot(settings, index, x, y) {
                @Override public boolean isActive() { return hasModule(DrillModule.CARGO_DOCK); }
                @Override public boolean mayPlace(ItemStack stack) { return isActive() && PortableDrillStorage.accepts(stack); }
                @Override public boolean mayPickup(Player player) { return isActive(); }
                @Override public int getMaxStackSize() { return 1; }
            };
        }
        return new Slot(settings, index, x, y) {
            @Override public boolean isActive() { return hasModule(DrillModule.FILTERED_VACUUM); }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        };
    }

    // Vanilla slot coordinates are final. Keep the same container and network index when moving a branch.
    void positionBranch(int index, int centerX, int centerY) {
        Slot previous = getSlot(index);
        if (previous.x != centerX - 8 || previous.y != centerY - 8) {
            Slot replacement = branchSlot(index, centerX - 8, centerY - 8);
            replacement.index = index;
            slots.set(index, replacement);
        }
    }

    Slot moduleSlot(DrillModule module) {
        for (int slot = UPGRADE_START; slot < inventoryStart; slot++) {
            if (settings.getItem(slot).is(module.item())) {
                return getSlot(slot);
            }
        }
        return null;
    }

    private boolean hasModule(DrillModule module) {
        return moduleSlot(module) != null;
    }

    boolean isUpgradeSlot(int index) {
        return index >= UPGRADE_START && index < inventoryStart;
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {
        if (!stillValid(player) || click == ClickType.SWAP && (button == 40 && hand == InteractionHand.OFF_HAND
                || hand == InteractionHand.MAIN_HAND && button == player.getInventory().selected)) {
            return;
        }
        if (slot >= 0 && slot < CARGO_SLOT) {
            if (hasModule(DrillModule.FILTERED_VACUUM) && click == ClickType.PICKUP) {
                ItemStack sample = button == 1 ? ItemStack.EMPTY : getCarried().copyWithCount(1);
                if (!player.level().isClientSide) {
                    PneumaticMultitoolItem.setFilterSample(tool, slot, sample);
                    settings.setItem(slot, PneumaticMultitoolItem.filterSample(tool, slot));
                }
            }
            return;
        }
        boolean hadDock = hasModule(DrillModule.CARGO_DOCK);
        boolean server = !player.level().isClientSide;
        ItemStack cargoBefore = ItemStack.EMPTY;
        if (server && hadDock) {
            cargoBefore = PneumaticMultitoolItem.cargo(tool, player.registryAccess());
            settings.setItem(CARGO_SLOT, cargoBefore.copy());
        }
        super.clicked(slot, button, click, player);
        boolean removedDock = hadDock && !hasModule(DrillModule.CARGO_DOCK);
        if (removedDock) {
            settings.setItem(CARGO_SLOT, ItemStack.EMPTY);
        }
        if (server) {
            var upgrades = NonNullList.withSize(inventoryStart - UPGRADE_START, ItemStack.EMPTY);
            for (int i = 0; i < upgrades.size(); i++) {
                upgrades.set(i, settings.getItem(UPGRADE_START + i));
            }
            var contents = ItemContainerContents.fromItems(upgrades);
            if (!contents.equals(PneumaticMultitoolItem.drillUpgrades(tool))) {
                PneumaticMultitoolItem.setDrillUpgrades(tool, contents);
            }
            ItemStack cargoAfter = settings.getItem(CARGO_SLOT);
            if (!ItemStack.matches(cargoBefore, cargoAfter)) {
                PneumaticMultitoolItem.setCargo(tool, cargoAfter, player.registryAccess());
            }
            if (removedDock) {
                PneumaticMultitoolItem.returnToPlayer(player, cargoBefore);
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack held = player.getItemInHand(hand);
        return PneumaticMultitoolItem.from(held) != null
                && (player.level().isClientSide || held == tool);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < inventoryStart
                ? moveItemStackTo(stack, inventoryStart, slots.size(), true)
                : moveItemStackTo(stack, UPGRADE_START, inventoryStart, false)
                        || getSlot(CARGO_SLOT).mayPlace(stack) && moveItemStackTo(stack, CARGO_SLOT, UPGRADE_START, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }
}
