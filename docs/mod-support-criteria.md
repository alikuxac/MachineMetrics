# Mod Support Criteria

Machine Metrics provides dedicated adapters for selected high-traffic mods and relies on standard capability inspection for everything else. This document outlines active mod support and the requirements for adding new adapters.

---

## Support Tiers

| Tier | Coverage | Mechanism | Maintenance Cost |
| :--- | :--- | :--- | :--- |
| **Tier 1: Dedicated** | Full metrics for target mod | Dedicated adapter in `compat/`, gated by `Class.forName` | Code updates per mod version |
| **Tier 2: Generic** | Standard capabilities | `BlockCapacityReader` fallback | None |
| **Tier 3: Community** | Contributed niche mods | Reflection heuristics | Review and merge |

Tier 2 applies automatically to any block exposing item, fluid, or energy capabilities. Blocks without dedicated adapters run on this fallback. Loader-agnostic capability access goes through the `platform.storage` abstraction (`StorageAccess` + `ItemStorage`/`FluidStorage`/`EnergyStorage`), implemented per loader (`NeoForgeStorageLookup`, `ForgeStorageLookup`), so adapters and readers compiled in `common/` never reference `net.neoforged.*` or `net.minecraftforge.*` directly.

---

## Supported Mods (Tier 1)

| Mod | Namespace | Adapter | Detection Gate |
| :--- | :--- | :--- | :--- |
| **Applied Energistics 2** | `appeng` | `AE2NetworkInspector` | `appeng.api.networking.IGridNode` |
| **Mekanism** | `mekanism` | `MekanismChemicalInspector`, `MekanismTransporterInspector`, `MekanismHeatInspector` | `mekanism.api.chemical.IChemicalHandler`, `mekanism.api.heat.IHeatHandler` |
| **Mekanism Generators** | `mekanismgenerators` | `MekanismGeneratorsInspector` | Formed reactor/turbine multiblock |
| **Oritech** | `oritech` | `OritechInspector` | Public machine API |
| **Create** | `create` | `CreateKineticInspector` | `com.simibubi.create.content.kinetics.base.KineticBlockEntity` |
| **Functional Storage** | `functionalstorage` | `DrawerStorageAdapter` | `com.buuz135.functionalstorage.block.tile.ControllableDrawerTile` |
| **Storage Drawers** | `storagedrawers` | `DrawerStorageAdapter` | `com.jaquadro.minecraft.storagedrawers.api.storage.IDrawerGroup` |
| **Sophisticated Storage** | `sophisticatedstorage` | `SophisticatedStorageAdapter` | Namespace match |

Tier 1 detection combines `CompatRegistry` namespace checks with reflective class checks. Adapters stay inert when their target mod is absent and introduce no compile-time dependencies.

### Mekanism Generators readings

The Generators adapter reads a casing, port, valve, or controller's formed multiblock. It uses cached reflective handles and reports native Mekanism units separately from Forge Energy:

| Structure | Server readings | Client-only readings |
| :--- | :--- | :--- |
| Fission Reactor | Burning state and heat-capacitor temperature in K | Burning state |
| Fusion Reactor | Burning state, plasma temperature in K, stored/capacity in J, passive generation in J/t | Burning state and plasma temperature in K |
| Industrial Turbine | Producing state, stored/capacity in J, generation in J/t | Rotation activity |

Unformed structures omit generator telemetry. Client-only Fusion and Turbine readings require the multiblock's rendering master tile (the controller for Fusion); other casings omit these readings because their local state is not synchronized. Fission activity is synchronized to all formed casings and ports. Client-only inspection also omits buffers, production rates, and fission temperature because Mekanism's world update packets do not synchronize those values; it does not display their default zero values as measurements. The server's energy permission and the client's energy display setting also apply to these readings.

### Oritech readings

Oritech's public API reports machine energy in RF, the same energy scale used by the HUD's FE display. Server sampling reads energy, active state, and recipe progress from the public machine API. Client-only sampling shows active state because Oritech syncs its energy buffer and active recipe only while a machine GUI is open. Energy acceptor addons resolve their linked machine through the public controller position, and the adapter checks that the controller is loaded before reading it.

The accessors are verified against Mekanism `v1.21.1-10.7.9.72`: [FissionReactorMultiblockData](https://github.com/mekanism/Mekanism/blob/v1.21.1-10.7.9.72/src/generators/java/mekanism/generators/common/content/fission/FissionReactorMultiblockData.java), [FusionReactorMultiblockData](https://github.com/mekanism/Mekanism/blob/v1.21.1-10.7.9.72/src/generators/java/mekanism/generators/common/content/fusion/FusionReactorMultiblockData.java), and [TurbineMultiblockData](https://github.com/mekanism/Mekanism/blob/v1.21.1-10.7.9.72/src/generators/java/mekanism/generators/common/content/turbine/TurbineMultiblockData.java).

---

## Acceptance Criteria for New Mods

A mod requires a dedicated adapter only when it meets all five criteria:

1. **Exposes an API or accessor.** The mod provides interfaces, an `api.*` package, or accessible internal state. Blocks that only expose standard capabilities already work under Tier 2.
2. **Maps to supported HUD metrics.** Telemetry must fit items, fluids, energy, chemicals, kinetics, networks, or container capacity.
3. **Provides stable reflection targets.** Class and method names must remain consistent across releases. Official API methods take precedence over internal fields.
4. **Maintains high player adoption.** The mod appears in major modpacks or shows high download volume to justify maintenance.
5. **Functions on NeoForge and Forge.** Shared adapters live in `common/` and must pass verification on both loaders.

---

## Design Rules for Adapters

- **Prefer missing data over inaccurate data.** Return `Optional.empty()` to trigger generic fallback when state is ambiguous.
- **Run adapter reflection before generic capability checks.** Specialized inspectors extract accurate drawer and tank structures that generic readers misidentify.
- **Isolate reflection calls in `Throwable` try-catch blocks.** Missing classes or altered signatures must fall back to Tier 2 without throwing uncaught errors.
- **Key mod detection by block registry namespace.** Registry namespaces survive internal package moves and remain identical across mod loaders.
- **Use method-name candidate arrays for reflection targets.** Fallback name arrays allow adapters to tolerate minor upstream renames without modifying core samplers.

---

## Requesting a Mod

New mod requests are checked against these criteria. Qualifying mods receive an adapter under `common/src/main/java/com/alikuxac/machinemetrics/compat/<mod>/`. Unqualified mods continue through Tier 2 capability probing.

---

## Scaling Note

`CompatRegistry` uses explicit namespace constants and `isXBlock` methods. When total supported mods exceeds ten, migrate to a namespace-to-inspector dispatch map so new additions require a single registration entry.
