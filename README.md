# lvl Minecraft Plugins

A collection of independent Minecraft Java Edition server plugins maintained by **lvlahti**. Each plugin has its own source code, version, tests, configuration, and data directory. Install only the plugins you need; Finder Bridge is separate.

## Downloads

| Plugin | Version | Release status | Download | Documentation |
| --- | --- | --- | --- | --- |
| TimeLimit | 1.4.1 | Stable | [JAR](https://github.com/lvlahti/lvl_timelimit/releases/download/v1.4.1/lvl-timelimit-1.4.1.jar) | [Commands & setup](plugins/TimeLimit/README.md) |
| PlayerStatus | 0.1.0-finder.4 | Preview | [JAR](https://github.com/lvlahti/lvl_timelimit/releases/download/playerstatus-v0.1.0-finder.4/lvl_PlayerStatus.jar) | [Statistics & APIs](plugins/PlayerStatus/README.md) |
| CustomItems | 0.2.0 | Stable | [JAR](https://github.com/lvlahti/lvl_timelimit/releases/download/customitems-v0.2.0/lvl_CustomItems.jar) | [Item Studio & abilities](plugins/CustomItems/README.md) |

[**All plugins — bundle v1.0.0**](https://github.com/lvlahti/lvl_timelimit/releases/tag/bundle-v1.0.0) · [All releases](https://github.com/lvlahti/lvl_timelimit/releases)

The bundle is marked as a prerelease because PlayerStatus is still a preview. The stable TimeLimit and CustomItems releases remain independent. The bundle ZIP includes three separate JARs; it is not itself a Minecraft plugin.

## Compatibility

- Minecraft Java Edition, Paper or Purpur **26.3**, Java **25** (the build targets Paper API 26.3.build.272-stable).
- Other versions, including 26.4, are not verified by this migration. Test on a staging server before upgrading.
- Finder integration is optional for TimeLimit and PlayerStatus. CustomItems uses the matching Finder operator panel and Bridge for its documented item design workflow. LuckPerms integration and optional external providers depend on each plugin's own documentation.

## What each plugin does

### TimeLimit
Manage playtime balances, weekly opening hours and overnight ranges, scheduled refills, date exceptions, exemptions, and customizable warnings. SQLite persists balances across normal restarts. Console and authorized administrators can manage other players; ordinary players can view their own time and schedule.

Examples:
```text
/timelimit left
/timelimit schedule
/timelimit add Alex 30
/timelimit exempt Alex
/timelimit reload
```
Administrative permission: `lvl.timelimit.admin`. See the module README for complete commands, refill behavior and configuration examples.

### PlayerStatus
Collects player activity statistics (mining, mobs, farming, movement, combat, playtime and other metrics), with SQLite storage, date filters, detailed breakdowns and authorized audit history. It provides a server-side Java API for Finder, not a publicly exposed web endpoint.

Examples:
```text
/lvl_PlayerStatus help
/lvl_PlayerStatus all Alex
/lvl_PlayerStatus mobkill Alex zombie week
/lvlps history Alex flintuse 20
```
Permissions include `lvlplayerstatus.view`, `lvlplayerstatus.others` and `lvlplayerstatus.audit`. Audit data includes player activity and locations: restrict access, configure retention, and inform your players. Statistics are experimental and are not a cheat-proof record.

### CustomItems
Creates signed customized items through Finder's Item Studio, including adapted cross-slot enchantments and configurable abilities. Command abilities execute as the player; exceptional permission grants require exact approved configuration entries. Keep the item signing key private. Never expose item creation or command grants to untrusted players.

## Installation and upgrades

1. Download a single copy of each required JAR (or extract the bundle ZIP).
2. Stop the Minecraft server and back up worlds and plugin data.
3. Place the selected JARs in the server's `plugins/` folder. Remove only the previous JAR of each plugin; do not delete its data folder.
4. Start the server, check the console for enable errors, and test commands and Finder integrations.
5. For a rollback, stop the server and restore the previous JAR and the matching data backup.

| Plugin | Preserve on upgrade |
| --- | --- |
| TimeLimit | `plugins/lvl-timelimit/` — config.yml, schedule.yml, messages.yml, playtime.db |
| PlayerStatus | `plugins/lvl_PlayerStatus/` — config.yml, stats.db; use a stopped server or SQLite-consistent backup |
| CustomItems | `plugins/lvl_CustomItems/` — config.yml and private items.key; existing signed items depend on that key |

Verify the published SHA-256 checksums before installing. On Linux: `sha256sum -c SHA256SUMS.txt` in the extracted bundle directory. On Windows: `Get-FileHash -Algorithm SHA256 .\<filename>.jar` and compare the published value.

## Minecraft Server Finder

[Minecraft Server Finder](https://github.com/lvlahti/Minecraft_server_finder) and its Minecraft Finder Bridge remain in their existing repository. Install the matching Bridge JAR and connect via authenticated SSH as described in Finder's README. PlayerStatus map events require Bridge 1.17.0 or later; CustomItems 0.2.0 documents Bridge 1.20.0 and Minecraft Theme 1.26.1 Preview 20. The plugins do not grant unrestricted server administration.

## Repository structure

```text
plugins/
  TimeLimit/       # independent Maven project
  PlayerStatus/    # independent Maven project
  CustomItems/     # independent Maven project
pom.xml             # root Maven reactor
.github/workflows/  # build and release automation
```

Each module contains its original source, tests, resources, license and detailed README. The latest released source commits were imported without squashing the source histories.

## Build and test

Install JDK 25 and Maven 3.9 or newer:
```bash
mvn -B clean verify
```
To build only one:
```bash
mvn -B -f plugins/TimeLimit/pom.xml clean verify
mvn -B -f plugins/PlayerStatus/pom.xml clean verify
mvn -B -f plugins/CustomItems/pom.xml clean verify
```

Artifacts are `plugins/TimeLimit/target/lvl-timelimit-1.4.1.jar`, `plugins/PlayerStatus/target/lvl_PlayerStatus.jar` and `plugins/CustomItems/target/lvl_CustomItems.jar`. A successful unit test run does not establish live-server compatibility.

## Release policy

- TimeLimit keeps the historical `vX.Y.Z` tags so existing update checks continue to work.
- PlayerStatus uses `playerstatus-vX.Y.Z[-preview]` and preserves prerelease status.
- CustomItems uses `customitems-vX.Y.Z`.
- Collections use independent `bundle-vX.Y.Z` tags.
- Versions in the Maven POM and plugin metadata must match. Build and test before release; include JARs, SHA-256 checksums and compatibility notes. Do not publish a preview as stable. A bundle version does not change individual plugin versions.
- Keep the existing plugin names, permission nodes, configuration schemas and data locations unless a separately documented migration requires changes.

## Migration and support

Initial source versions: TimeLimit `v1.4.1`, PlayerStatus `v0.1.0-finder.4`, CustomItems `v0.2.0`. Finder Bridge remains separate. The former repositories should remain available until all old download links, update checks, historical assets and any unpublished branches have been backed up or migrated. Report issues with the plugin version, server version, Java version and relevant log (remove secrets).

## License

MIT. See each module's LICENSE.
