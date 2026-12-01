package com.alikuxac.machinemetrics.compat.mekanism;

import com.alikuxac.machinemetrics.compat.Reflect;
import com.alikuxac.machinemetrics.compat.CompatRegistry;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.util.Collection;
import java.util.Optional;

public class MekanismTransporterInspector {

    public record TransporterMetricData(
            boolean isTransporter,
            int currentItems,
            int maxCapacity,
            float throughputRate,
            int[] slotCounts,
            float[] sideItemCounts
    ) {
        public static final TransporterMetricData EMPTY = new TransporterMetricData(false, 0, 0, 0f, new int[0], new float[6]);
    }

    private static Boolean isMekanismLoaded = null;
    private static Class<?> transporterBaseClass = null;
    private static MethodHandle getTransmitterMethod = null;
    private static MethodHandle getTransitMethod = null;
    private static VarHandle tierField = null;
    private static MethodHandle getSpeedMethod = null;
    private static MethodHandle getPullAmountMethod = null;
    private static VarHandle itemStackField = null;
    private static MethodHandle getSideMethod = null;
    private static boolean initialized = false;

    private static synchronized void initReflection() {
        if (initialized) return;
        initialized = true;

        try {
            ClassLoader cl = MekanismTransporterInspector.class.getClassLoader();
            transporterBaseClass = Class.forName("mekanism.common.tile.transmitter.TileEntityLogisticalTransporterBase", false, cl);
            getTransmitterMethod = Reflect.findMethodHandle(transporterBaseClass, "getTransmitter");

            Class<?> logisticalTransporterClass = Class.forName("mekanism.common.content.network.transmitter.LogisticalTransporterBase", false, cl);
            getTransitMethod = Reflect.findMethodHandle(logisticalTransporterClass, "getTransit");
            tierField = Reflect.findFieldHandle(logisticalTransporterClass, "tier");

            Class<?> tierClass = Class.forName("mekanism.common.tier.TransporterTier", false, cl);
            getSpeedMethod = Reflect.findMethodHandle(tierClass, "getSpeed");
            getPullAmountMethod = Reflect.findMethodHandle(tierClass, "getPullAmount");

            Class<?> stackClass = Class.forName("mekanism.common.content.transporter.TransporterStack", false, cl);
            itemStackField = Reflect.findFieldHandle(stackClass, "itemStack", "stack");

            getSideMethod = Reflect.findMethodHandleTyped(stackClass, new Class<?>[] { logisticalTransporterClass }, "getSide");

            isMekanismLoaded = true;
        } catch (Throwable t) {
            isMekanismLoaded = false;
        }
    }

    public static boolean isTransporter(BlockEntity be) {
        if (be == null) return false;
        initReflection();
        if (isMekanismLoaded == null || !isMekanismLoaded || transporterBaseClass == null) {
            return false;
        }
        return transporterBaseClass.isInstance(be);
    }

    public static Optional<TransporterMetricData> inspect(BlockEntity be) {
        return CompatRegistry.runAdapter("mekanism.transporter", () -> inspectInternal(be), Optional.empty());
    }

    private static Optional<TransporterMetricData> inspectInternal(BlockEntity be) {
        if (!isTransporter(be)) {
            return Optional.empty();
        }

        try {
            Object transmitter = Reflect.invokeSafe(getTransmitterMethod, be);
            if (transmitter == null) {
                return Optional.empty();
            }

            Object tierObj = Reflect.readField(tierField, transmitter);
            int speed = 5;
            int pullAmount = 16;
            if (tierObj != null) {
                try {
                    Integer speedValue = Reflect.invokeInt(getSpeedMethod, tierObj);
                    if (speedValue != null) speed = speedValue;
                } catch (Throwable ignored) {
                }
                try {
                    Integer pullAmountValue = Reflect.invokeInt(getPullAmountMethod, tierObj);
                    if (pullAmountValue != null) pullAmount = pullAmountValue;
                } catch (Throwable ignored) {
                }
            }
            if (speed <= 0) speed = 5;
            if (pullAmount <= 0) pullAmount = 16;

            Object transitObj = Reflect.invokeSafe(getTransitMethod, transmitter);
            int currentItems = 0;
            IntArrayList slotCounts = new IntArrayList();
            float[] sideCounts = new float[6];

            if (transitObj instanceof Collection<?> transitCollection) {
                for (Object stackObj : transitCollection) {
                    if (stackObj == null) continue;
                    try {
                        ItemStack stack = (ItemStack) Reflect.readField(itemStackField, stackObj);
                        if (stack != null && !stack.isEmpty()) {
                            int count = stack.getCount();
                            currentItems += count;
                            slotCounts.add(count);

                            if (getSideMethod != null) {
                                try {
                                    Direction side = (Direction) Reflect.invokeSafe(getSideMethod, stackObj, transmitter);
                                    if (side != null) {
                                        sideCounts[side.ordinal()] += count;
                                    }
                                } catch (Throwable ignored) {
                                }
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }

            if (slotCounts.isEmpty()) {
                slotCounts.add(0);
            }

            int maxCapacity = Math.max(Math.max(64, pullAmount), currentItems);

            float blocksPerSecond = (float) speed / 5.0f;
            float throughputRate = (float) currentItems * blocksPerSecond;

            return Optional.of(new TransporterMetricData(
                    true,
                    currentItems,
                    maxCapacity,
                    throughputRate,
                    slotCounts.toIntArray(),
                    sideCounts
            ));
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }
}
