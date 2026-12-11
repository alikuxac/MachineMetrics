package com.alikuxac.machinemetrics.compat;

public final class MekanismGeneratorsInspectorTest {
    public static void main(String[] args) {
        check(GenericCompatInspector.inspect(new Object(), "mekanismgenerators").recognized(),
                "Mekanism Generators must enter the Mekanism compatibility route");
        var fission = inspect(new Tile(new FissionData()), "fission_reactor_casing");
        check(fission != null && fission.kind().equals("FISSION"),
                "Mekanism Generators fission casing must resolve its formed multiblock");
        check(fission.active() && fission.temperatureKelvin() == 975.5,
                "fission telemetry must use actual burning state and heat-capacitor temperature");
        check(fission.energyStoredJoules() == -1 && fission.productionJoulesPerTick() == -1,
                "fission heat must not be reported as electrical energy");

        var fusion = inspect(new Tile(new FusionData()), "fusion_reactor_controller");
        check(fusion != null && fusion.kind().equals("FUSION") && fusion.active(),
                "fusion controllers must expose formed reactor activity");
        check(fusion.temperatureKelvin() == 15_000_000.0 && fusion.energyStoredJoules() == 5_000L
                        && fusion.energyCapacityJoules() == 20_000L && fusion.productionJoulesPerTick() == 250L,
                "fusion telemetry must read plasma temperature, joule buffer and actual passive generation");

        var localFission = inspect(new Tile(new FissionData()), "fission_reactor_casing", true);
        check(localFission.active() && localFission.temperatureKelvin() == -1,
                "client-only fission must keep synced activity and omit unsynced temperature");
        var localFusion = inspect(new Tile(new FusionData()), "fusion_reactor_controller", true);
        check(localFusion.active() && localFusion.temperatureKelvin() == 15_000_000.0
                        && localFusion.energyStoredJoules() == -1 && localFusion.productionJoulesPerTick() == -1,
                "client-only fusion must show synced plasma temperature without inventing container data");

        var turbineData = new TurbineData();
        var turbine = inspect(new Tile(turbineData), "turbine_casing");
        check(turbine != null && turbine.kind().equals("TURBINE") && turbine.active(),
                "turbine activity must follow its actual production");
        check(turbine.temperatureKelvin() == -1 && turbine.energyStoredJoules() == 5_000L
                        && turbine.energyCapacityJoules() == 20_000L && turbine.productionJoulesPerTick() == 600L,
                "turbines must preserve joule units and omit unavailable temperature");
        turbineData.production = 0;
        check(!inspect(new Tile(turbineData), "turbine_valve").active(),
                "a turbine with no production must be idle");
        var localTurbine = inspect(new Tile(turbineData), "turbine_valve", true);
        check(localTurbine.active() && localTurbine.energyStoredJoules() == -1 && localTurbine.productionJoulesPerTick() == -1,
                "client-only turbine activity must use synced rotation rather than unsynced production");
        var nonMaster = new Tile(new FusionData());
        nonMaster.master = false;
        check(inspect(nonMaster, "fusion_reactor_frame", true) == null,
                "client-only non-master casings must omit unsynchronized default multiblock values");
        check(inspect(nonMaster, "fusion_reactor_frame") != null,
                "server inspection must read the shared multiblock from every formed casing");
        var nonMasterFission = new Tile(new FissionData());
        nonMasterFission.master = false;
        check(inspect(nonMasterFission, "fission_reactor_port", true).active(),
                "client fission activity is synchronized to every formed casing and port");
        var nonMasterTurbine = new Tile(turbineData);
        nonMasterTurbine.master = false;
        check(inspect(nonMasterTurbine, "turbine_valve", true) == null,
                "client turbine valves must omit rotation unless they are the synchronized master");

        var unformed = new FissionData();
        unformed.formed = false;
        check(inspect(new Tile(unformed), "fission_reactor_casing") == null,
                "unformed multiblocks must not expose stale reactor telemetry");
        check(inspect(new Object(), "fission_reactor_casing") == null,
                "unsupported tile layouts must be ignored");
        check(inspect(new Tile(new FissionData()), "heat_generator") == null,
                "ordinary generators must remain on their existing capability path");
        System.out.println("Mekanism Generators compatibility checks passed");
    }

    private record Snapshot(String kind, boolean active, double temperatureKelvin, long energyStoredJoules,
                            long energyCapacityJoules, long productionJoulesPerTick) {}

    private static Snapshot inspect(Object tile, String path) {
        return inspect(tile, path, false);
    }

    private static Snapshot inspect(Object tile, String path, boolean clientSide) {
        try {
            Class<?> inspector = Class.forName("com.alikuxac.machinemetrics.compat.mekanism.MekanismGeneratorsInspector");
            Object data = inspector.getMethod("inspect", Object.class, String.class, boolean.class).invoke(null, tile, path, clientSide);
            if (data == null) return null;
            Class<?> type = data.getClass();
            return new Snapshot(type.getMethod("kind").invoke(data).toString(),
                    (Boolean) type.getMethod("active").invoke(data),
                    (Double) type.getMethod("temperatureKelvin").invoke(data),
                    (Long) type.getMethod("energyStoredJoules").invoke(data),
                    (Long) type.getMethod("energyCapacityJoules").invoke(data),
                    (Long) type.getMethod("productionJoulesPerTick").invoke(data));
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Generator inspector must expose the supported metrics", failure);
        }
    }

    private interface MultiblockTile {
        Object multiblock();
        default Object getMultiblock() { return multiblock(); }
    }

    private static final class Tile implements MultiblockTile {
        private final Object multiblock;
        private boolean master = true;
        private Tile(Object multiblock) { this.multiblock = multiblock; }
        public Object multiblock() { return multiblock; }
        private boolean isMaster() { return master; }
    }

    private static final class HeatCapacitor {
        private final double temperature;
        private HeatCapacitor(double temperature) { this.temperature = temperature; }
        private double getTemperature() { return temperature; }
    }

    private static final class EnergyContainer {
        private long getEnergy() { return 5_000L; }
        private long getMaxEnergy() { return 20_000L; }
    }

    private static final class FissionData {
        private boolean formed = true;
        private final HeatCapacitor heatCapacitor = new HeatCapacitor(975.5);
        private boolean isFormed() { return formed; }
        private boolean isBurning() { return true; }
    }

    private static final class FusionData {
        private final HeatCapacitor heatCapacitor = new HeatCapacitor(1_500.0);
        private final EnergyContainer energyContainer = new EnergyContainer();
        private boolean isFormed() { return true; }
        private boolean isBurning() { return true; }
        private double getLastPlasmaTemp() { return 15_000_000.0; }
        private long getPassiveGeneration(boolean active, boolean current) { return current ? 250L : 1_000L; }
    }

    private static final class TurbineData {
        private final EnergyContainer energyContainer = new EnergyContainer();
        private long production = 600L;
        private float clientRotation = 0.25f;
        private boolean isFormed() { return true; }
        private long getProductionRate() { return production; }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
