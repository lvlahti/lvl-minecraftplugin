# PlayerStatus

PlayerStatus records player activity, playtime and location audit events on Paper or Purpur 26.3 with Java 25. The Finder PlayerStatus panel can display summaries, breakdowns, history, charts and comparisons.

## Install and configure

1. Stop the server and back up `plugins/lvl_PlayerStatus/` if upgrading.
2. Put the [PlayerStatus JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/playerstatus-v0.1.0-finder.4/lvl_PlayerStatus.jar) in `plugins/` and replace any previous JAR.
3. Start the server. SQLite is bundled. Keep the entire data directory when upgrading, including any database WAL and SHM files.

| Configuration key | Purpose |
| --- | --- |
| `server-id` | Label used in API responses |
| `flush-seconds` | Interval for writing pending counters |
| `sample-seconds` | Interval for sampling playtime and movement |
| `afk-seconds` | Inactivity threshold used for AFK estimates |
| `pvp-repeat-seconds` | Cooldown for counting a repeat victim as a qualified kill |
| `survival-only` | Restricts applicable activity counters to survival mode |
| `disabled-metrics` | Metric keys to exclude, including their breakdowns |
| `audit.enabled` | Enables separate location history |
| `audit.retention-days` | Number of recent audit days to keep. Default 30. |
| `audit.cleanup-interval-days` | Days between automatic cleanup runs. Default 1. |

Audit policy saved from Finder takes precedence over the retention and cleanup defaults. Pruning audit history leaves the aggregate statistics intact. Location history contains sensitive coordinates. Give audit access only to administrators who need it.

## Commands

`/lvl_playerstatus`, `/playerstatus` and `/lvlps` are equivalent.

| Command | Purpose |
| --- | --- |
| `/lvlps` or `/lvlps help` | Show command help and every metric accepted by the installed JAR |
| `/lvlps all [player] [period]` | Show aggregate counters |
| `/lvlps <metric> [player] [detail] [period]` | Show a metric, optionally filtered by detail and period |
| `/lvlps history <player> <metric> [limit]` | Show recent recorded events, including UTC timestamp, world and coordinates |

Players can omit the player argument to query themselves. The console requires a player name or UUID. Periods are `all` (default), `today` (UTC), `week` (last 7 days) and `month` (last 30 days). Use a UUID when a recorded username is ambiguous. History accepts up to 100 events per request.

```text
/lvlps all Alex week
/lvlps mobkill Alex zombie week
/lvlps cropharvest Alex wheat month
/lvlps playtime_ms
/lvlps kd Alex today
/lvlps history Alex flintuse 20
```

| Permission | Default | Purpose |
| --- | --- | --- |
| `lvlplayerstatus.view` | Everyone | Use the plugin command and read own statistics |
| `lvlplayerstatus.others` | OP | Read statistics for other players |
| `lvlplayerstatus.audit` | OP | Read location audit history |

## Metrics and data interpretation

- **Combat:** `kill`, `death`, `qualifiedkill`, `killstreak`, `kd`, `mobkill`, `spawnermobkill`, `naturalmobkill`, plus weapon, damage and shield counters. A natural mob kill means the mob had no spawner tag from the plugin. K/D divides kills by at least one death.
- **Mining and building:** `mine`, `naturalore`, `diamonds`, `diamonddrops`, `blockplace`, `blockbreak`. Ore provenance depends on observed placements. Diamond drops reflect actual diamond items, including Fortune.
- **Farming and items:** `saplingplant`, `treegrown`, `cropplant`, `cropharvest`, `cropdrops`, `breed`, `tame`, `fishcatch`, `fishingloot`, `fishingtreasure`, `craft`, `smelt`, plus equipment and inventory counters. Mixed-owner trees receive one credit and inventory transfer counters cover supported simple actions.
- **Time and travel:** `playtime_ms`, `active_ms`, `afk_ms`, `longest_session_ms`, `joins`, `worldentry`, `worldchange`, `dimensionchange`, sampled movement and exploration counters. Keys ending in `_ms` are milliseconds and keys ending in `_cm` are centimeters.
- **Audit:** Use `/lvlps history <player> <metric>` for recorded action types such as `kill`, `tntprime`, `fireignite`, `flintuse`, `lavaplace`, `chestopen` and `dimensionchange`. A recorded interaction can be an attempt, and explosion attribution requires a known player source.

Use `/lvlps help` for the full metric list. Counters begin when the plugin is installed. Samples and attribution can miss some activity, and disabled metrics or unsupported integrations may return no data.

## Finder integration

Open the **PlayerStatus** plugin tab in Minecraft Server Finder. Bridge 1.17.0 or later can display recorded map events when its `player-status-audit` setting permits access. Audit management supports selective deletion by event type or player and age-based cleanup.

The plugin exposes asynchronous Java methods to trusted server plugins. `finderPlayerStatus(String)` supports summary and detail queries. `finderPlayerStatusPanel(String)` supports capabilities, summaries, details, series and audit queries. `finderPlayerStatusAudit(String)` reads recorded location events. Authenticate callers and authorize audit access before requesting coordinates through Bridge. Wait for futures off the server thread.

## Build

Run `mvn -B clean verify` in this directory with JDK 25. The plugin JAR is `target/lvl_PlayerStatus.jar`. [MIT license](LICENSE).
