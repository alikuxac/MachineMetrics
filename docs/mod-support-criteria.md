# Mod Support Criteria

This branch targets Machine Metrics 0.7.0 for Minecraft 26.1.2 / NeoForge.

## Active adapters

| Integration | Coverage |
| :--- | :--- |
| Applied Energistics 2 | Network power, stability, channels, and cell storage |
| Oritech 2.x | Machine energy and recipe progress on the server, loaded addon controllers, battery/generator capability fallback; synced activity only on the client |
| Functional Storage / Storage Drawers | Stored items and drawer capacities |
| Sophisticated Storage | Display names, contents, and capacity |
| Jade / WTHIT / The One Probe | Duplicate title suppression and reflective overlay placement |
| Vanilla redstone | Block signals and state |

All other item, fluid, and energy data come from NeoForge 26.1.2 transfer handlers, through `StorageAccess` and `NeoForgeStorageLookup`. I/O direction probes use uncommitted transactions and roll back every attempted transfer.

## Disabled integrations

Create, Mekanism (including Generators), Thermal, and GTCEu adapters are disabled by `CompatRegistry.isAdapterSupported`. They return empty results even if matching classes are present. Mekanism chemical and heat facades have no references to the upstream API, and the compile-only API stub project has been removed.

The old KubeJS 2101.x plugin and discovery resource are omitted. KubeJS has 26.1.2 releases, but its 8.x API needs a separate integration port. The bridge stays inactive without a registered hook.

See the [26.1.2 migration guide](26.1.2-migration.md) for the support matrix and release-check date.

## Requirements for enabling an adapter

1. The upstream mod must publish a compatible Minecraft 26.1.2 / NeoForge build.
2. Public API or reflective accessors must be verified against that build.
3. Readings must map to supported metrics and omit unsynchronized or ambiguous state.
4. The adapter must work with its mod present and remain safe when absent, on both client and dedicated server.
5. Regression checks must cover the adapter and preserve generic storage fallback.

## Adapter rules

- Gate by registry namespace and the explicit support policy before touching optional APIs.
- Prefer missing data over inaccurate data.
- Return empty results on absent or incompatible optional APIs; never bundle upstream classes.
- Run specialized storage adapters before generic fallback when their API is verified.
- Isolate reflective calls with `CompatRegistry.runAdapter`, which disables a failing adapter for the session.
- Oritech isolates each public accessor independently so a transient controller/backend failure can recover on the next sample without discarding unrelated metrics. Its 2.x adapter reads `getAmountAsLong()`, `getCapacityAsLong()`, and `progress.get()`; it never invokes the addon's private cached-controller accessor.
- Keep loader capability access in the platform layer.
