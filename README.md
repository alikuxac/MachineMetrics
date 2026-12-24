# Machine Metrics

Machine Metrics is a client-side and server-synced telemetry HUD for Minecraft 26.1.2 on NeoForge. It shows real-time throughput, energy rates, and machine states without needing an external tooltip mod like Jade or WTHIT.

> **Note:** This mod is currently in beta. Features and network protocols may change between updates. Back up your worlds before updating.

**Documentation:** [https://docs.alikuxac.xyz/mods/machine-metrics](https://docs.alikuxac.xyz/mods/machine-metrics/)

---

### Features

- **Real-Time Throughput:** Measures transfer rates for items (Items/s), fluids (mB/s, B/s), and energy (FE/t).
- **Net Change:** Compares consecutive snapshots to show signed item, fluid, and energy changes in items/s, mB/t, and FE/t.
- **Compact HUD:** Shows up to two target metrics with active warnings. Recipe progress and net change keep their own rows.
- **Redstone Inspection:** Shows signals and state for supported vanilla redstone blocks.
- **Per-Side Tracking:** Checks individual block faces to show throughput per side.
- **Machine State Badges:**
  - `OPTIMAL`: Machine is processing or moving materials.
  - `STARVED`: Lacking input materials or power.
  - `CLOGGED`: Output buffer or connected pipe is full.
  - `IDLE`: Machine is inactive (throughput numbers hide automatically).
- **HUD Layout:**
  - Pin up to four machines and monitor their bottleneck states in a compact watchlist (server-configurable limit).
  - Auto-resizing box based on active lines.
  - Drag-and-drop position editor in the pause menu.
  - Preview panel for positioning without a machine target; Smart InfoHUD offset avoids active Jade, WTHIT, and The One Probe tooltips.
  - Switches between anchors (`TOP_LEFT`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_RIGHT`, `CROSSHAIR`).
  - Ignores static storage containers like chests, barrels, drawers, and AE2 cables.
- **Client & Server Sync:**
  - Works on vanilla or unmodded servers using client-side capability reads.
  - Syncs server-side measurements when installed on dedicated servers for higher precision.

---

### Compatibility

- **Standard Capabilities:** Reads item, fluid, and energy storage through NeoForge's 26.1.2 transfer-handler API.
- **Applied Energistics 2:** Network power, channels, stability, and cell storage.
- **Oritech 2.x:** Server-side machine energy and recipe progress, safe addon controller lookup, and battery/generator energy fallback. Client-only sampling shows synced activity; accurate energy and recipe progress require Machine Metrics on the server.
- **Storage Mods:** Dedicated adapters for Functional Storage, Storage Drawers, and Sophisticated Storage, with standard capability fallback.
- **Tooltip Mods:** Automatically hides the block title line when Jade, Waila, WTHIT, or The One Probe is installed.

Create, Mekanism (including Generators), Thermal, and GTCEu adapters are disabled on this Minecraft line. The KubeJS 2101.x plugin is omitted because it has not been ported to KubeJS 8.x. Their dedicated readings and settings are unavailable; standard item, fluid, and energy inspection remains available. See the [26.1.2 migration guide](docs/26.1.2-migration.md).

---

### Client & Server Setup

| Setup | Behavior |
| :--- | :--- |
| **Client and Server** | Full accuracy. The client requests metrics from the server, and the server samples block throughput and face rates directly. |
| **Client Only** | Works on vanilla and third-party servers without the mod. Samples block entities locally on the client. |
| **Server Only** | Idle. The server only samples blocks when clients send requests. Generates zero overhead without modded clients. |

---

### Controls & Configuration

- **Toggle HUD:** `H` (changeable in `Options -> Controls -> Key Binds`) or `/mm hud toggle`.
- **Commands:** See the [Command Reference](docs/commands.md) for HUD, pinning, diagnostics, and server administration.
- **Reload Client Config:** Save `config/machinemetrics-client.toml`, then run `/mm reload client` to apply changes without OP, cheats, or a restart.
- **Open HUD Editor:**
  - In Main Menu: Go to `Mods` -> select `Machine Metrics` -> click **Config**. Choose settings in **Display**, **Resources**, and **Machines**, or open **Position & Layout**.
  - In-Game: Press `ESC` and click **Machinemetrics HUD** in the top right.
- **Settings:**
  - HUD toggles, offsets, and presets: use the in-game settings. Custom compact text, colors, and thresholds: edit `config/machinemetrics-client.toml`.
  - Server metrics permissions and toggles: the active `machinemetrics-server.toml`, normally in the world's `serverconfig` folder.
  - See the [Configuration Guide](docs/configuration.md) for keys and compact template placeholders.
  - See [How Machine Metrics Gets Its Numbers](docs/data-flow.md) to read rates, storage, warnings, and pinned machines.

---

### Notes

- This is a personal side project. Updates come as time allows.
- No backports to older Minecraft versions or loaders are planned.
- Built for Minecraft 26.1.2, NeoForge 26.1.2.122 or newer, and Java 25.

---

### License

Available under the [MIT License](LICENSE).
