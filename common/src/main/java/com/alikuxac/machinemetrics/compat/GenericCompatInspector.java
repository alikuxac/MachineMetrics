package com.alikuxac.machinemetrics.compat;

import java.util.Locale;

public final class GenericCompatInspector {

    public record Metrics(long energyStored, long energyCapacity, boolean energyAvailable, boolean active, boolean recognized) {
        public static final Metrics EMPTY = new Metrics(0L, 0L, false, false, false);
    }

    private static final String[] ENERGY_CONTAINERS = {
            "getGTElectricity", "getElectricity", "getEnergyContainer", "getEnergyStorage", "getEnergy"
    };
    private static final String[] ENERGY_FIELDS = {
            "gtElectricity", "electricity", "energyContainer", "energyStorage", "energy"
    };
    private static final String[] ENERGY_STORED = {
            "getEnergyStored", "getStoredEnergy", "getEnergy", "getStored"
    };
    private static final String[] ENERGY_CAPACITY = {
            "getMaxEnergyStored", "getEnergyCapacity", "getMaxEnergy", "getCapacity"
    };
    private static final String[] ACTIVE_METHODS = {
            "isActive", "isWorking", "isRecipeActive", "isBurning"
    };

    private GenericCompatInspector() {
    }

    public static Metrics inspect(Object machine, String namespace) {
        if (machine == null || namespace == null) {
            return Metrics.EMPTY;
        }
        String modId = namespace.toLowerCase(Locale.ROOT);
        boolean recognized = modId.equals(CompatRegistry.NAMESPACE_THERMAL)
                || modId.startsWith("thermal_")
                || modId.equals(CompatRegistry.NAMESPACE_MEKANISM)
                || modId.equals(CompatRegistry.NAMESPACE_GTCEU)
                || modId.equals(CompatRegistry.NAMESPACE_GREGTECH);
        if (!recognized) {
            return Metrics.EMPTY;
        }

        Object energy = firstValue(machine, ENERGY_CONTAINERS, ENERGY_FIELDS);
        if (energy == null) {
            energy = machine;
        }
        Long stored = energy instanceof Number number ? number.longValue() : readLong(energy, ENERGY_STORED);
        Long capacity = readLong(energy, ENERGY_CAPACITY);

        boolean active = readBoolean(machine, ACTIVE_METHODS);
        Object recipeLogic = firstValue(machine, new String[]{"getRecipeLogic"}, new String[]{"recipeLogic"});
        if (recipeLogic != null) {
            active |= readBoolean(recipeLogic, ACTIVE_METHODS);
        }

        return new Metrics(
                stored != null ? stored : 0L,
                capacity != null ? Math.max(0L, capacity) : 0L,
                stored != null || capacity != null,
                active,
                true);
    }

    private static Object firstValue(Object target, String[] methods, String[] fields) {
        Object value = Reflect.invokeSafe(Reflect.findMethodHandle(target.getClass(), methods), target);
        return value != null ? value : Reflect.getField(target, fields);
    }

    private static Long readLong(Object target, String... names) {
        Long value = Reflect.invokeLong(Reflect.findMethodHandle(target.getClass(), names), target);
        return value != null ? value : Reflect.getLongField(target, names);
    }

    private static boolean readBoolean(Object target, String... names) {
        Object value = Reflect.invokeSafe(Reflect.findMethodHandle(target.getClass(), names), target);
        if (value instanceof Boolean bool) {
            return bool;
        }
        value = Reflect.getField(target, names);
        return value instanceof Boolean bool && bool;
    }
}
