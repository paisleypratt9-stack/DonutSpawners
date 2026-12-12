# DonutSpawners

Spawners that don't spawn mobs. Every 30 seconds each spawner adds its mob's drops to a storage you open by right clicking it. You can sell everything from there.

Works with [DonutEconomy](https://github.com/ZaylonMC/DonutEconomy) or any economy that hooks into Vault (EssentialsX, CMI, etc). Without one it still runs, Sell All is just turned off.

- pig, cow, zombie, spider, skeleton, creeper, zombified piglin, blaze, iron golem
- sneak + right click with spawners in hand to stack them
- silk touch to pick one back up (sneak to take 64)
- storage works like a chest (shift click, Q, F, number keys) but you can't put stuff in
- sell all button, pays out through whatever economy you have
- only one player can have a spawner open at a time so no dupes
- spawners show up in the shard shop (DonutEconomy only)

Admin stuff:

- `/spawneradmin` (`/sa`) lists every placed stack. Left click to tp, right click to manage, shift right click to delete. Dangerous buttons need a second click.
- `/givespawner <player> <type> [amount]`
- `/spawnerwipe <players|containers|placed>` removes spawner items, including ones hidden in shulkers and bundles

## Config

`plugins/DonutSpawners/config.yml`

```yaml
economy: auto   # auto, donut, vault or none
sell-prices:
  blaze_powder: 3.0
  iron_ingot: 15.0
  ...
loot-per-spawner:
  skeleton:
    bone: 1-3
    arrow: 2-5
  blaze:
    blaze_powder: '10'
  ...
```

`auto` uses DonutEconomy if it's installed, otherwise Vault. With DonutEconomy the prices come from its shop instead.

`loot-per-spawner` is how much each spawner makes every 30 seconds. Use a range like `1-3` for a random amount or a single number for a fixed one.

## Permissions

| perm | default |
|---|---|
| `spawners.admin` | op |

## Building

Needs Java 25. Made for Paper 26.3. `libs/DonutEconomy.jar` and Vault are only used to compile against, nothing gets shaded in.

```
./gradlew build
```
