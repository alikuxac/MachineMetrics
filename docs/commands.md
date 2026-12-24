# Commands

Use `/mm` or the full name `/machinemetrics` for any command below. For example, `/mm reload client` and `/machinemetrics reload client` do the same thing.

---

## Player commands

These commands run on your client. They work in singleplayer and multiplayer, including servers without Machine Metrics. No OP or cheats are required.

| Command | Effect |
| :--- | :--- |
| `/mm hud toggle` | Toggle the telemetry HUD overlay. |
| `/mm hud position` | Open the HUD position editor screen. |
| `/mm reload client` | Apply saved changes from `config/machinemetrics-client.toml` and refresh the HUD. |
| `/mm pin clear` | Clear every machine from the pinned watchlist. |
| `/mm pin pos <x> <y> <z>` | Add a loaded machine to the watchlist, up to the server's pin limit (default four). |

After editing your client config, save the file and run `/mm reload client`. If the file cannot be read or parsed, the command reports an error and keeps the previous settings. Fix the file and try again; `logs/latest.log` has the error details.

On success, the command shows the translated confirmation message for your selected language.

For custom text examples and supported placeholders, see [Compact mode](configuration.md#compact-mode-formatting).

---

## Diagnostics (permission level 2)

These commands require Machine Metrics on the server and permission level 2, usually OP in multiplayer or cheats enabled in singleplayer.

| Command | Effect |
| :--- | :--- |
| `/mm inspect` | Dump capabilities for the targeted block. |
| `/mm inspect <x> <y> <z> [side]` | Dump capabilities for explicit coordinates and optional face (`up`, `down`, `north`, `south`, `west`, `east`). |
| `/mm compat` | List detected compatibility adapters in the current session. |
| `/mm reload` | Reload the server's active Machine Metrics config. In singleplayer, also reload your local client config. |

`inspect` reports stored items, fluids, and energy, plus AE2 and supported storage details. Create, Mekanism, Thermal, GTCEu, and KubeJS-specific adapters are disabled on 26.1.2. Use it to check which readings a block exposes.

On a dedicated server, `/mm reload` applies server settings. Each player uses `/mm reload client` for their own HUD settings.

---

## Server administration (permission level 2)

| Command | Effect |
| :--- | :--- |
| `/mm server stats` | Show active polling clients, packet dispatch rate (Hz), average capability scan duration (µs), and the current request interval. |
| `/mm server ratelimit <ticks>` | Set the minimum interval between a player's telemetry requests, in ticks (`0` disables the interval). The value is runtime-only and resets on restart. |

The tick interval works alongside `max_requests_per_second` in the active `machinemetrics-server.toml`. Both limits apply. See [Server config](configuration.md#server-config-machinemetrics-servertoml) for file location and settings.

The active client count removes a client after more than five seconds without a telemetry poll.
