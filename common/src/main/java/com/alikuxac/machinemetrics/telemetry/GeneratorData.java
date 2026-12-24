package com.alikuxac.machinemetrics.telemetry;

import java.util.Objects;

public record GeneratorData(Kind kind, boolean active, double temperatureKelvin, long energyStoredJoules,
                            long energyCapacityJoules, long productionJoulesPerTick) {
    public enum Kind { FISSION, FUSION, TURBINE }

    public GeneratorData {
        Objects.requireNonNull(kind);
        if (!Double.isFinite(temperatureKelvin) || temperatureKelvin < 0) temperatureKelvin = -1;
        energyStoredJoules = Math.max(-1, energyStoredJoules);
        energyCapacityJoules = Math.max(-1, energyCapacityJoules);
        productionJoulesPerTick = Math.max(-1, productionJoulesPerTick);
    }
}
