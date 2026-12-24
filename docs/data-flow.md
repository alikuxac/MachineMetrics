# How Machine Metrics Gets Its Numbers

Look at a machine to see its activity, stored resources, and status in the on-screen panel (HUD). Pin a machine to keep watching it after you look away.

On Minecraft 26.1.2, item, fluid, and energy data use NeoForge transfer handlers. Create, Mekanism/Generators, Thermal, GTCEu, and KubeJS-specific readings are disabled; sections describing their specialized readings apply to the 1.21.1 line. See the [migration guide](26.1.2-migration.md).

```mermaid
flowchart LR
    Target["Look at or pin a machine"] --> Read["Read the machine's data"]
    Read --> Compare["Compare with the previous reading"]
    Compare --> HUD["Show rates, storage and status"]
```

## Where the readings come from

With Machine Metrics installed on both your computer and the server, the mod asks the server for readings. Use matching versions on both sides.

With the mod installed only on your computer, it reads the data your game can see. Some machines expose less information this way, so certain values may be missing. The mod also uses these local readings while waiting for server data.

The HUD updates several times a second. The mod checks the machines you look at or pin.

If your settings require an inspection item, hold an allowed tool, such as a wrench or spyglass, in either hand. Looking through a spyglass extends inspection reach to 32 blocks by default. Server distance limits still apply.

## Reading the numbers

Throughput shows how fast items or fluids are moving. The `Net change` row shows how quickly the total stored amount grows or shrinks.

| Example net change | Meaning |
| :--- | :--- |
| `+8 items/s` | The machine gains 8 stored items per second. |
| `-10 mB/t` | The tank loses 10 millibuckets of fluid per tick. |
| `+40 FE/t` | Stored energy grows by 40 Forge Energy per tick. |

A plus sign means storage is filling; a minus sign means it is draining. Zero means the stored amount stayed the same. There are normally 20 game ticks per second.

Items moving between a machine's own slots can show throughput while net change stays at zero, because the total item count stays the same.

Net change needs two readings, so it may take a moment to appear. Changing the machine or side you inspect may change the available values. When stored amounts stop changing, net change returns to zero.

The face line shows whether the side you are looking at accepts resources (`INPUT`), sends them out (`OUTPUT`), or does both (`BIDIRECTIONAL`). Supported mods add details such as Create speed and stress, Mekanism chemicals, or AE2 network power.

## Storage, progress and warnings

The storage bar shows how full a container is. While it fills or drains, the HUD can estimate how long until it becomes full or empty. This estimate adjusts as the transfer rate changes.

Recipe progress and its estimated finish time appear on supported Mekanism, Thermal, and GTCEu machines. The finish time shows `-` until there is enough progress to estimate it. It resets when the recipe restarts, pauses, or stalls.

Redstone readings include wire strength; repeater delay, power and lock state; comparator mode and current output; Crafter slots and trigger state; and copper bulb power and light state. For a comparator, `Expected output` estimates the signal from its rear and side inputs. An adjacent container's fill level can supply the rear input when the container supports an analog signal.

The HUD also reports the Crafter's disabled and filled slots. When Machine Metrics is installed on the server, it shows the six-game-tick crafting countdown after a successful craft as a percentage and remaining ticks. The countdown lasts about 0.3 seconds at 20 ticks per second, so the HUD may skip some intermediate percentages. Client-only readings do not include it.

### Mekanism Generators

When a Mekanism Generators multiblock is formed, look at one of its casing, port, valve, or controller blocks to see generator readings. Install Machine Metrics on the server for the full readings:

| Structure | Readings |
| :--- | :--- |
| Fission Reactor | Active state and temperature in `K` |
| Fusion Reactor | Active state, plasma temperature in `K`, stored/capacity in `J`, and generation in `J/t` |
| Industrial Turbine | Active state, stored/capacity in `J`, and generation in `J/t` |

These readings use Mekanism's units: joules (`J`), joules per tick (`J/t`), and kelvin (`K`). They are not converted to Forge Energy. With the mod installed only on your client, the HUD can show Fission activity, Fusion activity and temperature at its controller, or turbine rotation at its master block. Other values may be unavailable and are left blank rather than shown as zero. An unformed multiblock has no generator readings.

| Status | Meaning or next step |
| :--- | :--- |
| `OPTIMAL` | The machine is active. |
| `STARVED` | Check its inputs and power supply. |
| `CLOGGED` | Check for full outputs or storage. |
| `OVERLOADED` | Check the Create network's stress limit. |
| `IDLE` | No activity was detected in recent readings. |

When a supported machine reports a specific problem, the HUD can show `Output Full`, `Low Power`, or `Missing Input`.

For Thermal machines, `Output Full` accounts for the whole recipe result. For example, an output slot with 63 of 64 items cannot accept a recipe that produces two more items if no other output slot has room.

## Compact mode

Turn on **Compact mode** under **Mods > Machine Metrics > Config > Display** to show up to two readings in the main HUD row. Create targets favor speed and network stress; AE2 targets favor power drain and buffer fill. Other targets show the enabled resource and storage readings.

The summary hides zero rates, unavailable readings, and normal status labels. Empty storage and zero redstone signal can still appear. Warnings such as `STARVED`, `CLOGGED`, and `OVERLOADED` stay visible when **Status badge** is on.

Recipe progress and `Net change` keep their own rows when available. In compact mode, zero net-change values are hidden. Turn compact mode off to see the detailed readings again.

To add your own labels or choose explicit readings, edit `compact_template` in `config/machinemetrics-client.toml`, save it, and run `/mm reload client`. This works without OP or cheats. See [Compact mode formatting](configuration.md#compact-mode-formatting) for examples.

## Watching pinned machines

Use the pin key listed under **Options > Controls > Machine Metrics** while looking at a machine. One pin keeps a panel in your current HUD layout on screen. Two or more pins show a compact watchlist with machine names, positions, and statuses.

You can pin up to four machines by default; the server can lower this limit. Pins keep updating when you look away, within the server's inspection range.

Press the pin key on a pinned machine to remove it. Press it while looking into empty space, or run `/mm pin clear`, to clear all pins. A pin is also removed when its block is broken or replaced, goes beyond render distance, or you change dimensions.

## Moving and resizing the HUD

Open **Mods > Machine Metrics > Config** to choose display settings in the **Display**, **Resources**, and **Machines** tabs. Switching tabs keeps your changes; click **Done** to save and close the screen.

Open the pause menu and select **Machinemetrics HUD**, or run `/mm hud position`. Drag the preview to move the HUD, and use the scale control to resize it. The editor shows sample readings when no machine data is available.

With **Smart InfoHUD offset** enabled, the HUD moves around visible Jade, WTHIT, and The One Probe tooltips when there is room. A smaller HUD in a top corner sits near the top edge when it fits beside the tooltip. Your saved position stays the same.

Automatic movement is off in the editor so the preview stays where you drag it. See the [Configuration Guide](configuration.md) for layout and display settings.

## Missing values

Readings expire after two seconds without an update. Rates need fresh readings before they return.

The HUD shows only information the machine exposes and the server allows. A server can disable individual metrics. Your item, fluid, and energy display settings also control which values appear in the net-change row.
