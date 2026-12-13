package com.hwmods.overpressure;

public enum MultitoolTier {
    COPPER(1, 4),
    IRON(2, 6),
    GOLD(3, 8),
    DIAMOND(4, 16),
    NETHERITE(6, 24);

    private final int slots;
    private final int range;

    MultitoolTier(int slots, int range) {
        this.slots = slots;
        this.range = range;
    }

    public int slots() {
        return slots;
    }

    public int range() {
        return range;
    }
}
