package com.alikuxac.machinemetrics.storage;

import com.alikuxac.machinemetrics.platform.storage.EnergyStorage;
import com.alikuxac.machinemetrics.platform.storage.FluidStorage;
import com.alikuxac.machinemetrics.platform.storage.ItemStorage;
import com.alikuxac.machinemetrics.platform.storage.StorageAccess;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.loading.LoadingModList;
import org.mockito.MockMakers;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public final class BlockCapacityReaderTest {
    private static final BlockPos POS = new BlockPos(15, 64, -12);

    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Level level = mock(Level.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        BlockEntity blockEntity = mock(BlockEntity.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        when(level.isLoaded(POS)).thenReturn(true);
        when(level.getBlockEntity(POS)).thenReturn(blockEntity);
        when(level.getBlockState(POS)).thenReturn(Blocks.IRON_BLOCK.defaultBlockState());

        installStorage(1, 99, true);
        for (Direction face : Direction.values()) {
            var capacity = BlockCapacityReader.readCapacity(level, POS, face);
            check(capacity.type() == BlockCapacityReader.StorageType.ENERGY,
                    "a charging slot must not replace the generator's energy buffer on " + face);
            check(capacity.current() == 12_345 && capacity.max() == 80_000,
                    "every face must report the actual stored FE and capacity: " + face);
        }
        check(BlockCapacityReader.readCapacity(level, POS).type() == BlockCapacityReader.StorageType.ENERGY,
                "an untargeted sample must select the same generator buffer");

        installStorage(9, 64, true);
        var inventory = BlockCapacityReader.readCapacity(level, POS, Direction.NORTH);
        check(inventory.type() == BlockCapacityReader.StorageType.ITEM && inventory.max() == 576,
                "a larger item inventory must keep its item capacity");

        installStorage(1, 99, false);
        var itemOnly = BlockCapacityReader.readCapacity(level, POS, Direction.NORTH);
        check(itemOnly.type() == BlockCapacityReader.StorageType.ITEM && itemOnly.max() == 99,
                "a small inventory without an energy buffer must remain item storage");
        System.out.println("Block capacity reader regression checks passed");
    }

    private static void installStorage(int slots, int slotLimit, boolean hasEnergy) {
        ItemStorage inventory = new ItemStorage() {
            @Override public int getSlots() { return slots; }
            @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return slotLimit; }
        };
        EnergyStorage buffer = new EnergyStorage() {
            @Override public int getEnergyStored() { return 12_345; }
            @Override public int getMaxEnergyStored() { return 80_000; }
        };
        StorageAccess.setLookup(new StorageAccess.Lookup() {
            @Override public ItemStorage item(Level level, BlockPos pos, Direction side) { return inventory; }
            @Override public FluidStorage fluid(Level level, BlockPos pos, Direction side) { return null; }
            @Override public EnergyStorage energy(Level level, BlockPos pos, Direction side) {
                return hasEnergy && side == Direction.DOWN ? buffer : null;
            }
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
