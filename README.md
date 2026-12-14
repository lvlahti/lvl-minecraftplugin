# lvl-minecraftplugin

Three independent plugins for Minecraft Java Edition. Each plugin has its own release, documentation, version and data directory.

| Plugin | Version | What it does | Download | Documentation |
| --- | --- | --- | --- | --- |
| TimeLimit | 1.4.2 | Playtime balances, scheduled refills, opening hours and exemptions | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/v1.4.2/lvl-timelimit-1.4.2.jar) | [Commands and configuration](plugins/TimeLimit/README.md) |
| PlayerStatus | 0.1.0-finder.4 | Player statistics, history and Finder integration | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/playerstatus-v0.1.0-finder.4/lvl_PlayerStatus.jar) | [Commands, metrics and permissions](plugins/PlayerStatus/README.md) |
| CustomItems | 0.2.0 | Item Studio abilities, custom enchantments and item lifetimes | [JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/customitems-v0.2.0/lvl_CustomItems.jar) | [Item Studio and command abilities](plugins/CustomItems/README.md) |

[Download all plugins from the latest collection](https://github.com/lvlahti/lvl-minecraftplugin/releases/latest) or [browse the individual releases](https://github.com/lvlahti/lvl-minecraftplugin/releases). Each individual release includes one JAR and its SHA-256 checksum. The PlayerStatus version string matches the version embedded in its tested JAR.

## Requirements

- Minecraft Java Edition on Paper or Purpur 26.3 with Java 25.
- For panel integration, install [Minecraft Server Finder and Finder Bridge](https://github.com/lvlahti/Minecraft_server_finder). Each plugin guide lists its integration requirements.

## Install or upgrade

1. Download the JARs you need and check them against **SHA256SUMS.txt** in their releases.
2. Stop the server and back up worlds and plugin data.
3. Put the selected JARs in `plugins/`. When upgrading, replace each plugin's previous JAR.
4. Start the server and check its startup log.

Keep the following data directories when upgrading:

| Directory | Data |
| --- | --- |
| `plugins/lvl-timelimit/` | Configuration, schedules, messages and playtime database |
| `plugins/lvl_PlayerStatus/` | Configuration, statistics and audit history |
| `plugins/lvl_CustomItems/` | Configuration and private item signing key. Existing signed items depend on this key. |

To roll back, stop the server and restore the previous JAR with its corresponding data backup.

## Build and report issues

Run `mvn -B clean verify` from the repository root with JDK 25 and Maven 3.9 or newer. To build a single plugin, pass its POM, for example `mvn -B -f plugins/CustomItems/pom.xml clean verify`. The resulting JAR is in the module's `target/` directory.

For issues, include the plugin version, server version, Java version and relevant log lines. Keep passwords and signing keys private.

See [LICENSE](LICENSE) and the individual module licenses.
