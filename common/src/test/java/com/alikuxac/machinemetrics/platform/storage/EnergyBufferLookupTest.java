package com.alikuxac.machinemetrics.platform.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.function.Function;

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

        failingCandidatesDoNotHideHealthyBuffers(generatorBuffer);
        failedEnergyReadsStayUnavailableAndRecover();
        capturedEnergyReadSurvivesBackendFailure();
        System.out.println("Energy buffer lookup regression checks passed");
    }

    private static void failingCandidatesDoNotHideHealthyBuffers(EnergyStorage healthyBuffer) {
        MutableBuffer brokenBuffer = new MutableBuffer();
        brokenBuffer.failCapacity = true;
        check(StorageAccess.findEnergyBuffer(Direction.UP,
                side -> side == Direction.DOWN ? healthyBuffer : brokenBuffer) == healthyBuffer,
                "broken hit-face and unsided capacity getters must not hide a healthy side");
        check(StorageAccess.findEnergyBuffer(Direction.NORTH,
                side -> side == Direction.EAST ? healthyBuffer : brokenBuffer) == healthyBuffer,
                "a broken sided capacity getter must not stop the remaining side search");
        check(StorageAccess.findEnergyBuffer(Direction.UP, side -> {
            if (side == Direction.DOWN) return healthyBuffer;
            throw oritechFailure();
        }) == healthyBuffer, "a failing capability provider must not hide a healthy side");
        check(StorageAccess.findEnergyBuffer(null, side -> brokenBuffer) == null,
                "only broken capacity getters must leave the buffer unavailable");
        check(StorageAccess.findEnergyBuffer(null, side -> {
            throw oritechFailure();
        }) == null, "only failing capability providers must leave the buffer unavailable");
    }

    private static void failedEnergyReadsStayUnavailableAndRecover() {
        MutableBuffer backend = new MutableBuffer();
        installEnergyLookup(side -> backend);
        try {
            backend.failCapacity = true;
            check(StorageAccess.energy(null, null, Direction.UP) == null,
                    "an Oritech capacity failure must make the capability unavailable");
            backend.failCapacity = false;
            backend.failStored = true;
            check(StorageAccess.energy(null, null, Direction.UP) == null,
                    "a stored-energy failure must not be presented as an empty buffer");
            backend.failStored = false;
            EnergyStorage recovered = StorageAccess.energy(null, null, Direction.UP);
            check(recovered != null && recovered.getEnergyStored() == backend.stored
                            && recovered.getMaxEnergyStored() == backend.capacity,
                    "a reconnected backend must be readable on the next lookup");

            installEnergyLookup(side -> {
                throw oritechFailure();
            });
            check(StorageAccess.energy(null, null, Direction.UP) == null,
                    "a failing capability provider must remain unavailable");
        } finally {
            installEnergyLookup(side -> null);
        }
    }

    private static void capturedEnergyReadSurvivesBackendFailure() {
        MutableBuffer backend = new MutableBuffer();
        installEnergyLookup(side -> backend);
        try {
            EnergyStorage captured = StorageAccess.energy(null, null, Direction.NORTH);
            check(captured != null, "a healthy capability must stay available");
            check(captured.canReceive() && captured.canExtract(),
                    "healthy energy input and output flags must be preserved");

            backend.stored = 99;
            backend.capacity = 100;
            backend.failStored = true;
            backend.failCapacity = true;
            check(captured.getEnergyStored() == 12_345 && captured.getMaxEnergyStored() == 80_000,
                    "later HUD reads must retain the captured values after backend failure");

            backend.failReceive = true;
            check(!captured.canReceive() && captured.canExtract(),
                    "a failed receive flag must not suppress a healthy extract flag");
            backend.failReceive = false;
            backend.failExtract = true;
            check(captured.canReceive() && !captured.canExtract(),
                    "a failed extract flag must not suppress a healthy receive flag");
        } finally {
            installEnergyLookup(side -> null);
        }
    }

    private static void installEnergyLookup(Function<Direction, EnergyStorage> energyLookup) {
        StorageAccess.setLookup(new StorageAccess.Lookup() {
            @Override public ItemStorage item(Level level, BlockPos pos, Direction side) { return null; }
            @Override public FluidStorage fluid(Level level, BlockPos pos, Direction side) { return null; }
            @Override public EnergyStorage energy(Level level, BlockPos pos, Direction side) {
                return energyLookup.apply(side);
            }
        });
    }

    private static ClassCastException oritechFailure() {
        return new ClassCastException("class rearth.oritech.block.entity.addons.EnergyAcceptorAddonBlockEntity"
                + " cannot be cast to class rearth.oritech.util.MachineAddonController");
    }

    private static final class MutableBuffer implements EnergyStorage {
        private int stored = 12_345;
        private int capacity = 80_000;
        private boolean failStored;
        private boolean failCapacity;
        private boolean failReceive;
        private boolean failExtract;

        @Override public int getEnergyStored() {
            if (failStored) throw oritechFailure();
            return stored;
        }

        @Override public int getMaxEnergyStored() {
            if (failCapacity) throw oritechFailure();
            return capacity;
        }

        @Override public boolean canReceive() {
            if (failReceive) throw oritechFailure();
            return true;
        }

        @Override public boolean canExtract() {
            if (failExtract) throw oritechFailure();
            return true;
        }
    }

    private record Buffer(int stored, int capacity) implements EnergyStorage {
        @Override public int getEnergyStored() { return stored; }
        @Override public int getMaxEnergyStored() { return capacity; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
