# lvl Minecraft Plugins

Independent Minecraft Java Edition plugins by lvlahti, maintained together in one repository.

## Plugins

| Plugin | Version | Status | Features |
| --- | --- | --- | --- |
| [TimeLimit](plugins/TimeLimit/README.md) | 1.4.1 | Stable | Playtime balances, weekly schedules, refills and exemptions |
| [PlayerStatus](plugins/PlayerStatus/README.md) | 0.1.0-finder.4 | Preview | Player statistics, activity history, SQLite and Finder integration |
| [CustomItems](plugins/CustomItems/README.md) | 0.2.0 | Stable | Signed custom items, cross-slot enchantments and configured abilities |

## Download and install

Download individual JARs or the complete ZIP from [Releases](../../releases). The initial bundle contains a preview version of PlayerStatus. Do not install both old and new copies of a plugin.

The source versions target Paper/Purpur 26.3 and Java 25. Compatibility with 26.4 or later is not guaranteed. Stop the Minecraft server, back up the plugin data directories, replace the corresponding JAR in plugins/, then start the server and inspect its log.

- TimeLimit: preserve plugins/lvl-timelimit/ and its SQLite database.
- PlayerStatus: preserve plugins/lvl_PlayerStatus/ and stats.db (stop the server before copying).
- CustomItems: preserve plugins/lvl_CustomItems/ and its private items.key; existing signed items depend on it.

## Minecraft Server Finder

[Minecraft Server Finder](https://github.com/lvlahti/Minecraft_server_finder) and its operator Bridge remain a separate project. Install the matching Bridge version for integrated management. PlayerStatus map events require Bridge 1.17.0 or later; CustomItems 0.2.0 targets Bridge 1.20.0 and Minecraft Theme 1.26.1 Preview 20. For TimeLimit, see the Finder documentation. Do not expose audit history or signing keys to untrusted users.

## Build and test

Use JDK 25 and Maven 3.9 or newer. Each module has its own POM, tests, README and license.

```bash
mvn -B -f plugins/TimeLimit/pom.xml clean verify
mvn -B -f plugins/PlayerStatus/pom.xml clean verify
mvn -B -f plugins/CustomItems/pom.xml clean verify
```

The JARs appear in each module's target/ directory. Releases preserve the existing plugin names, permissions, data directories and independent versions. Verify SHA256SUMS.txt before installing the released artifacts. The bundle version is independent of individual plugin versions.

## Source and migration

The initial import uses TimeLimit v1.4.1, PlayerStatus v0.1.0-finder.4 and CustomItems v0.2.0. The old repositories remain available during migration; do not delete them until existing update links and all required historical releases are migrated. No runtime behavior is intentionally changed.

## License

MIT; see each module's LICENSE.
