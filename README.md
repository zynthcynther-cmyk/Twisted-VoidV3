# TwistedVoidV2 (Paper 26.3)

**Status:** the terrain maths has been run and tested. The full plugin has NOT yet been
compiled against Paper 26.3 or run on a server. If the build or server shows an error,
copy the whole message back to Claude.

## Build the jar (needs internet)
On your computer: install JDK 25 and Gradle 9.1 or newer, open a terminal in this folder, run
`gradle build`. The jar appears in `build/libs/`.

No installs: create a GitHub repository, upload everything in this folder (including the
hidden `.github` folder), open the **Actions** tab, open the finished "Build plugin" run and
download **TwistedVoidV2-jar**. Unzip it to get the jar.

## Install
Put the jar in your server's `plugins` folder and restart the server (don't use /reload).

## Commands (operators by default)
- `/tv enter` and `/tv leave`
- `/nunchucks <wooden|stone|copper|iron|golden|diamond|netherite|all> [player]`

## Crafting
String across the top row, then two of the material down each side:

    S S S
    M . M
    M . M

Netherite: smithing table with upgrade template + diamond nunchucks + netherite ingot.

| Type | Melee | Thrown | Durability |
|---|---|---|---|
| Wooden | 4 | 5 | 59 |
| Stone | 5 | 6 | 131 |
| Copper | 5 | 6.5 | 190 |
| Iron | 6 | 7 | 250 |
| Golden | 4 | 6 | 32 |
| Diamond | 7 | 9 | 1561 |
| Netherite | 8 | 11 | 2031 |

Damage is in half-hearts, before armour. Thrown nunchucks return to you when they hit
something, or after 2 seconds, then fly back. Loyalty makes the return faster. Their textures come from the resource pack below.

## Resource pack
Put `TwistedVoid-Nunchucks-ResourcePack.zip` (don't unzip it) in your Minecraft `resourcepacks`
folder, then enable it under Options > Resource Packs. Every player needs it, otherwise the
nunchucks show as a purple and black missing texture. Nunchucks made with the older version of
the plugin keep the stick look, so make new ones.

Settings are in `plugins/TwistedVoidV2/config.yml`. Changing reach or attack speed only affects
newly made nunchucks.

## New in 1.1.0
- The dimension is made only of black concrete.
- Enchantments: Sharpness 1-5, Unbreaking 1-3, Loyalty 1-3, Mending. Use an anvil with enchanted
  books. The enchanting table offers Unbreaking, Loyalty and Sharpness (least certain part).
  `/enchant` does not work on nunchucks.
- Mending repairs them from XP while held in either hand.
- Stretched texture while flying (needs the new resource pack).

## Atmosphere data pack
1. Back up your server.
2. Put `TwistedVoidV2-Atmosphere-DataPack.zip` (zipped) in `world/datapacks/`, where `world` is
   your main world folder.
3. In `plugins/TwistedVoidV2/config.yml`, check that it says `world-name: twisted_void_v2` (the default).
   Old chunks keep their old blocks and biome.
4. Fully restart. The console says whether the data pack was found.

If the server fails to start after adding the data pack, remove the zip, start again and report
the error.

## New in 1.2.0
- The dimension is now an endless web of thick, smooth tendrils and arches (black concrete).
- The atmosphere data pack now has five biomes, so fog and light fade from pink (low) to deep
  purple (high). Replace the old data pack in `world/datapacks/` with the new zip.
- Old chunks keep their old shape. Delete the `twisted_void_v2` world folder or change
  `world-name` in `plugins/TwistedVoidV2/config.yml` to get a fresh dimension.
- Nunchucks are unchanged.
