package com.alikuxac.machinemetrics.neoforge.platform;

import com.alikuxac.machinemetrics.TestBootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.mockito.Mockito;

public final class NeoForgeStorageLookupTest {
    public static void main(String[] args) {
        TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestBootstrap.bindStackableItems(Items.DIRT, Items.IRON_INGOT);
        Fluids.WATER.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);

        var items = new ItemStacksResourceHandler(2);
        var item = NeoForgeStorageLookup.wrapItem(items);
        check(item.canInsert() && !item.canExtract(), "empty item handler accepts insertion only");
        check(items.getAmountAsLong(0) == 0 && items.getAmountAsLong(1) == 0, "empty-slot probes must roll back");
        try (var transaction = Transaction.openRoot()) {
            items.insert(0, ItemResource.of(Items.IRON_INGOT), 20, transaction);
            transaction.commit();
        }
        check(item.getStackInSlot(0).getCount() == 20 && item.getSlotLimit(0) == 64, "item counts and capacity use transfer resources");
        check(item.canInsert() && item.canExtract(), "partially filled item handler supports both directions");
        check(items.getAmountAsLong(0) == 20, "successful item probes must not consume or create items");

        var fluids = new FluidStacksResourceHandler(1, 4000);
        var fluid = NeoForgeStorageLookup.wrapFluid(fluids);
        check(fluid.isTankEmpty(0) && fluid.getTankCapacity(0) == 4000, "empty tank retains capacity");
        check(fluid.canFill() && !fluid.canDrain(), "empty tank accepts filling only");
        check(fluids.getAmountAsLong(0) == 0, "water probe must not fill an empty tank");
        try (var transaction = Transaction.openRoot()) {
            fluids.insert(0, FluidResource.of(Fluids.WATER), 1000, transaction);
            transaction.commit();
        }
        check(fluid.getTankAmount(0) == 1000, "fluid resource exposes the stored amount");
        // Fluid type registration belongs to the FML lifecycle, outside this transfer fixture.
        var waterType = Mockito.mock(FluidType.class);
        Mockito.when(waterType.getDescription(Mockito.any(FluidStack.class))).thenReturn(Component.literal("Water"));
        try (var hooks = Mockito.mockStatic(CommonHooks.class)) {
            hooks.when(() -> CommonHooks.getVanillaFluidType(Fluids.WATER)).thenReturn(waterType);
            check(fluid.getTankName(0).equals("Water"), "fluid names use the registered fluid type");
        }
        check(fluid.canFill() && fluid.canDrain(), "partially filled tank supports both directions");
        check(fluids.getAmountAsLong(0) == 1000, "successful fluid probes must roll back");

        var buffer = new SimpleEnergyHandler(1000, 100, 100, 500);
        var energy = NeoForgeStorageLookup.wrapEnergy(buffer);
        check(energy.getEnergyStored() == 500 && energy.getMaxEnergyStored() == 1000, "energy values use the new handler API");
        check(energy.canReceive() && energy.canExtract(), "energy buffer supports both directions");
        check(buffer.getAmountAsLong() == 500, "energy probes must roll back");
        var inputOnly = NeoForgeStorageLookup.wrapEnergy(new SimpleEnergyHandler(1000, 100, 0, 500));
        check(inputOnly.canReceive() && !inputOnly.canExtract(), "energy sided restrictions must be preserved");
        check(NeoForgeStorageLookup.wrapItem(null) == null && NeoForgeStorageLookup.wrapFluid(null) == null
                && NeoForgeStorageLookup.wrapEnergy(null) == null, "missing capabilities remain absent");
        System.out.println("NeoForge transfer lookup checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
