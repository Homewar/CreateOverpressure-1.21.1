package com.hwmods.overpressure;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum DrillModule {
    HEADLAMP(1),
    VACUUM(2),
    RECEIVER(4),
    FILTERED_VACUUM(8),
    CARGO_DOCK(16),
    AREA_MINING(32);

    private final int bit;
    DrillModule(int bit) {
        this.bit = bit;
    }

    int bit() {
        return bit;
    }

    static DrillModule from(ItemStack stack) {
        for (DrillModule module : values()) {
            if (stack.is(module.item())) {
                return module;
            }
        }
        return null;
    }

    Item item() {
        return switch (this) {
            case HEADLAMP -> ModBlocks.DRILL_HEADLAMP.get();
            case VACUUM -> ModBlocks.DRILL_VACUUM.get();
            case RECEIVER -> ModBlocks.DRILL_ADVANCED_RECEIVER.get();
            case FILTERED_VACUUM -> ModBlocks.DRILL_FILTERED_VACUUM.get();
            case CARGO_DOCK -> ModBlocks.DRILL_CARGO_DOCK.get();
            case AREA_MINING -> ModBlocks.DRILL_AREA_MINING.get();
        };
    }

    boolean conflictsWith(DrillModule other) {
        return this == other || this == VACUUM && other == FILTERED_VACUUM
                || this == FILTERED_VACUUM && other == VACUUM;
    }
}
