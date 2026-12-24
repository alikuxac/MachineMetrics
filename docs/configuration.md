# Configuration Guide

Choose what appears on your HUD in **Mods > Machine Metrics > Config**. Use the client config file for custom compact text, colors, and warning thresholds. These settings apply to your game; the server controls which readings it shares.

This guide targets 0.7.0 for Minecraft 26.1.2 / NeoForge. Create, Mekanism, Thermal, GTCEu, and the KubeJS plugin are disabled. Legacy chemical and kinetic config keys remain readable, but cannot enable those adapters. Their controls and presets are hidden. Oritech 2.x is enabled; full energy and recipe readings require Machine Metrics on the server and follow the existing energy permission.

---

## In-Game Configuration

The client configuration screen is available from the loader's Mods menu:

1. Open `Mods` from the main menu.
2. Select `Machine Metrics`.
3. Click **Config**.

Choose a tab to find the settings you want:

| Tab | Settings |
| :--- | :--- |
| **Display** | HUD visibility, machine name, status badge, compact mode, number abbreviations such as `1.2M`, and Smart InfoHUD offset. |
| **Resources** | Item, fluid, and energy rates; storage capacity; time to full or empty. |
| **Machines** | Targeted face I/O, Redstone, and AE2 power. |

Switching tabs keeps your changes. Click **Done** to save and close the screen, or **Position & Layout** to move and resize the HUD. For custom text, see [Compact mode](#compact-mode-formatting).

## HUD Position Editor

Configure HUD placement and presets directly in-game without editing config files:

- **Mods menu**: Open `Machine Metrics` > **Config** and then click **Position & Layout**.
- **Pause menu**: Open the pause menu (`ESC`) and click **Machinemetrics HUD** in the top-right corner.
- **Command**: Run `/mm hud position`.

### Controls

| Control | Action | Description |
| :--- | :--- | :--- |
| **Drag HUD** | Click and drag | Moves HUD across the screen. Offsets calculate from the active anchor. |
| **Anchor** | Click button | Cycles anchor points: `TOP_LEFT`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_RIGHT`, `CROSSHAIR`. |
| **Reset** | Click button | Resets offsets to defaults (`x: 10`, `y: 10`). |
| **Block Name** | Click toggle | Toggles the targeted block name line on or off. |
| **Preset** | Click button | Applies a layout preset. |
| **Pin Target** | Press key (`P` by default) | Pins or unpins the targeted machine telemetry overlay on screen. |

The editor saves when you close it. Smart InfoHUD offset stays off while you drag the preview, then resumes in game.

### Presets

- **Full Diagnostic**: Shows title, status badges, items, fluids, energy, and all installed mod metrics.
- **Minimalist Bar**: Enables compact mode with an adaptive summary. Recipe progress and net-change rows still appear when the target provides them.
- **Create Only**: Shows rotational speed, direction, network stress, and headroom (requires Create).
- **Chemicals Only**: Shows chemical throughput, chemical name, and container capacities (requires Mekanism).
- **Energy Only**: Shows Forge Energy throughput (`FE/t`).
- **Items Only**: Shows item transfer rate (`Items/s`).
- **Fluids Only**: Shows fluid transfer rate and, on tanks, fluid name with fill/capacity (`mB/s` or `B/s`).

---

## Client Config (`config/machinemetrics-client.toml`)

Open this file in your Minecraft instance's `config` folder for custom text, colors, warning thresholds, inspection tools, and spyglass distance. The file keeps short section labels; the options and examples are documented here.

Close the in-game settings screen before editing the file. Save your edits, then run `/mm reload client` to apply them without restarting. This command works without OP or cheats, including in multiplayer. If the file cannot be read or parsed, the command reports an error and keeps the previous settings. Check `logs/latest.log`, fix the file, and run the command again.

Edit keys inside their existing sections. Each TOML example below shows part of the file; adding a second `[hud]` or `[formatting]` section makes the file invalid.

### HUD Placement (`[hud]`)

```toml
[hud]
  # Enable or disable HUD rendering
  hud_enabled = true
  # Anchor point: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CROSSHAIR
  hud_anchor = "TOP_LEFT"
  # Horizontal and vertical offsets from anchor (range: -4000 to 4000)
  hud_x_offset = 10
  hud_y_offset = 10
  # HUD scale multiplier (range: 0.5 to 3.0)
  hudScale = 1.0
  # Move below or beside active Jade, WTHIT, or The One Probe tooltips
  smart_infohud_offset = true
  # Background opacity (0 = transparent, 255 = opaque)
  background_opacity = 144
  # Background and border colors in ARGB/RGB hex
  background_color = "#90000000"
  border_color = "#FF00FFCC"
  pinned_border_color = "#FFFFD700"
```

### Metric Toggles (`[elements]`)

| Config Key | Default | Description |
| :--- | :--- | :--- |
| `show_machine_title` | `true` | Shows targeted block or machine name. |
| `auto_hide_title_with_info_mods` | `true` | Hides title line when Jade, WAILA, WTHIT, or The One Probe is installed. |
| `auto_hide_redundant_with_info_mods` | `true` | Hides zero-rate metrics when Jade, WAILA, WTHIT, or The One Probe is installed. |
| `show_status_badge` | `true` | Shows bottleneck state (`OPTIMAL`, `STARVED`, `CLOGGED`, `IDLE`). |
| `show_items_throughput` | `true` | Shows item transfer throughput (`Items/s`). |
| `show_fluids_throughput` | `true` | Shows fluid transfer throughput (`mB/s` or `B/s`), plus fluid name and fill/capacity on tanks. |
| `show_chemicals_throughput` | `true` | Shows Mekanism chemical throughput, chemical name, and tank fill/capacity. |
| `show_speed` | `true` | Shows Create rotational speed (`RPM`). |
| `show_rotation_direction` | `true` | Shows Create rotation direction (`CW ↻` or `CCW ↺`). |
| `show_local_impact` | `true` | Shows local block kinetic stress draw (`SU`). |
| `show_network_stress` | `true` | Shows total network kinetic stress and capacity (`SU`). |
| `show_headroom` | `true` | Shows remaining network kinetic capacity. |
| `show_energy_fe` | `true` | Shows Forge Energy transfer rate (`FE/t`) and Mekanism generator details when available. |
| `show_sides` | `true` | Shows directional per-face transfer rates when active. |
| `show_ae2_power` | `true` | Shows AE2 network power rate and buffer fill percentage. |
| `show_ae2_stability` | `true` | Shows AE2 grid stability state and brownout warnings. |
| `auto_hide_ae2_channels_with_infohud` | `true` | Hides AE2 channel count when Jade, WAILA, WTHIT, or The One Probe provides it. |
| `show_ae2_channels` | `true` | Shows AE2 node used and max channels. |
| `ae2_power_unit` | `"AE"` | Power unit for AE2 metrics: `"AE"`, `"FE"`, or `"AUTO"` to follow the AE2 client button. |
| `show_storage_capacity` | `true` | Shows container capacity progress bar. |
| `show_time_to_full` | `true` | Shows estimated time until storage fills or empties (ETA). |
| `show_targeted_face_io` | `true` | Shows targeted face directional I/O (`▶ [FACE] [I/O]`) and bottleneck diagnostics. |
| `show_redstone` | `true` | Shows wire strength, repeater delay and lock state, comparator mode and output, Crafter slots/state/cooldown, and copper bulb state. The comparator's expected output is also shown. The server-provided Crafter cooldown lasts six game ticks (about 0.3 seconds at 20 TPS); client-only readings do not include it. |

Smart InfoHUD offset moves the HUD around overlapping Jade, WTHIT, or The One Probe tooltips when there is room. Your saved position stays the same. The position editor uses sample readings when no machine data is available.

The `Net change` row shows whether stored resources are increasing or decreasing. Its item, fluid, and energy values follow the matching metric toggles. See [Reading the numbers](data-flow.md#reading-the-numbers) for units and examples.

### Thresholds & Compact Settings (`[formatting]`)

```toml
[formatting]
  compact_mode = false
  compact_numbers = true
  compact_template = "{name} | {summary}"

  # Storage capacity warning and critical percentage thresholds
  storage_warning_threshold = 80.0
  storage_critical_threshold = 95.0

  # ETA alert thresholds in seconds
  eta_warning_threshold_seconds = 60
  eta_critical_threshold_seconds = 15
```

Storage thresholds accept percentages from `0` to `100`. ETA thresholds accept seconds from `1` to `3600`.

### Storage Progress Bar & ETA Behavior

- **Progress Bar**: `[████░░░░░░] 41.9% (1,450 / 3,456)` (10 blocks, 1 block = 10%)
  - Standard containers display exact slot or item counts up to 10M, and compact metric units (`10.5M`) above.
  - Infinite or creative containers render as `[██████████] ∞% (∞ / ∞)`.
  - Color thresholds:
    - `< storage_warning_threshold` (default 80%): `storageNormalColor` (`#55FF55`)
    - `storage_warning_threshold` to `storage_critical_threshold` (80% to 95%): `storageWarningColor` (`#FFA726`)
    - `≥ storage_critical_threshold` (default 95%): `storageCriticalColor` (`#FF5555`)
- **ETA Status Line**:
  - `Full in: <time>` when filling, `Empty in: <time>` when draining.
  - Formats duration using up to 3 non-zero units across years, months, days, hours, minutes, and seconds (for example: `45s`, `2m 40s`, `1h 15m 10s`, `3d 4h 12m`, `1y 2mo 5d`).
  - Color thresholds:
    - `≥ eta_warning_threshold_seconds` (default 60s): `etaNormalColor` (`#55FF55`)
    - `< eta_warning_threshold_seconds`: `etaWarningColor` (`#FFA726`)
    - `< eta_critical_threshold_seconds` (default 15s): flashes between `etaCriticalColor` (`#FF3333`) and `etaWarningColor` at 2.5 Hz.
  - When transfer rate is 0, the HUD omits the ETA line.
- **Transport Cables**:
  - Item transport cables (such as Mekanism logistical transporters) display active in-flight items against standard stack capacity (64 items).
  - The sampler holds net rate at 0 for in-transit items to suppress false empty or full ETA alerts while items pass through.

### Inspection Gate & Zoom Mode (`[inspection]`)

Control item gating requirements and extended spyglass reach:

```toml
[inspection]
  # Require holding an inspection item (wrench, spyglass, etc.) to view HUD and poll server
  requireInspectionItem = false
  # List of valid item IDs or item tags (prefixed with #) for inspection requirement
  inspectionItemTags = ["#c:tools/wrench", "minecraft:spyglass"]
  # Raycast distance (in blocks) when zooming through a Spyglass (range: 4.0 to 64.0)
  spyglassRaycastDistance = 32.0
```

- **Inspection Gate**: When `requireInspectionItem = true`, the HUD only activates if the player holds an item matching `inspectionItemTags` in either the main hand or offhand. Otherwise, the client hides the HUD and stops sending telemetry requests.
- **Spyglass Zoom**: Look through a spyglass to inspect machines up to `spyglassRaycastDistance` blocks away (default 32). Server inspection limits still apply.

### Block Outline (`[inWorldBoundingBox]`)

```toml
[inWorldBoundingBox]
  enableInWorldBoundingBox = true
```

Colors the selected block's outline to match its machine status. Set `enableInWorldBoundingBox` to `false` to use the normal outline.

### Pinned Target Watchlist

- **Hotkey**: Press `P` by default while targeting a block to pin its telemetry. Check or change the binding under **Options > Controls > Machine Metrics > Pin/Freeze Target Telemetry**.
- **Pinned panel**: Appears below the machine you are looking at, with a `[PINNED]` badge and `pinned_border_color` (`#FFFFD700`) border.
- **Updates**: The watchlist refreshes four times a second while you look away or inspect other blocks.
- **Multiple Machines**: Pin up to four machines. Press the pin key on a pinned machine to remove only that machine; press it while looking into empty space, or use `/mm pin clear`, to clear the watchlist. `/mm pin pos <x> <y> <z>` adds a loaded target without replacing existing pins.
- **Watchlist HUD**: Two or more pins use compact rows with machine names, coordinates, and status. Active `STARVED`, `CLOGGED`, and `OVERLOADED` bottlenecks use bold text and an `!` marker. A single pin uses your current HUD layout.
- **Server Limit**: `sync.max_pinned_targets` in `machinemetrics-server.toml` defaults to `4` (range `1-4`). The server enforces and sends this limit to clients. Lowering it retains the oldest pins. Existing distance, loaded-chunk, rate, and inspection restrictions still apply. Client-only installations use a four-machine limit.
- **Auto-Unpin**: Automatically unpins if the block entity is broken/replaced, leaves chunk render distance, or the player changes dimensions.

### Colors (`[colors]`)

Colors accept `#RRGGBB` or `#AARRGGBB` hex values:

```toml
[colors]
  headerColor = "#00FFCC"
  itemsColor = "#FFD54F"
  fluidsColor = "#4FC3F7"
  chemicalsColor = "#AEEA00"
  kineticColor = "#FF9E59"
  energyPositiveColor = "#69F0AE"
  energyNegativeColor = "#FF5252"
  energyNeutralColor = "#E040FB"
  sidesColor = "#69F0AE"
  ae2PowerColor = "#A259FF"
  ae2BrownoutColor = "#FF3333"

  # Storage capacity & ETA
  storageNormalColor = "#55FF55"
  storageWarningColor = "#FFA726"
  storageCriticalColor = "#FF5555"
  etaNormalColor = "#55FF55"
  etaWarningColor = "#FFA726"
  etaCriticalColor = "#FF3333"

  # Bottleneck states
  stateOptimalColor = "#55FF55"
  stateStarvedColor = "#FFFF55"
  stateCloggedColor = "#FF5555"
  stateOverloadedColor = "#FF3333"
  stateIdleColor = "#AAAAAA"

  # Targeted face directional I/O
  color_io_input = "#4FC3F7"
  color_io_output = "#FFA726"
  color_io_bidirectional = "#CE93D8"

  # Redstone signal and circuit state
  color_redstone_active = "#FF2222"
  color_redstone_idle = "#882222"
  color_redstone_locked = "#FFAA00"
```

The first group controls metric text colors. `energyPositiveColor`, `energyNegativeColor`, and `energyNeutralColor` distinguish energy gain, loss, and zero change. `ae2BrownoutColor` marks brownout warnings. Storage and ETA colors follow the thresholds above; `state*Color` controls machine status labels. The `color_io_*` keys color input, output, and bidirectional badges. Redstone uses separate colors for active, idle, and locked circuits.

---

## Compact Mode (`[formatting]`)

Turn on **Compact mode** under **Mods > Machine Metrics > Config > Display**, or choose the **Minimalist Bar** preset in the position editor. It is off by default.

The default layout shows the machine name, up to two readings, and any active warning. The readings depend on the target and your enabled metrics:

| Target | Preferred readings |
| :--- | :--- |
| Create | RPM with rotation direction, then network stress and load percentage. |
| AE2 | Power drain and energy buffer fill. |
| Mekanism Generators | Up to two available readings, such as production (`J/t`), temperature (`K`), or stored/capacity energy (`J`). |
| Redstone | Signal strength, delay, mode, circuit state, or an active Crafter cooldown. |
| Other machines and storage | Energy rate, storage fill and time to full or empty, then chemical, fluid, or item rate. |

Zero rates and unavailable readings disappear, so you may see fewer than two metrics. A hidden reading is not automatically replaced. Empty storage, zero stress with a known capacity, and zero redstone signal can still appear.

The **Energy (FE)** setting also controls Mekanism Generators readings in compact mode. Those readings keep Mekanism's native `J`, `J/t`, and `K` units. See [Mekanism Generators](data-flow.md#mekanism-generators) for details and client-only limits. For a Crafter, an active cooldown appears as its completion percentage and ticks remaining. Client-only readings do not include the cooldown, so compact mode leaves that line out.

Keep **Status badge** on to see warnings such as `STARVED`, `CLOGGED`, and `OVERLOADED`. The summary hides normal labels such as `IDLE`, `OPTIMAL`, `STABLE`, and `CREATIVE`. Metric toggles, colors, and server permissions still apply.

Recipe progress and `Net change` stay on separate rows when available. Compact mode hides zero net-change values. Turn compact mode off to return to the detailed HUD.

### Custom text

1. Close the in-game settings screen.
2. Open `config/machinemetrics-client.toml` in your Minecraft instance.
3. Find the existing `[formatting]` section and edit these values:

    ```toml
    [formatting]
      compact_mode = true
      compact_numbers = true
      compact_template = "{name} | {summary}"
    ```

4. Save the file and run `/mm reload client` in game. `/machinemetrics reload client` also works. No OP, cheats, or game restart are required.

`{name}` inserts the machine name; `{summary}` chooses the readings for the target. Add your own labels around them by changing the same `compact_template` line:

```toml
compact_template = "Machine: {name} | {summary}"
```

Text outside the placeholders appears as written. `compact_numbers` controls abbreviations such as `1.2M`. Changes to `compact_template` affect compact mode only.

The default template respects **Machine title** and automatic title hiding when another tooltip mod provides the name. In a custom template, `{name}` always inserts the name; remove it if you want a summary without a title.

For a fixed Create layout, replace the template with:

```toml
compact_template = "Create: {name} | {speed} RPM {dir} | {stress}/{cap} SU ({load_pct}%) | {state}"
```

Explicit placeholders such as `{speed}` and `{state}` keep their existing behavior, including zero values and normal status labels. `{summary}` hides those values as described above. Templates without `{summary}` can also append storage and ETA when those settings are enabled.

If you used the old default, `{name} | {speed} RPM {dir} | {stress}/{cap} SU ({load_pct}%) | {state}`, it now displays the adaptive summary automatically. The saved text stays the same. The `Create: ` prefix in the example above makes it a custom template and keeps the fixed layout.

### Template Placeholders

| Placeholder | Output | Example |
| :--- | :--- | :--- |
| `{name}` | Target block name | `Crushing Wheel`, `Electric Furnace` |
| `{summary}` | Up to two relevant metrics and any existing warning | `128.0 RPM CW ↻ \| 2.0k/8.0k SU (25%)` |
| `{speed}` | Rotational speed (RPM) | `128.0` |
| `{dir}` | Rotation direction | `CW ↻`, `CCW ↺`, `—` |
| `{stress}` | Kinetic stress draw | `8.2k`, `65.5k` |
| `{cap}` | Network kinetic capacity | `65.5k`, `1.2M` |
| `{headroom}` | Remaining kinetic capacity | `+57.3k`, `0` |
| `{load_pct}` | Network stress percentage; add `%` after the placeholder | `12`, `100` |
| `{state}` | Colored bottleneck status or recipe-stall reason | `OPTIMAL`, `OVERLOADED`, `Output Full` |
| `{items}` | Item transfer rate | `12.5 /s`, `0.0 /s` |
| `{fluids}` | Fluid transfer rate, prefixed with fluid name on tanks | `250.0 mB/s`, `Water 250.0 mB/s` |
| `{fluid_name}` | Fluid display name (empty tank shows `—`) | `Water`, `Lava`, `—` |
| `{fluid_amount}` | Stored fluid quantity | `250 mB`, `2.50 B` |
| `{fluid_capacity}` | Fluid tank capacity (`—` when unknown) | `10.00 B`, `∞`, `—` |
| `{fluid_pct}` | Fluid fill percentage | `25.0`, `100.0` |
| `{chemicals}` | Mekanism chemical transfer rate, prefixed with chemical name | `0.0 mB/s`, `Hydrogen 50.0 mB/s` |
| `{chemical_amount}` | Stored chemical quantity | `500 mB`, `1.50 B` |
| `{chemical_capacity}` | Chemical tank capacity (`—` when unknown) | `1.00 B`, `∞`, `—` |
| `{chemical_pct}` | Chemical fill percentage | `50.0`, `100.0` |
| `{storage}` | Compact storage percentage icon | `📦 42%`, `📦 ∞%` |
| `{eta}` | Compact ETA duration icon | `⏳ 2m 40s`, `—` |
| `{ae_power}` | AE2 network net power rate | `-3.4k AE/t`, `+1.2k AE/t` |
| `{ae_drain}` | AE2 grid power drain | `180.0 AE/t` |
| `{ae_subnets}` | AE2 connected subnet count and drain | `2 (+40.0 AE/t)` |
| `{ae_state}` | AE2 grid stability state | `STABLE`, `BROWNOUT`, `DISCHARGING` |

> **Fluid and chemical tanks:** On tank blocks, the HUD displays the stored fluid or chemical name with fill and capacity (for example, `Fluids: Water 2.50 B / 10.00 B | 250.0 mB/s`). The storage progress bar tracks tank fill instead of internal bucket slots. Creative or infinite tanks show `∞ / ∞`. The `{fluid_*}` and `{chemical_*}` placeholders display `—` when unavailable and `[Disabled by the server]` when disabled by server settings.

---

## Server Config (`machinemetrics-server.toml`)

For server owners and modpack authors: these settings control which readings the server shares, inspection range, request limits, and the pin limit. Forge and NeoForge normally store this file in the world's `serverconfig` folder.

After editing the active file, an operator can run `/mm reload` (permission level 2). In singleplayer, this reloads both server and client settings. On a dedicated server, players reload their own HUD settings with `/mm reload client`.

```toml
[features]
  # Send item transfer throughput metrics to clients
  allow_items_telemetry = true
  # Send fluid transfer throughput metrics to clients
  allow_fluids_telemetry = true
  # Send Forge Energy (FE/t) rate metrics to clients
  allow_energy_telemetry = true
  # Send Create rotational speed, stress, and capacity to clients
  allow_kinetic_telemetry = true
  # Send Mekanism chemical throughput and capacities to clients
  allow_chemicals_telemetry = true
  # Send directional per-face throughput metrics to clients
  allow_side_metrics_telemetry = true
  # Send AE2 grid power, subnets, and stability states to clients
  allow_ae2_telemetry = true
  # Send Redstone and vanilla automation metrics to clients
  allow_redstone_telemetry = true

[debug]
  # Log telemetry queries and payloads to server console
  enableDebugLogging = false

[sync]
  # Minimum container fill percentage change required to sync storage
  storage_sync_deadband_percent = 1.0
  # Max distance (blocks) a player may request telemetry for (range: 1.0 to 64.0)
  max_request_range = 12.0
  # Max telemetry requests processed per player per second (0 = unlimited, range: 0 to 200)
  max_requests_per_second = 20
  # Machines in each player's watchlist (range: 1 to 4)
  max_pinned_targets = 4
  # Max distance (blocks) for pinned-target polling; the tighter of this and max_request_range applies
  max_pinned_distance = 12.0
  # Allow polling pinned targets in unloaded chunks (false prevents remote chunk loading)
  allow_pinned_in_unloaded_chunks = false
```

### Request Validation

The server limits which machines players can inspect:

- **Range**: `max_request_range` limits normal inspection. Pinned machines also use `max_pinned_distance`; the smaller limit applies, even with a spyglass.
- **Loaded chunks**: pinned machines in unloaded chunks are ignored unless `allow_pinned_in_unloaded_chunks` is enabled.
- **Request rate**: `max_requests_per_second` limits each player's requests within one second. A value of `0` removes this limit.

### Behavior when disabled

When a metric is disabled on the server:

- The server stops collecting that metric.
- The detailed HUD displays `[Disabled by the server]` where supported. The adaptive compact summary omits the reading.
- Client settings cannot re-enable a reading the server has disabled.

Mod-specific readings such as Create, Mekanism, and AE2 need the corresponding mod on both sides for server-supplied data.
