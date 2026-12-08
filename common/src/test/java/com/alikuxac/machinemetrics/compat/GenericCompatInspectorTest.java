package com.alikuxac.machinemetrics.compat;

import com.alikuxac.machinemetrics.telemetry.RecipeData.StallReason;
import net.minecraft.network.chat.Component;

public final class GenericCompatInspectorTest {
    public static void main(String[] args) {
        Machine machine = new Machine();
        GenericCompatInspector.Metrics thermal = GenericCompatInspector.inspect(machine, "thermal");
        check(thermal.energyAvailable(), "Thermal machines must expose generic energy when a nested store exists");
        check(thermal.energyStored() == 321L, "the generic adapter must read stored energy");
        check(thermal.energyCapacity() == 900L, "the generic adapter must read energy capacity");

        GenericCompatInspector.Metrics gtceu = GenericCompatInspector.inspect(machine, "gtceu");
        check(gtceu.active(), "GTCEu recipe logic activity must feed the generic machine state");
        check(!GenericCompatInspector.inspect(machine, "unrelated").recognized(),
                "unrelated mods must not be interpreted as a supported adapter");
        var recipe = thermal.recipeData();
        check(recipe != null, "supported machines must expose recipe progress");
        check(recipe.progress() == 40,
                "recipe progress must come from the machine");
        check(recipe.maxProgress() == 200,
                "recipe duration must come from the machine");
        var mekanism = GenericCompatInspector.inspect(new MekanismMachine(), "mekanism").recipeData();
        check(mekanism.active(), "Mekanism activity must use getActive");
        check(mekanism.stallReason() == com.alikuxac.machinemetrics.telemetry.RecipeData.StallReason.MISSING_INPUT,
                "tracked Mekanism input errors must produce Missing Input");
        var thermalProgress = GenericCompatInspector.inspect(new ThermalMachine(), "thermal").recipeData();
        check(thermalProgress.progress() == 40 && thermalProgress.maxProgress() == 200,
                "Thermal remaining work must be converted to completed work");
        var stalledThermal = new ThermalMachine();
        stalledThermal.isActive = false;
        stalledThermal.output.full = true;
        check(GenericCompatInspector.inspect(stalledThermal, "thermal").recipeData().stallReason() == StallReason.OUTPUT_FULL,
                "full Thermal output slots must report Output Full");
        stalledThermal.output.full = false;
        stalledThermal.energy.stored = 0;
        check(GenericCompatInspector.inspect(stalledThermal, "thermal").recipeData().stallReason() == StallReason.LOW_POWER,
                "Thermal energy below the per-tick recipe requirement must report Low Power");
        stalledThermal.input.empty = true;
        check(GenericCompatInspector.inspect(stalledThermal, "thermal").recipeData().stallReason() == StallReason.MISSING_INPUT,
                "empty Thermal recipe inputs must report Missing Input");
        stalledThermal.input.empty = false;
        stalledThermal.output.full = true;
        var outputTank = new FluidTank();
        stalledThermal.outputTanks = java.util.List.of(outputTank);
        check(GenericCompatInspector.inspect(stalledThermal, "thermal").recipeData().stallReason() == StallReason.LOW_POWER,
                "an output tank with space must not be treated as full");
        outputTank.stored = 1000;
        check(GenericCompatInspector.inspect(stalledThermal, "thermal").recipeData().stallReason() == StallReason.OUTPUT_FULL,
                "Thermal fluid output fullness must use concrete capacity and stored getters");
        var stoppedThermal = new ThermalMachine();
        stoppedThermal.isActive = false;
        stoppedThermal.process = 0;
        check(GenericCompatInspector.inspect(stoppedThermal, "thermal").recipeData() == null,
                "a stopped Thermal machine must not show its stale duration as a completed recipe");
        var gtMachine = new MetaMachineBlockEntity();
        var gt = GenericCompatInspector.inspect(gtMachine, "gtceu").recipeData();
        check(gt != null && !gt.active() && gt.stallReason() == StallReason.LOW_POWER,
                "GT recipe waiting on EU must report Low Power and stop its ETA");
        gtMachine.metaMachine.recipeLogic.bestFailureReason = Component.translatable("gtceu.recipe_logic.insufficient_out");
        check(GenericCompatInspector.inspect(gtMachine, "gtceu").recipeData().stallReason() == StallReason.OUTPUT_FULL,
                "GT output failures must report Output Full");
        gtMachine.metaMachine.recipeLogic.bestFailureReason = Component.translatable("gtceu.recipe_logic.insufficient_in")
                .append(Component.translatable("recipe.capability.item.name"));
        check(GenericCompatInspector.inspect(gtMachine, "gtceu").recipeData().stallReason() == StallReason.MISSING_INPUT,
                "GT item input failures must report Missing Input");
        check(GenericCompatInspector.inspect(new Object(), "mekanism").recipeData() == null,
                "unsupported machine layouts must omit recipe data");
        System.out.println("Generic compatibility adapter checks passed");
    }

    private static final class Machine {
        private final EnergyContainer energy = new EnergyContainer();
        private final RecipeLogic recipeLogic = new RecipeLogic();
    }

    private static final class MekanismMachine {
        private int operatingTicks = 40;
        private int ticksRequired = 200;
        private final java.util.List<RecipeError> errorTypes = java.util.List.of(RecipeError.NOT_ENOUGH_SECONDARY_INPUT);
        private final boolean[] trackedErrors = {true};
        private boolean getActive() { return true; }
    }

    private static final class RecipeError {
        private static final RecipeError NOT_ENOUGH_SECONDARY_INPUT = new RecipeError();
    }

    private static final class ThermalMachine {
        private boolean isActive = true;
        private int process = 160;
        private int processMax = 200;
        private int processTick = 20;
        private final EnergyContainer energy = new EnergyContainer();
        private final Slot input = new Slot();
        private final Slot output = new Slot();
        private java.util.List<FluidTank> outputTanks = java.util.List.of();
        private java.util.List<Slot> inputSlots() { return java.util.List.of(input); }
        private java.util.List<Slot> outputSlots() { return java.util.List.of(output); }
        private java.util.List<FluidTank> outputTanks() { return outputTanks; }
    }

    private static final class Slot {
        private boolean empty;
        private boolean full;
        private boolean isEmpty() { return empty; }
        private boolean isFull() { return full; }
    }

    private static final class FluidTank {
        private int stored = 500;
        private int getCapacity() { return 1000; }
        private int getStored() { return stored; }
    }

    private static final class MetaMachineBlockEntity {
        private final MetaMachine metaMachine = new MetaMachine();
    }

    private static final class MetaMachine {
        private final WaitingRecipeLogic recipeLogic = new WaitingRecipeLogic();
    }

    private static final class WaitingRecipeLogic {
        private int progress = 40;
        private int duration = 200;
        private Component bestFailureReason = Component.translatable("gtceu.recipe_logic.insufficient_in")
                .append(": ").append(Component.translatable("recipe.capability.eu.name"));
        private boolean isActive() { return true; }
        private boolean isWorking() { return false; }
    }

    private static final class EnergyContainer {
        private long stored = 321L;

        private long getEnergyStored() {
            return stored;
        }

        private long getEnergyCapacity() {
            return 900L;
        }
    }

    private static final class RecipeLogic {
        private int getProgress() { return 40; }
        private int getMaxProgress() { return 200; }

        private boolean isActive() {
            return true;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
