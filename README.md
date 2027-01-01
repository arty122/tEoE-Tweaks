# tEoE Tweaks

A client-side addon for [Meteor Client](https://meteorclient.com) that adds:

- **NetherPortalPinner**: a pin on [tEoE Map](https://github.com/arty122/tEoE) for every Nether chunk with a portal.
- **BetterStashFinder**: finds stashes, only in the chunks that tEoE Map classified as old, and reports them in chat, on
  the map and to a Discord webhook.
- **`.kitCounter`**: counts the shulker kits stored in chests and writes an HTML report with a preview of each kit.

The two modules need tEoE Map; `.kitCounter` works without it.

## Installation

Download the jar for your Minecraft version from the
[latest release](https://github.com/arty122/tEoE-Tweaks/releases/latest) and put it in the `mods` folder. Each jar works
only on the version in its name.

| Minecraft | Jar | Java |
|---|---|---|
| 1.21.11 | `teoe-tweaks-<version>-1.21.11.jar` | 21 or newer |
| 26.1.2 | `teoe-tweaks-<version>-26.1.2.jar` | 25 or newer |
| 26.2 | `teoe-tweaks-<version>-26.2.jar` | 25 or newer |

You also need, for the same Minecraft version:

- [Fabric Loader](https://fabricmc.net/use/installer/)
- [Meteor Client](https://meteorclient.com)
- [tEoE Map](https://github.com/arty122/tEoE/releases) 3.0.0 or newer, with Fabric API: optional, only for the two modules

## Modules

Both are in the **tEoE Tweaks** category of the Meteor GUI. Without tEoE Map they are not listed.

### NetherPortalPinner

While you explore the Nether, adds a pin to every chunk that contains a nether portal. The pins are saved by tEoE Map,
and a chunk that already has one is not pinned again. Overworld portals are ignored.

### BetterStashFinder

Reports a chunk when it has enough storage blocks (default 15) **or** storage minecarts (default 10) and tEoE Map
classified it as old. Chunks that are new, or not classified in time, are ignored.

- **What counts**: you choose the storage blocks and the minecarts, the minimum amounts and the minimum distance from
  0, 0.
- **On the map**: each stash gets a tEoE Map checkpoint named `SE: <minecarts> SB: <blocks>`. Stashes close to each other
  share one checkpoint at the biggest of them (*group-checkpoints*, *group-distance*).
  With grouping on, a new stash replaces the checkpoints this addon created nearby, even if you moved them.
- **Discord**: paste a webhook URL in *webhook-url* and try it with *Send test message*. Leave it empty to send nothing.

> **Privacy:** each webhook report contains the server address (or the singleplayer world name), the dimension and the
> coordinates of the stash. It is sent only to the URL you set. Anyone with that URL can post to your channel: don't
> share it.

## `.kitCounter`

Also available as `.kc`. `.` is the default Meteor command prefix.

| Command | Action |
|---|---|
| `.kitCounter` | Shows the status |
| `.kitCounter start auto` | Opens and scans the chests within reach by itself |
| `.kitCounter start manual` | Scans the chests you open |
| `.kitCounter pause` / `resume` | Pauses and resumes |
| `.kitCounter exclude start` / `stop` | While on, right-click a chest to exclude it or include it again |
| `.kitCounter exclude list` | Lists the excluded chests |
| `.kitCounter stop` | Ends the scan and writes the report |

Scanned chests are highlighted in green, excluded ones in red, and the ones that could not be opened in yellow.

Two shulkers are the same kit when they hold the same items in the same amounts. The order of the slots, the durability
of the items, and the color and name of the shulker don't matter. The report shows the most common name of each kit.

Only chests and trapped chests are scanned, not barrels or ender chests. Leaving the world discards the scan and the
exclusions: use `stop` first.

> `start auto` opens chests and turns your player towards them on its own: check the rules of your server.

## Files

All in the game folder:

| Path | Content |
|---|---|
| `meteor-client/kitcounter/kits_<date>.html` | kit reports |
| `teoe-tweaks/BetterStashFinder/<server>/<dimension>/stashes.csv` | stashes already reported; delete it to have them reported again |

## Building

Gradle needs JDK 25.

```sh
./gradlew assemble
```

The jars are in `versions/<minecraft version>/build/libs/`. One source tree covers all the versions, with
[Stonecutter](https://stonecutter.kikugie.dev). Before committing, run `./gradlew "Reset active project"`; to have it
checked at every commit, run `git config core.hooksPath .githooks` once.

`libs/` contains the tEoE Map jar used only to compile against its API. It is not part of this addon's jar and has its
own license.

## License

[Apache License 2.0](LICENSE).

Not affiliated with Meteor Client, Mojang or Microsoft.
