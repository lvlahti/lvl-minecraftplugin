# lvl-minecraftplugin

Three Minecraft Java Edition server plugins maintained by lvlahti. Each JAR can be installed independently.

## Downloads

[Download the current collection](https://github.com/lvlahti/lvl-minecraftplugin/releases/tag/bundle-v1.0.0)

| Plugin | Version | Status | Download | Guide |
| --- | --- | --- | --- | --- |
| TimeLimit | 1.4.1 | Stable | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/bundle-v1.0.0/lvl-timelimit-1.4.1.jar) | [Commands and configuration](plugins/TimeLimit/README.md) |
| PlayerStatus | 0.1.0-finder.4 | Preview | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/bundle-v1.0.0/lvl_PlayerStatus.jar) | [Statistics and API](plugins/PlayerStatus/README.md) |
| CustomItems | 0.2.0 | Stable | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/bundle-v1.0.0/lvl_CustomItems.jar) | [Item Studio and abilities](plugins/CustomItems/README.md) |

The collection is marked as a GitHub prerelease because it includes the PlayerStatus preview. The release also provides a ZIP containing all three JARs, SHA-256 checksums and a compatibility manifest.

## Compatibility

- **Server:** Paper or Purpur for Minecraft Java Edition 26.3
- **Java:** JDK 25
- **Finder:** [Minecraft Server Finder and Finder Bridge](https://github.com/lvlahti/Minecraft_server_finder) are available separately. The module guides list their integration requirements.
- Minecraft 26.4 and newer versions require separate compatibility testing.

## What the plugins do

- **TimeLimit** manages individual playtime, weekly schedules, date exceptions, exemptions and automatic refills. It supports editable messages and keeps balances in SQLite.
- **PlayerStatus** records playtime, combat, movement, mining and other activity. Administrators can review detailed history and configure retention. The plugin exposes a Java API for Finder Bridge.
- **CustomItems** runs Item Studio abilities, custom enchantments and item lifetimes. Commands run as the player, with optional grants limited to exact commands approved in the server configuration.

## Install or upgrade

1. Download the JARs you want and verify them against **SHA256SUMS.txt** in the release.
2. Stop the server and back up the worlds and plugin data.
3. Replace each plugin’s old JAR in the server's `plugins/` folder with the new one. Use the individual JARs from the release or extract them from the ZIP.
4. Start the server and check its log for plugin startup errors.

Keep these data directories when upgrading:

| Directory | Data |
| --- | --- |
| `plugins/lvl-timelimit/` | Configuration, schedules, messages and playtime database |
| `plugins/lvl_PlayerStatus/` | Configuration and activity database |
| `plugins/lvl_CustomItems/` | Configuration and private item signing key for existing items |

For a rollback, stop the server and restore the previous JAR with its corresponding data backup.

## Build and test

Install Java 25 and Maven 3.9 or later. From the repository root, run:

```bash
mvn -B clean verify
```

To build a single plugin, run Maven against its POM, for example `mvn -B -f plugins/CustomItems/pom.xml clean verify`. The modules live in `plugins/TimeLimit`, `plugins/PlayerStatus` and `plugins/CustomItems`. Each writes its JAR to its own `target/` directory.

## Releases and support

The GitHub Releases page contains one collection with individual JARs and their own versions. The collection version is independent of the plugin versions. Include the Minecraft version, Java version, plugin version and relevant log lines when reporting a problem. Keep passwords and signing keys out of reports.

The repository was previously named `lvl_timelimit`. TimeLimit uses its existing runtime ID, permission nodes, commands and data directory.

See [LICENSE](LICENSE) and the individual module licenses.
