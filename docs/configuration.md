# Configuration Guide

Machine Metrics splits configuration between client HUD options and server telemetry permissions.

---

## In-Game Configuration

The client configuration screen is available from the loader's Mods menu:

1. Open `Mods` from the main menu.
2. Select `Machine Metrics`.
3. Click **Config**.

The screen exposes the most frequently adjusted HUD and telemetry switches:

| Control | Setting |
| :--- | :--- |
| **Telemetry HUD** | Enable or disable the HUD overlay. |
| **Machine title** | Show the targeted block or machine name. |
| **Status badge** | Show the `OPTIMAL`, `STARVED`, `CLOGGED`, or `IDLE` status line. |
| **Compact mode** | Render the HUD as a single compact line. |
| **Compact numbers** | Abbreviate large values such as `1.2M`. |
| **Items / Fluids / Chemicals** | Toggle the corresponding throughput metrics. |
| **Energy / Speed / Network** | Toggle energy and Create kinetic metrics. |
| **Storage / Time to full** | Toggle the storage bar and ETA line. |
| **Targeted Face I/O / Redstone / ME Power** | Toggle those diagnostic lines. |

Use **Position & Layout** to open the HUD position editor from the settings screen. Changes made in either screen are saved when the screen closes. The pause-menu **Machinemetrics HUD** button and `/mm hud position` continue to open the position editor directly.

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
| **Pin Target** | Press Key (`H`) | Pins or unpins the targeted machine telemetry overlay on screen. |

Advanced client options such as colors, warning thresholds, inspection-item gating, spyglass distance, and compact templates remain available in `config/machinemetrics-client.toml`. The in-game screen does not replace those TOML sections.

### Presets

- **Full Diagnostic**: Shows title, status badges, items, fluids, energy, and all installed mod metrics.
- **Minimalist Bar**: Enables compact single-line mode.
- **Create Only**: Shows rotational speed, direction, network stress, and headroom (requires Create).
- **Chemicals Only**: Shows chemical throughput, chemical name, and container capacities (requires Mekanism).
- **Energy Only**: Shows Forge Energy throughput (`FE/t`).
- **Items Only**: Shows item transfer rate (`Items/s`).
- **Fluids Only**: Shows fluid transfer rate and, on tanks, fluid name with fill/capacity (`mB/s` or `B/s`).

---

## Client Config (`config/machinemetrics-client.toml`)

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
| `show_local_impact` | `false` | Shows local block kinetic stress draw. |
| `show_network_stress` | `true` | Shows total network kinetic stress and capacity (`SU`). |
| `show_headroom` | `true` | Shows remaining network kinetic capacity. |
| `show_energy_fe` | `true` | Shows Forge Energy transfer rate (`FE/t`). |
| `show_sides` | `true` | Shows directional per-face transfer rates when active. |
| `show_ae2_power` | `true` | Shows AE2 network power rate and buffer fill percentage. |
| `show_ae2_stability` | `true` | Shows AE2 grid stability state and brownout warnings. |
| `auto_hide_ae2_channels_with_info_mods` | `true` | Hides AE2 channel count if Jade or WTHIT is installed. |
| `show_ae2_channels` | `true` | Shows AE2 node used and max channels. |
| `ae2_power_unit` | `"AUTO"` | Power unit for AE2 metrics: `"AUTO"` (matches AE2 client button), `"AE"`, or `"FE"`. |
| `show_storage_capacity` | `true` | Shows container capacity progress bar. |
| `show_time_to_full` | `true` | Shows estimated time until storage fills or empties (ETA). |
| `show_targeted_face_io` | `true` | Shows targeted face directional I/O (`▶ [FACE] [I/O]`) and bottleneck diagnostics. |

Smart InfoHUD offset changes the rendered position while a tooltip overlaps the HUD. With scale below 1.0, a HUD anchored at a top corner moves to the 10-pixel top margin when it fits beside the active tooltip, with a 6-pixel gap. Saved offsets remain unchanged. The position editor shows the configured anchor and offsets, with sample telemetry when no machine data is available. It keeps automatic offsets off during dragging.

The net-change line compares stored amounts from consecutive polls. Positive values mean the buffer is filling; negative values mean it is draining. Items use items/s; fluids and energy use mB/t and FE/t at 20 ticks per second. The line waits for a second snapshot and resets after two seconds without data. Each block face keeps separate histories for local and server samples. Moving items between a machine's own slots can produce throughput while its net change stays at zero.

### Thresholds & Compact Settings (`[formatting]`)

```toml
[formatting]
  compact_mode = false
  compact_template = "{name} | {speed} RPM {dir} | {stress}/{cap} SU ({load_pct}%) | {state}"

  # Storage capacity warning and critical percentage thresholds
  storage_warning_threshold = 80.0
  storage_critical_threshold = 95.0

  # ETA alert thresholds in seconds
  eta_warning_threshold_seconds = 60
  eta_critical_threshold_seconds = 15
```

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
- **Spyglass Zoom**: When aiming with a Spyglass (`player.isScoping()`), client raycast reach dynamically extends up to `spyglassRaycastDistance` (default 32 blocks) with matching server distance tolerance to inspect distant or elevated machinery without scaffolding.

### Pinned Target Watchlist

- **Hotkey**: Press `H` (configurable under Controls > Machine Metrics > Pin/Freeze Target Telemetry) while targeting a block to pin its telemetry.
- **Dual-Overlay Stacking**: Renders as an independent overlay framed with `pinned_border_color` (`#FFFFD700`) and a `[PINNED]` badge, stacked directly below the active crosshair hover HUD.
- **Persistent Polling**: Refreshes the watchlist in one bounded packet at 4 Hz even when looking away or inspecting other blocks.
- **Multiple Machines**: Pin up to four machines. Press the pin key on a pinned machine to remove only that machine; press it while looking into empty space, or use `/mm pin clear`, to clear the watchlist. `/mm pin pos <x> <y> <z>` adds a loaded target without replacing existing pins.
- **Watchlist HUD**: Two or more pins use compact rows with machine names, coordinates, and status. Active `STARVED`, `CLOGGED`, and `OVERLOADED` bottlenecks use bold text and an `!` marker. A single pin retains its detailed overlay.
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
```

---

## Compact Mode (`[formatting]`)

Single-line mode renders all active metrics as one continuous line formatted with `compact_template`:

```toml
[formatting]
  compact_mode = false
  compact_template = "{name} | {speed} RPM {dir} | {stress}/{cap} SU ({load_pct}%) | {state}"
```

When targeting a storage container with `compact_mode = true`, the HUD compresses capacity and ETA into an icon summary (`📦 42% | ⏳ 2m 40s`) instead of rendering the multi-character bar.

### Template Placeholders

| Placeholder | Output | Example |
| :--- | :--- | :--- |
| `{name}` | Target block name | `Crushing Wheel`, `Electric Furnace` |
| `{speed}` | Rotational speed (RPM) | `128.0` |
| `{dir}` | Rotation direction | `CW ↻`, `CCW ↺`, `—` |
| `{stress}` | Kinetic stress draw | `8.2k`, `65.5k` |
| `{cap}` | Network kinetic capacity | `65.5k`, `1.2M` |
| `{headroom}` | Remaining kinetic capacity | `+57.3k`, `0` |
| `{load_pct}` | Network stress percentage | `12%`, `100%` |
| `{state}` | Bottleneck state badge with color code | `§aOPTIMAL`, `§cOVERLOADED`, `§7IDLE` |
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

## Server Config (`config/machinemetrics-server.toml`)

Servers control which telemetry data is sampled and transmitted to connected clients:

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
  # Max distance (blocks) for pinned-target polling; the tighter of this and max_request_range applies
  max_pinned_distance = 12.0
  # Allow polling pinned targets in unloaded chunks (false prevents remote chunk loading)
  allow_pinned_in_unloaded_chunks = false
```

### Request Validation

The server validates every telemetry request before sampling:
- **Range check**: requests for blocks farther than `max_request_range` from the player are ignored. Pinned-target polling is additionally capped by `max_pinned_distance` and does not benefit from the spyglass range extension.
- **Loaded check**: requests for unloaded positions are ignored. A pinned request only forces its chunk to load when `allow_pinned_in_unloaded_chunks` is explicitly enabled.
- **Rate limit**: each player is limited to `max_requests_per_second` per one-second window, applied before capability sampling.
- **Cache scope**: server-side delta caching is keyed per `(player, dimension, block position, face)`.
- **Delta heartbeat**: the server fingerprints each sampled state. Unchanged machines receive a compact heartbeat (a one-byte marker plus the target position) that refreshes the client cache instead of a full telemetry payload; a full payload is still resent periodically and whenever the fingerprint or significant values change.

### Behavior when disabled

When a metric is disabled on the server:
- The server stops sampling capability deltas for that metric to save tick time.
- The client HUD displays `[Disabled by the server]` in place of values.
- Mod-specific metrics (Create, Mekanism, AE2) require the corresponding mod installed on both server and client.
