package com.alikuxac.machinemetrics.telemetry;

public record RedstoneData(
        RedstoneType type,
        int power,
        int delay,
        boolean locked,
        boolean powered,
        boolean lit,
        boolean crafting,
        byte comparatorMode,
        int expectedOutput,
        int signalSource,
        int maxSideSignal,
        int disabledSlotsMask,
        int occupiedSlotsMask,
        int craftingTicksRemaining
) {
    public static final int CRAFTER_COOLDOWN_TICKS = 6;

    public RedstoneData {
        craftingTicksRemaining = type == RedstoneType.CRAFTER
                ? Math.max(-1, Math.min(CRAFTER_COOLDOWN_TICKS, craftingTicksRemaining)) : -1;
    }

    public RedstoneData(RedstoneType type, int power, int delay, boolean locked, boolean powered,
                        boolean lit, boolean crafting, byte comparatorMode, int expectedOutput,
                        int signalSource, int maxSideSignal, int disabledSlotsMask, int occupiedSlotsMask) {
        this(type, power, delay, locked, powered, lit, crafting, comparatorMode, expectedOutput,
                signalSource, maxSideSignal, disabledSlotsMask, occupiedSlotsMask, -1);
    }

    public int craftingProgressPercent() {
        return craftingTicksRemaining < 0 ? -1
                : (CRAFTER_COOLDOWN_TICKS - craftingTicksRemaining) * 100 / CRAFTER_COOLDOWN_TICKS;
    }

    public enum RedstoneType {
        WIRE,
        REPEATER,
        COMPARATOR,
        CRAFTER,
        COPPER_BULB
    }

    public static final byte MODE_NONE = 0;
    public static final byte MODE_COMPARE = 1;
    public static final byte MODE_SUBTRACT = 2;

    public int countDisabledSlots() {
        return Integer.bitCount(disabledSlotsMask & 0x1FF);
    }

    public int countOccupiedSlots() {
        return Integer.bitCount(occupiedSlotsMask & 0x1FF);
    }

    public boolean isSlotDisabled(int slot) {
        if (slot < 0 || slot > 8) return false;
        return (disabledSlotsMask & (1 << slot)) != 0;
    }

    public boolean isSlotOccupied(int slot) {
        if (slot < 0 || slot > 8) return false;
        return (occupiedSlotsMask & (1 << slot)) != 0;
    }
}

