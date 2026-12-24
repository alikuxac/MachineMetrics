package com.alikuxac.machinemetrics.neoforge.platform;

import com.alikuxac.machinemetrics.platform.storage.EnergyStorage;
import com.alikuxac.machinemetrics.platform.storage.FluidStorage;
import com.alikuxac.machinemetrics.platform.storage.ItemStorage;
import com.alikuxac.machinemetrics.platform.storage.StorageAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class NeoForgeStorageLookup implements StorageAccess.Lookup {

    public static void install() {
        StorageAccess.setLookup(new NeoForgeStorageLookup());
    }

    @Override
    public ItemStorage item(Level level, BlockPos pos, Direction side) {
        return wrapItem(level.getCapability(Capabilities.Item.BLOCK, pos, side));
    }

    static ItemStorage wrapItem(ResourceHandler<ItemResource> handler) {
        if (handler == null) return null;
        return new ItemStorage() {
            @Override public int getSlots() { return handler.size(); }
            @Override public ItemStack getStackInSlot(int slot) {
                return handler.getResource(slot).toStack(handler.getAmountAsInt(slot));
            }
            @Override public int getSlotLimit(int slot) {
                return handler.getCapacityAsInt(slot, handler.getResource(slot));
            }
            @Override public boolean canInsert() { return probe(handler, ItemResource.of(Items.DIRT), true); }
            @Override public boolean canExtract() { return probe(handler, ItemResource.EMPTY, false); }
        };
    }

    @Override
    public FluidStorage fluid(Level level, BlockPos pos, Direction side) {
        return wrapFluid(level.getCapability(Capabilities.Fluid.BLOCK, pos, side));
    }

    static FluidStorage wrapFluid(ResourceHandler<FluidResource> handler) {
        if (handler == null) return null;
        return new FluidStorage() {
            @Override public int getTanks() { return handler.size(); }
            @Override public long getTankCapacity(int tank) {
                return handler.getCapacityAsLong(tank, handler.getResource(tank));
            }
            @Override public boolean isTankEmpty(int tank) {
                return handler.getResource(tank).isEmpty() || handler.getAmountAsLong(tank) == 0;
            }
            @Override public long getTankAmount(int tank) { return handler.getAmountAsLong(tank); }
            @Override public String getTankName(int tank) { return handler.getResource(tank).getHoverName().getString(); }
            @Override public boolean canFill() { return probe(handler, FluidResource.of(Fluids.WATER), true); }
            @Override public boolean canDrain() { return probe(handler, FluidResource.EMPTY, false); }
        };
    }

    /** Each probe rolls back before returning, including a successful transfer. */
    private static <T extends Resource> boolean probe(ResourceHandler<T> handler, T emptySlotProbe, boolean insert) {
        for (int slot = 0; slot < handler.size(); slot++) {
            T resource = handler.getResource(slot);
            if (resource.isEmpty()) resource = emptySlotProbe;
            if (resource.isEmpty()) continue;
            try (Transaction transaction = Transaction.openRoot()) {
                int transferred = insert ? handler.insert(slot, resource, 1, transaction)
                        : handler.extract(slot, resource, 1, transaction);
                if (transferred > 0) return true;
            }
        }
        return false;
    }

    @Override
    public EnergyStorage energy(Level level, BlockPos pos, Direction side) {
        return wrapEnergy(level.getCapability(Capabilities.Energy.BLOCK, pos, side));
    }

    static EnergyStorage wrapEnergy(EnergyHandler handler) {
        if (handler == null) return null;
        return new EnergyStorage() {
            @Override public int getEnergyStored() { return handler.getAmountAsInt(); }
            @Override public int getMaxEnergyStored() { return handler.getCapacityAsInt(); }
            @Override public boolean canReceive() {
                try (Transaction transaction = Transaction.openRoot()) {
                    return handler.insert(1, transaction) > 0;
                }
            }
            @Override public boolean canExtract() {
                try (Transaction transaction = Transaction.openRoot()) {
                    return handler.extract(1, transaction) > 0;
                }
            }
        };
    }
}
