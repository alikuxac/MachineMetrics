package com.alikuxac.machinemetrics.platform.storage;

import net.minecraft.core.Direction;

public final class EnergyBufferLookupTest {
    public static void main(String[] args) {
        EnergyStorage generatorBuffer = new Buffer(12_345, 80_000);
        for (Direction face : Direction.values()) {
            EnergyStorage actual = StorageAccess.findEnergyBuffer(face,
                    side -> side == Direction.DOWN ? generatorBuffer : null);
            check(actual == generatorBuffer, "every viewed face must find the bottom energy buffer: " + face);
            check(actual.getEnergyStored() == 12_345, "the actual stored FE must be preserved");
            check(actual.getMaxEnergyStored() == 80_000, "the actual FE capacity must be preserved");
        }
        check(StorageAccess.findEnergyBuffer(null, side -> side == Direction.DOWN ? generatorBuffer : null)
                == generatorBuffer, "an untargeted sample must also find the energy buffer");

        EnergyStorage emptyCapability = new Buffer(0, 0);
        check(StorageAccess.findEnergyBuffer(Direction.UP,
                side -> side == Direction.DOWN ? generatorBuffer : emptyCapability) == generatorBuffer,
                "a zero-capacity face must not hide the actual buffer");

        EnergyStorage faceBuffer = new Buffer(500, 1_000);
        check(StorageAccess.findEnergyBuffer(Direction.NORTH,
                side -> side == Direction.NORTH ? faceBuffer : generatorBuffer) == faceBuffer,
                "an explicit face with its own buffer must keep precedence");
        check(StorageAccess.findEnergyBuffer(Direction.UP, side -> null) == null,
                "an unavailable buffer must stay unavailable instead of inventing a value");
        System.out.println("Energy buffer lookup regression checks passed");
    }

    private record Buffer(int stored, int capacity) implements EnergyStorage {
        @Override public int getEnergyStored() { return stored; }
        @Override public int getMaxEnergyStored() { return capacity; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
