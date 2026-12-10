# Machine Metrics

Machine Metrics is a client-side and server-synced telemetry HUD for Minecraft. It shows real-time throughput, energy rates, and machine states without needing an external tooltip mod like Jade or WTHIT.

> **Note:** This mod is currently in beta. Features and network protocols may change between updates. Back up your worlds before updating.

**Documentation:** [https://docs.alikuxac.xyz/mods/machine-metrics](https://docs.alikuxac.xyz/mods/machine-metrics/)

---

### Features

- **Real-Time Throughput:** Measures transfer rates for items (Items/s), fluids (mB/s, B/s), and energy (FE/t).
- **Net Change:** Compares consecutive snapshots to show signed item, fluid, and energy changes in items/s, mB/t, and FE/t.
- **Compact HUD:** Shows up to two target metrics with active warnings. Recipe progress and net change keep their own rows.
- **Recipe Progress:** Shows progress and an estimated completion time for supported Mekanism, Thermal, and GTCEu machines. Warns about full outputs, low power, and missing inputs.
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

- **Standard Capabilities:** Works with any block using standard NeoForge or Forge capabilities (Item Handler, Fluid Handler, Energy Storage).
- **Create:** Kinetic speed (RPM), rotation direction, network stress, capacity (SU), overstress warning, and headroom.
- **Mekanism:** Chemical throughput and tank capacities (Gases, Infuse Types, Pigments, Slurries).
- **Tooltip Mods:** Automatically hides the block title line when Jade, Waila, WTHIT, or The One Probe is installed.
- **KubeJS (optional):** Soft dependency for KubeJS 2101.x on 1.21.1 (built against `2101.7.2`). See the [KubeJS Integration Guide](docs/kubejs-integration.md) for custom HUD metrics and stage gating.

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
- Built for NeoForge and Forge on 1.21.1.

---

### License

Available under the [MIT License](LICENSE).
