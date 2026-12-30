# Armor

A Minecraft mod (26.1 to 26.4, patches included) for **Fabric** and **NeoForge** that lets you change how armor works, built from
one codebase with [Architectury](https://docs.architectury.dev/) (build tooling only: players don't need Architectury API).

**Installing it changes nothing.** The defaults are the base game's armor, until you pick another formula, change a number or
turn on resistances. **[Read the design](DESIGN.md)** for what the formulas do and how they compare.

It needs [Damage Types](https://github.com/ScryHat/damage-types) 0.3.0 or newer, and [Fabric API](https://modrinth.com/mod/fabric-api)
on Fabric. Install all of them on the server and on every client.

## Commands
For operators. Changes count right away, also for armor that is being worn.

| Command | What it does |
|---|---|
| `/armor` | Shows the settings of this world |
| `/armor mode <mode>` | Picks the formula: `vanilla`, `diminishing_share`, `flat_percent`, `flat_amount` or `hit_size_share` |
| `/armor toughness <effect>` | Picks what toughness does: `vanilla`, `flat`, `knockback` or `none` |
| `/armor resistances on\|off` | Whether armor pieces resist damage types and are weak to them |
| `/armor set <value> <number>` | Changes a number, such as `/armor set flat_percent.max_percent 90` |
| `/armor piece <item> armor\|toughness <number>` | Changes a piece in the mode that is in use |
| `/armor piece <item> resistance <type> <percent>` | Changes what a piece resists. Below 0 is a weakness |
| `/armor piece <item> reset` | Removes the settings of that one item, in the mode in use and its resistances |
| `/armor check` | What your armor does against hits of several sizes |
| `/armor save <name>` | Saves the setup as a preset for any world |
| `/armor preset <name>` | Gives this world the setup of a preset. `vanilla` is always there |
| `/armor presets` | Lists the presets |

After a `reset`, the item has what its groups say, or else what it has in the base game. That goes for the pieces that
`diminishing_share` starts with too.

## Settings
Each world has its settings in `scryhatarmor.json` in its folder, and presets are in `config/scryhatarmor/presets`. They have the
same format. Edit the world's file and run `/reload`, or use the commands. Comments work, but a command that changes something
writes the file anew without them.

```json
{
	"preset": "vanilla",
	"mode": "diminishing_share",
	"toughness": {
		"effect": "knockback",
		"knockback": { "percent_per_point": 5, "max_percent": 80 }
	},
	"resistances": {
		"enabled": true,
		"pieces": {
			"minecraft:leather_*": { "frost": 10, "fire": -5 },
			"#othermod:ruby_armor": { "arcane": 15 }
		}
	},
	"modes": {
		"diminishing_share": {
			"half_at": 20,
			"max_percent": 100,
			"pieces": {
				"minecraft:iron_helmet": { "armor": 3, "toughness": 1 }
			}
		}
	}
}
```

- What you leave out has its starting value. But a list of `pieces` replaces the whole starting list, so copy what you want to
  keep. The file that the mod makes shows everything.
- `preset` is only the name of the preset that the settings came from.
- If the file can't be read, armor stays as it was, and the log says why. Changing something with a command then keeps a copy, as
  `scryhatarmor.json.broken`.

### Numbers

| Number | Default | What it is |
|---|---|---|
| `vanilla.percent_per_point` | 4 | What each point blocks of a small hit |
| `diminishing_share.half_at` | 20 | The armor that blocks half of every hit |
| `flat_percent.percent_per_point` | 4 | What each point blocks |
| `flat_amount.damage_per_point` | 0.15 | What each point takes off a hit |
| `hit_size_share.hit_size_weight` | 2 | How much the size of the hit counts. Armor blocks half of a hit when it is this many times as big as the hit |
| `<mode>.max_percent` | 80 or 100 | The most that armor blocks |
| `toughness.flat.damage_per_point` | 0.1 | What each point takes off a hit before armor |
| `toughness.flat.max_percent` | 50 | The most of a hit that toughness takes off |
| `toughness.knockback.percent_per_point` | 5 | What each point takes off knockback, staggers and stuns |
| `toughness.knockback.max_percent` | 80 | The most that it takes off those |

`max_percent` starts at 80 in `vanilla`, `flat_percent` and `flat_amount`, and at 100 in the other two.

### Pieces
A name is an item, such as `minecraft:iron_helmet`, a tag, such as `#othermod:ruby_armor`, or a pattern with `*`, such as
`minecraft:iron_*`. An item's own entry wins over tags and patterns, and later ones win over earlier ones, each number by itself.
Items of other mods work the same way.

A piece can have `armor` and `toughness` in each mode. What isn't set is what the item has by itself. Resistances are shared by
all modes: `physical`, `fire`, `frost`, `lightning`, `arcane` and `spirit`, in percent from -400 to 100, and `poison_duration` and
`poison_speed` for the Poison effect.

Items with armor stats of their own, for example from a `/give` command, keep those. They do get resistances.

## For other mods
Toughness can shorten staggers and stuns from your mod, if the player picked the `knockback` effect.

- **If it is a mob effect:** put it in the mob effect tag `scryhatarmor:staggers`, with
  `data/scryhatarmor/tags/mob_effect/staggers.json`. That needs no code and works without this mod installed.
- **For anything else:** multiply its length or strength by `com.scryhat.armor.Toughness.staggerMultiplier(entity)`, on the server.
  1 is all of it, and 0 none.

The tag is empty by default.

## Requirements
- JDK 25 (Eclipse Temurin)

## Layout
- `common/`: the mod itself. Plain Minecraft code only.
- `fabric/`: the Fabric entrypoints, `fabric.mod.json`, the mixin for item stats, and the tests (`src/gametest`, not in the release jar).
- `neoforge/`: the NeoForge entrypoints and `META-INF/neoforge.mods.toml`.
- `versions/`: a file for each Minecraft version the mod is released for.

The little code that differs between Minecraft versions is in `common/src/mc<version>`, named after the first version it is
for. Each file in `versions/` says which one it uses.

## Build & run
```
./gradlew build releaseJars          # release jars, staged in build/release/<MC version>:
                                     #   scryhatarmor_<MC version>_fabric_<version>.jar
                                     #   scryhatarmor_<MC version>_neoforge_<version>.jar
./gradlew :fabric:runClient          # launch Minecraft with the mod on Fabric
./gradlew :neoforge:runClient        # ... or on NeoForge
./gradlew :fabric:runGametest        # headless game tests
./gradlew :fabric:runClientGametest  # checks tooltips in a game window
.github/neoforge_test.sh             # checks modes, resistances, toughness and presets on a NeoForge server
```

These use Minecraft 26.4. Add e.g. `-Pminecraft=26.2` to any of them for another version. Damage Types is downloaded from
[scryhat-mc-mods](https://github.com/ScryHat/scryhat-mc-mods).

### Minecraft versions
Each major Minecraft version has a file in `versions/` with the versions of Minecraft, Fabric Loader, Fabric API and
NeoForge to build with. Its jars are built for the first release of that version and also run on its patches.
Add `-Pnewest_patch` to any run command to use the newest patch instead; CI tests both. When a new patch comes out,
update `minecraft_patches` and the `newest_*` versions in the file. Only if a patch breaks the mod does it need jars of its own.

To support another major version, add a file to `versions/`, and the version to the test matrix in
`.github/workflows/release.yml`. Damage Types has to be released for it first.

## Releasing
Only a new or updated root `release.json` on `main` requests a release. A version bump alone does not publish anything.
For a new Armor release, set `version` to match `mod_version` in `gradle.properties`, set `channel` to
`stable` (Armor's only approved channel), and put the release notes in `changelog`. Keep the matching
`## <version>` entry in `CHANGELOG.md` for the local catalog tests.

On pushes to `main`, CI builds both jars for every Minecraft line, checks their metadata (including Damage Types),
and runs Fabric game tests and NeoForge server checks on the first and newest patches. Only after all checks
pass does CI call the shared [ScryHat publisher](https://github.com/ScryHat/scryhat-mc-mods).
Pull requests, tags and manual runs are checks only.
