package com.alikuxac.machinemetrics.compat;

import com.alikuxac.machinemetrics.telemetry.RecipeData;
import com.alikuxac.machinemetrics.telemetry.RecipeData.StallReason;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.ArrayList;
import java.util.List;

public final class GenericCompatInspector {

    public record Metrics(long energyStored, long energyCapacity, boolean energyAvailable, boolean active, boolean recognized,
                          RecipeData recipeData) {
        public static final Metrics EMPTY = new Metrics(0L, 0L, false, false, false, null);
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
            "isActive", "getActive", "isWorking", "isRecipeActive", "isBurning"
    };

    private GenericCompatInspector() {
    }

    public static Metrics inspect(Object machine, String namespace) {
        // The Thermal, Mekanism and GTCEu accessors target the 1.21.1 APIs.
        if (!CompatRegistry.isAdapterSupported("machine.recipe." + namespace)) {
            return Metrics.EMPTY;
        }
        if (machine == null || namespace == null) {
            return Metrics.EMPTY;
        }
        String modId = namespace.toLowerCase(Locale.ROOT);
        boolean recognized = modId.equals(CompatRegistry.NAMESPACE_THERMAL)
                || modId.startsWith("thermal_")
                || CompatRegistry.isMekanismNamespace(modId)
                || modId.equals(CompatRegistry.NAMESPACE_GTCEU)
                || modId.equals(CompatRegistry.NAMESPACE_GREGTECH);
        if (!recognized) {
            return Metrics.EMPTY;
        }

        Object metaMachine = firstValue(machine, new String[]{"getMetaMachine"}, new String[]{"metaMachine"});
        if (metaMachine != null) machine = metaMachine;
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
        Object recipeTarget = recipeLogic != null ? recipeLogic : machine;
        Object working = Reflect.invokeSafe(Reflect.findMethodHandle(recipeTarget.getClass(), "isWorking"), recipeTarget);
        if (working instanceof Boolean value) active = value;
        RecipeData recipe = readRecipe(recipeTarget, active);
        if ((modId.equals(CompatRegistry.NAMESPACE_THERMAL) || modId.startsWith("thermal_"))
                && !active && (recipe == null || !recipe.isStalled())) {
            StallReason reason = thermalStall(machine, stored);
            if (reason != StallReason.NONE) {
                recipe = new RecipeData(recipe != null ? recipe.progress() : 0,
                        recipe != null ? recipe.maxProgress() : 0, false, reason);
            }
        }

        return new Metrics(
                stored != null ? stored : 0L,
                capacity != null ? Math.max(0L, capacity) : 0L,
                stored != null || capacity != null,
                active,
                true,
                recipe);
    }

    private static RecipeData readRecipe(Object target, boolean active) {
        Long progress = readLong(target, "getProgress", "getOperatingTicks", "progress", "operatingTicks");
        Long max = readLong(target, "getMaxProgress", "getTicksRequired", "getDuration", "maxProgress", "ticksRequired", "duration", "processMax");
        if (progress == null && max != null) {
            Long remaining = readLong(target, "processRem", "process");
            if (remaining != null) {
                progress = max - remaining;
                if (!active && remaining <= 0) {
                    progress = 0L;
                    max = 0L;
                }
            }
        }

        boolean outputFull = readBoolean(target, "isOutputFull", "isOutputsFull", "outputFull", "outputsFull");
        boolean lowPower = readBoolean(target, "isInsufficientEnergy", "isNotEnoughEnergy", "insufficientEnergy", "notEnoughEnergy");
        boolean missingInput = readBoolean(target, "isMissingInput", "missingInput");
        List<Object> errors = new ArrayList<>();
        Object reportedErrors = firstValue(target, new String[]{"getRecipeErrors"}, new String[]{"recipeErrors"});
        if (reportedErrors instanceof Iterable<?> iterable) iterable.forEach(errors::add);
        Object errorTypes = Reflect.getField(target, "errorTypes");
        Object trackedErrors = Reflect.getField(target, "trackedErrors");
        if (errorTypes instanceof List<?> types && trackedErrors instanceof boolean[] tracked) {
            for (int i = 0; i < Math.min(types.size(), tracked.length); i++) {
                if (tracked[i]) errors.add(types.get(i));
            }
        }
        for (Object error : errors) {
            outputFull |= isError(error, "NOT_ENOUGH_OUTPUT_SPACE");
            lowPower |= isError(error, "NOT_ENOUGH_ENERGY");
            missingInput |= isError(error, "NOT_ENOUGH_INPUT", "NOT_ENOUGH_SECONDARY_INPUT", "NOT_ENOUGH_LEFT_INPUT",
                    "NOT_ENOUGH_RIGHT_INPUT", "INPUT_DOESNT_PRODUCE_OUTPUT");
        }
        Object failure = firstValue(target, new String[]{"getBestFailureReason"}, new String[]{"bestFailureReason"});
        if (failure instanceof Component component && component.getContents() instanceof TranslatableContents translation) {
            outputFull |= translation.getKey().equals("gtceu.recipe_logic.insufficient_out");
            if (translation.getKey().equals("gtceu.recipe_logic.insufficient_in")) {
                boolean energyFailure = component.getSiblings().stream().anyMatch(child ->
                        child.getContents() instanceof TranslatableContents text && text.getKey().equals("recipe.capability.eu.name"));
                lowPower |= energyFailure;
                missingInput |= !energyFailure;
            }
        }
        StallReason reason = outputFull ? StallReason.OUTPUT_FULL
                : lowPower ? StallReason.LOW_POWER : missingInput ? StallReason.MISSING_INPUT : StallReason.NONE;
        if ((progress == null || max == null || max <= 0) && reason == StallReason.NONE) return null;
        return new RecipeData(progress != null ? (int) Math.min(Integer.MAX_VALUE, Math.max(0, progress)) : 0,
                max != null ? (int) Math.min(Integer.MAX_VALUE, Math.max(0, max)) : 0, active, reason);
    }

    private static boolean isError(Object error, String... names) {
        if (error == null) return false;
        for (String name : names) {
            if (error instanceof Enum<?> value && value.name().equals(name)) return true;
            if (error == Reflect.getField(error, name)) return true;
        }
        return false;
    }

    private static StallReason thermalStall(Object machine, Long storedEnergy) {
        Object redstone = Reflect.getField(machine, "redstoneControl");
        if (redstone != null && Boolean.FALSE.equals(Reflect.invokeSafe(
                Reflect.findMethodHandle(redstone.getClass(), "getState"), redstone))) return StallReason.NONE;
        if (missingThermalInput(machine, "inputSlots", "itemInputCounts", "getCount")
                || missingThermalInput(machine, "inputTanks", "fluidInputCounts", "getAmount")) return StallReason.MISSING_INPUT;
        if (Boolean.TRUE.equals(allThermalContainers(machine, false, "inputSlots", "inputTanks"))) return StallReason.MISSING_INPUT;
        Object recipe = Reflect.getField(machine, "curRecipe");
        if (recipe != null && (blockedThermalOutput(machine, recipe, false) || blockedThermalOutput(machine, recipe, true))) {
            return StallReason.OUTPUT_FULL;
        }
        if (Boolean.TRUE.equals(allThermalContainers(machine, true, "outputSlots", "outputTanks"))) return StallReason.OUTPUT_FULL;
        Long perTick = readLong(machine, "processTick");
        if (storedEnergy != null && perTick != null && perTick > 0 && storedEnergy < perTick) return StallReason.LOW_POWER;
        if (recipe == null && Reflect.findFieldHandle(machine.getClass(), "curRecipe") != null
                && storedEnergy != null && perTick != null && perTick > 0
                && Boolean.FALSE.equals(allThermalContainers(machine, false, "inputSlots", "inputTanks"))) {
            return StallReason.MISSING_INPUT;
        }
        return StallReason.NONE;
    }

    private static boolean missingThermalInput(Object machine, String containersMethod, String countsField, String storedMethod) {
        Object containers = Reflect.invokeSafe(Reflect.findMethodHandle(machine.getClass(), containersMethod), machine);
        Object counts = Reflect.getField(machine, countsField);
        if (!(containers instanceof List<?> slots) || !(counts instanceof List<?> required)) return false;
        for (int i = 0; i < Math.min(slots.size(), required.size()); i++) {
            if (!(required.get(i) instanceof Number amount) || amount.longValue() <= 0 || slots.get(i) == null) continue;
            Long stored = readLong(slots.get(i), storedMethod);
            if (stored != null && stored < amount.longValue()) return true;
        }
        return false;
    }

    private static boolean blockedThermalOutput(Object machine, Object recipe, boolean fluid) {
        Class<?> inventoryType;
        try {
            inventoryType = Class.forName("cofh.thermal.lib.util.recipes.IMachineInventory", false, machine.getClass().getClassLoader());
        } catch (ClassNotFoundException ignored) {
            return false;
        }
        Object expected = Reflect.invokeSafe(Reflect.findMethodHandleTyped(recipe.getClass(), new Class<?>[]{inventoryType},
                fluid ? "getOutputFluids" : "getOutputItems"), recipe, machine);
        Object containers = Reflect.invokeSafe(Reflect.findMethodHandle(machine.getClass(), fluid ? "outputTanks" : "outputSlots"), machine);
        if (!(expected instanceof List<?> outputs) || !(containers instanceof List<?> slots)) return false;
        boolean[] used = new boolean[slots.size()];
        for (int j = 0; j < outputs.size(); j++) {
            Object output = outputs.get(j);
            boolean matched = false;
            for (int i = 0; i < slots.size(); i++) {
                if (used[i] || slots.get(i) == null) continue;
                Object slot = slots.get(i);
                Object stack = Reflect.invokeSafe(Reflect.findMethodHandle(slot.getClass(), fluid ? "getFluidStack" : "getItemStack"), slot);
                boolean fits;
                if (!fluid && stack instanceof ItemStack stored && output instanceof ItemStack result) {
                    fits = stored.getCount() <= stored.getMaxStackSize() - result.getCount()
                            && ItemStack.isSameItemSameComponents(stored, result);
                } else if (fluid && stack != null && output != null) {
                    Long capacity = readLong(slot, "getCapacity");
                    Long stored = readLong(slot, "getStored");
                    Long amount = readLong(output, "getAmount");
                    Object storedFluid = Reflect.invokeSafe(Reflect.findMethodHandle(stack.getClass(), "getFluid"), stack);
                    Object outputFluid = Reflect.invokeSafe(Reflect.findMethodHandle(output.getClass(), "getFluid"), output);
                    Object storedComponents = Reflect.invokeSafe(Reflect.findMethodHandle(stack.getClass(), "getComponents"), stack);
                    Object outputComponents = Reflect.invokeSafe(Reflect.findMethodHandle(output.getClass(), "getComponents"), output);
                    fits = capacity != null && stored != null && amount != null && capacity - stored >= amount
                            && storedFluid != null && storedFluid == outputFluid && java.util.Objects.equals(storedComponents, outputComponents);
                } else {
                    return false;
                }
                if (fits) { used[i] = true; matched = true; break; }
            }
            if (!matched) {
                for (int i = 0; i < slots.size(); i++) {
                    if (!used[i] && slots.get(i) != null && readBoolean(slots.get(i), "isEmpty")) {
                        used[i] = true;
                        matched = true;
                        break;
                    }
                }
            }
            if (!matched && (fluid || j == 0 || !readBoolean(machine, "secondaryNullFeature"))) return true;
        }
        return false;
    }

    private static Boolean allThermalContainers(Object machine, boolean full, String... methods) {
        boolean found = false;
        for (String method : methods) {
            Object containers = Reflect.invokeSafe(Reflect.findMethodHandle(machine.getClass(), method), machine);
            if (!(containers instanceof Iterable<?> iterable)) continue;
            for (Object container : iterable) {
                if (container == null) return null;
                found = true;
                if (full) {
                    Object isFull = Reflect.invokeSafe(Reflect.findMethodHandle(container.getClass(), "isFull"), container);
                    if (isFull instanceof Boolean value) {
                        if (!value) return false;
                    } else {
                        Long capacity = readLong(container, "getCapacity");
                        Long stored = readLong(container, "getStored");
                        if (capacity == null || stored == null || capacity <= 0) return null;
                        if (stored < capacity) return false;
                    }
                } else {
                    Object empty = Reflect.invokeSafe(Reflect.findMethodHandle(container.getClass(), "isEmpty"), container);
                    if (!(empty instanceof Boolean)) return null;
                    if (!Boolean.TRUE.equals(empty)) return false;
                }
            }
        }
        return found ? true : null;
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
