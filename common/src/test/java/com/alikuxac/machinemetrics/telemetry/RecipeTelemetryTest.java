package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.client.ClientTelemetryCache;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.compat.Reflect;
import com.alikuxac.machinemetrics.compat.GenericCompatInspector;
import com.alikuxac.machinemetrics.client.TelemetryHudRenderer;
import com.alikuxac.machinemetrics.client.MetricResolver;
import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector.RotationDirection;
import com.alikuxac.machinemetrics.network.SyncTelemetryPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;
import java.util.Map;
import static org.mockito.Mockito.mock;

public final class RecipeTelemetryTest {
    public static void main(String[] args) {
        var previous = new RecipeData(20, 200, true, RecipeData.StallReason.NONE);
        var current = new RecipeData(40, 200, true, RecipeData.StallReason.NONE);
        check(ClientTelemetryCache.calculateRecipeEta(current, previous, 1000) == 8,
                "20 work units per second with 160 remaining must yield eight seconds");
        check(ClientTelemetryCache.calculateRecipeEta(current, null, 1000) == -1, "one sample cannot establish an ETA");
        check(ClientTelemetryCache.calculateRecipeEta(current, current, 1000) == -1, "unchanged progress cannot establish an ETA");
        check(ClientTelemetryCache.calculateRecipeEta(previous, current, 1000) == -1, "a new recipe cycle must reset ETA");
        check(ClientTelemetryCache.calculateRecipeEta(current, previous, 0) == -1, "zero elapsed time must be safe");
        check(ClientTelemetryCache.calculateRecipeEta(current, previous, 3000) == -1, "expired samples must reset ETA");
        check(ClientTelemetryCache.calculateRecipeEta(new RecipeData(40, 400, true, null), previous, 1000) == -1,
                "a changed recipe duration must reset ETA");
        check(ClientTelemetryCache.calculateRecipeEta(new RecipeData(40, 200, false, null), previous, 1000) == -1,
                "a paused machine must hide ETA");
        for (var reason : RecipeData.StallReason.values()) {
            if (reason != RecipeData.StallReason.NONE) {
                check(ClientTelemetryCache.calculateRecipeEta(new RecipeData(40, 200, true, reason), previous, 1000) == -1,
                        "a stalled machine must hide ETA: " + reason);
            }
        }
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        checkThermalRecipeRequirements();
        Config.setFactory(() -> mock(Config.Builder.class, call -> {
            if (call.getMethod().getName().startsWith("define")) {
                return new Config.Value<Object>() {
                    private Object value = call.getArgument(1);
                    @Override public Object get() { return value; }
                    @Override public void set(Object value) { this.value = value; }
                };
            }
            if (call.getMethod().getName().equals("build")) return mock(Config.Spec.class);
            return call.getMock();
        }));
        var data = data(current);
        var update = Reflect.findMethodHandleTyped(ClientTelemetryCache.class,
                new Class<?>[]{BlockPos.class, TelemetryData.class, boolean.class, long.class}, "updateRecipeEta");
        check(Reflect.invokeLong(update, null, BlockPos.ZERO, data(previous), false, 1000L) == -1,
                "a first local observation must not invent an ETA");
        check(Reflect.invokeLong(update, null, BlockPos.ZERO, data, true, 1200L) == -1,
                "the first server observation must reset local ETA history");
        check(Reflect.invokeLong(update, null, BlockPos.ZERO, data(new RecipeData(60, 200, true, null)), true, 2200L) == 7,
                "two server observations must establish an ETA from server progress");
        check(Reflect.invokeLong(update, null, BlockPos.ZERO, data(new RecipeData(80, 200, true, null)), false, 2300L) == -1,
                "falling back to local sampling must reset server ETA history");
        ClientTelemetryCache.clear();
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var reason : RecipeData.StallReason.values()) {
                var recipe = new RecipeData(40, 200, true, reason);
                var sample = data(recipe);
                SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, sample));
                var decoded = SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData();
                check(recipe.equals(decoded.recipeData()), "sync must preserve recipe progress and stall reason: " + reason);
                check(!decoded.isEmpty(), "recipe telemetry alone must keep the HUD visible");
                check(!buf.isReadable(), "sync decoding must consume the entire recipe packet");
                buf.clear();
            }
            SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, TelemetryData.empty()));
            check(SyncTelemetryPayload.STREAM_CODEC.decode(buf).recipeData() == null, "unsupported machines must omit recipe data");
        } finally {
            buf.release();
        }
        check(data.hasSignificantDelta(data(previous)), "recipe progress changes must trigger a server sync");
        check(data.hasSignificantDelta(data(new RecipeData(40, 200, true, RecipeData.StallReason.LOW_POWER))),
                "stall changes must trigger a server sync even at unchanged progress");
        var lines = TelemetryHudRenderer.buildHudLines("Machine", data, null, 8);
        check(lines.stream().anyMatch(line -> line.text().getString().contains("20% (40 / 200)")
                && line.text().getString().contains("8s")), "HUD must display progress and recipe ETA together");
        ClientConfig.COMPACT_MODE.set(true);
        check(TelemetryHudRenderer.buildHudLines("Machine", data, null, 8).stream()
                .anyMatch(line -> line.text().getString().contains("20% (40 / 200)")),
                "compact HUD must retain recipe progress");
        ClientConfig.COMPACT_MODE.set(false);
        int previousColor = -1;
        for (var reason : List.of(RecipeData.StallReason.OUTPUT_FULL, RecipeData.StallReason.LOW_POWER, RecipeData.StallReason.MISSING_INPUT)) {
            var sample = data(new RecipeData(40, 200, false, reason));
            var badge = MetricResolver.getMachineStateComponent(sample);
            check(badge.getStyle().getColor().getValue() != previousColor, "stall badges must have distinct colors");
            previousColor = badge.getStyle().getColor().getValue();
            check(!badge.getString().equals(MetricResolver.getStateComponent(sample.bottleneckState()).getString()),
                    "stall badges must name the cause instead of the generic state");
        }
        System.out.println("Recipe telemetry checks passed");
    }

    private static TelemetryData data(RecipeData recipe) {
        return new TelemetryData(0, false, 0, false, "", 0, 0, 0, false, 0, false, "", 0, 0,
                0, 0, 0, 0, false, RotationDirection.STATIONARY,
                recipe.bottleneckState(), null, null, new float[18], (short) 0,
                false, 0, 0, 0, 0, 0, 0, (byte) 0, false, 0, 0, 0, 0, 0, (byte) 0,
                null, DirectionalIo.NONE, TelemetryData.BottleneckState.IDLE, 0, null, recipe);
    }

    private static void checkThermalRecipeRequirements() {
        var freshMachine = new ThermalMachine();
        freshMachine.curRecipe = null;
        freshMachine.itemInputCounts = List.of();
        check(GenericCompatInspector.inspect(freshMachine, "thermal").recipeData().stallReason() == RecipeData.StallReason.MISSING_INPUT,
                "powered Thermal machines without a matching recipe must report Missing Input before counts are cached");
        var machine = new ThermalMachine();
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.MISSING_INPUT,
                "a missing required secondary input must be reported when another input is present");
        machine.inputs.get(1).stack = new ItemStack(Items.COAL);
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.OUTPUT_FULL,
                "an incompatible partially filled output cannot accept the recipe's primary output");
        machine.outputs.get(1).stack = ItemStack.EMPTY;
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.NONE,
                "an empty secondary slot can accept the primary recipe output");
        machine.curRecipe.items = List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.IRON_INGOT));
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.OUTPUT_FULL,
                "two recipe outputs cannot reserve the same empty slot");
        machine.secondaryNullFeature = true;
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.NONE,
                "discardable secondary outputs must not block Thermal recipes");
        machine.curRecipe.items = List.of();
        machine.curRecipe.fluids = List.of(new FluidStackValue("water", 600));
        machine.tanks = List.of(new Tank());
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.OUTPUT_FULL,
                "a compatible occupied fluid tank needs room for the complete recipe output");
        machine.tanks.getFirst().stack.amount = 300;
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.NONE,
                "a compatible fluid tank with enough space must allow the recipe");

        machine.tanks = List.of();
        machine.curRecipe.fluids = List.of();
        machine.curRecipe.items = List.of(new ItemStack(Items.IRON_INGOT, 2));
        machine.outputs.getFirst().stack = new ItemStack(Items.IRON_INGOT, 63);
        machine.outputs.get(1).stack = new ItemStack(Items.COPPER_INGOT);
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.OUTPUT_FULL,
                "a matching item output needs room for the complete recipe output");
        machine.outputs.getFirst().stack = new ItemStack(Items.IRON_INGOT, 62);
        check(GenericCompatInspector.inspect(machine, "thermal").recipeData().stallReason() == RecipeData.StallReason.NONE,
                "a matching item output with exactly enough space must allow the recipe");
    }

    private static final class ThermalMachine implements cofh.thermal.lib.util.recipes.IMachineInventory {
        private boolean isActive = false;
        private int process = 160;
        private int processMax = 200;
        private List<Integer> itemInputCounts = List.of(1, 1);
        private final List<Slot> inputs = List.of(new Slot(new ItemStack(Items.RAW_IRON)), new Slot(ItemStack.EMPTY));
        private final List<Slot> outputs = List.of(new Slot(new ItemStack(Items.IRON_INGOT, 64)), new Slot(new ItemStack(Items.COPPER_INGOT)));
        private ThermalRecipe curRecipe = new ThermalRecipe();
        private int processTick = 20;
        private final Energy energy = new Energy();
        private boolean secondaryNullFeature;
        private List<Tank> tanks = List.of();
        private List<Slot> inputSlots() { return inputs; }
        private List<Slot> outputSlots() { return outputs; }
        private List<Tank> outputTanks() { return tanks; }
    }

    private static final class Energy {
        private long getEnergyStored() { return 1000; }
    }

    private static final class Slot {
        private ItemStack stack;
        private Slot(ItemStack stack) { this.stack = stack; }
        private boolean isEmpty() { return stack.isEmpty(); }
        private boolean isFull() { return stack.getCount() >= stack.getMaxStackSize(); }
        private int getCount() { return stack.getCount(); }
        private ItemStack getItemStack() { return stack; }
    }

    private static final class ThermalRecipe {
        private List<ItemStack> items = List.of(new ItemStack(Items.IRON_INGOT));
        private List<FluidStackValue> fluids = List.of();
        private List<ItemStack> getOutputItems(cofh.thermal.lib.util.recipes.IMachineInventory machine) {
            return items;
        }
        private List<FluidStackValue> getOutputFluids(cofh.thermal.lib.util.recipes.IMachineInventory machine) { return fluids; }
    }

    private static final class FluidStackValue {
        private final String fluid;
        private int amount;
        private FluidStackValue(String fluid, int amount) { this.fluid = fluid; this.amount = amount; }
        private Object getFluid() { return fluid; }
        private int getAmount() { return amount; }
    }

    private static final class Tank {
        private final FluidStackValue stack = new FluidStackValue("water", 500);
        private int getCapacity() { return 1000; }
        private int getStored() { return stack.amount; }
        private boolean isEmpty() { return stack.amount == 0; }
        private FluidStackValue getFluidStack() { return stack; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
