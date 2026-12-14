# lvl_CustomItems

[Download the latest stable JAR](https://github.com/lvlahti/lvl-minecraftplugin/releases/download/customitems-v0.2.0/lvl_CustomItems.jar)

Install on Paper or Purpur 26.3 with Java 25. Stop the server, place one copy of lvl_CustomItems.jar in plugins/ alongside Minecraft Finder Bridge 1.20.0, then start the server. Use Minecraft Theme 1.26.1 Preview 20 to open Players > Give Item. Back up plugins/lvl_CustomItems/items.key privately along with your world. Existing signed items depend on that key.

## Commands and permissions

CustomItems registers no standalone slash commands. Operators create and issue items in Finder under **Players → Give Item → Item Studio**. The commands entered in **Run Command** belong to Minecraft or other installed plugins.

| Permission | Default | Purpose |
| --- | --- | --- |
| `lvlcustomitems.world` | OP | Use item abilities that change world time or weather |

## Item Studio 0.2.0

In Enchants, select **Allow enchants on any item**. A signed item contributes when worn or in either hand. A backpack slot does not count. A stronger native source takes precedence for the same enchantment. For example, Smite V on boots adds up to 12.5 damage before mitigation on a fully charged direct hit against a Smite-sensitive entity. Removing the boots removes this bonus. Existing signed items saved with unsafe enabled opt in automatically.

Cross-slot effects are adaptations. Melee, armor, movement, arrow, trident, fishing and mining bonuses require the related action. Multishot and Infinity use ordinary arrows. Looting increases selected common drops, not rare loot table rolls. Fortune and Silk Touch adapt simple existing drops only. Curses, durability and repairs still require applicable vanilla equipment or item behavior. Custom datapack enchantments use native behavior.

In Abilities, choose When > right_click, Ability > Run Command, set /fireball and a cooldown, then Add Ability. Only trusted operators should issue command items. The player using the item is the sender. With Require player permission checked (default), the command uses normal player permissions. Unchecked mode requires an exact entry in plugins/lvl_CustomItems/config.yml. The default entry uses EssentialsX fireball. To approve another plugin command, add an entry and restart. Example:

```yaml
command-grants:
  - input: fireball
    command: essentials:fireball
    permission: essentials.fireball
  - input: feed
    command: essentials:feed
    permission: essentials.feed
```

The grant applies only during synchronous execution of that exact command, including arguments. No wildcard or console execution. Existing protection plugins, explicit permission denials and command cooldowns can still block execution. Keep the signing key private.

## Build

Run `mvn -B clean verify` from this directory with JDK 25. The plugin JAR is `target/lvl_CustomItems.jar`. [MIT license](LICENSE).
