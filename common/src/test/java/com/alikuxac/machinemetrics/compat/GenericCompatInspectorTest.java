package com.alikuxac.machinemetrics.compat;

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
        System.out.println("Generic compatibility adapter checks passed");
    }

    private static final class Machine {
        private final EnergyContainer energy = new EnergyContainer();
        private final RecipeLogic recipeLogic = new RecipeLogic();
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
        private boolean isActive() {
            return true;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
