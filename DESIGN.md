# Armor: the design

Minecraft has one formula for armor. This mod has several, with every number open to change, so that you can try things until
one feels right, or give each world or game mode its own.

**The defaults are the base game's.** Installing the mod changes nothing until you turn something on.

**Status (December 2026):** everything here except "For later" is in version 0.1.0. **All numbers are starting points** to be
tuned by playing. One heart is 2 health, and all damage here is in health.

## Formulas

One is in use at a time. Each keeps its own numbers, including how much armor and toughness every piece has, so switching back
and forth loses nothing.

| Mode | In short | What to expect |
|---|---|---|
| `vanilla` | Each point blocks 4%, but big hits get through more | The base game |
| `diminishing_share` | The same share of every hit; each point adds less than the last | More armor always helps, and is never too much |
| `flat_percent` | Each point blocks 4%, whatever the hit | Easy to follow, but the last points matter most, so it needs a limit |
| `flat_amount` | Each point takes 0.15 damage off | Shrugs off small hits, barely helps against big ones |
| `hit_size_share` | Armor weighed against the size of the hit | Like `flat_amount`, but gradual and without a sharp edge |

What is left of a hit, with full armor and toughness as in the base game:

| Mode | Iron, hit of 3 | Iron, hit of 20 | Netherite, hit of 3 | Netherite, hit of 20 |
|---|---|---|---|---|
| `vanilla` | 1.4 | 16.0 | 0.7 | 7.2 |
| `diminishing_share` | 1.7 | 11.1 | 1.0 | 6.7 |
| `flat_percent` | 1.2 | 8.0 | 0.6 | 4.0 |
| `flat_amount` | 0.8 | 17.8 | 0.6 | 17.0 |
| `hit_size_share` | 0.9 | 14.5 | 0.3 | 8.9 |

In every mode but `diminishing_share`, pieces start with the base game's armor. There, 20 points block half, 40 block two
thirds and 60 three quarters, and full sets have: leather 6, copper 9, gold 10, chainmail 12, iron 16, diamond 30, netherite 40.

No mode lets armor block more than its limit: 80% in `vanilla`, `flat_percent` and `flat_amount`. The other two approach 100%
without getting there.

## Toughness

Its effect is a separate choice that works with any formula.

| Effect | What each point does |
|---|---|
| `vanilla` | Armor holds up better against big hits, as in the base game. Does nothing in modes where the size of a hit doesn't matter to armor |
| `flat` | Takes 0.1 damage off every hit before armor does its part, but at most half the hit |
| `knockback` | 5% less knockback, and 5% shorter staggers and stuns, up to 80% |
| `none` | Nothing |

In the base game, toughness has nothing to do with knockback. Netherite's knockback resistance is a stat of its own. With
`knockback`, toughness takes its part off what that leaves.

This mod adds no staggers or stuns. It has a tag that other mods can put theirs in, so that toughness helps against them. The
shock from [Damage Types](https://github.com/ScryHat/damage-types) isn't in it.

## Resistances and weaknesses

A separate switch, off by default, that works with any formula. Each armor piece can resist any of the types in Damage Types, or
be weak to them. Percentages of the pieces you wear add up. Other mods' armor can have them too. To start with, for each piece:

| Material | Resists | Weak to |
|---|---|---|
| Leather | Frost 10% | Fire 5% |
| Copper | Poison 10% shorter | Lightning 5% |
| Chainmail, iron | Physical 5% | Lightning 5% |
| Gold | Arcane 10%, spirit 10% | Physical 5% |
| Diamond | Physical 5%, 3% to everything else | |
| Netherite | Physical 5%, fire 10% | Frost 5% |

They count before armor does. Frost, arcane and spirit damage ignore armor points, so resistances are the only way for armor
to help against them.

## Presets

A setup can be saved under a name and used in any world. Each world remembers its own setup, and changes count right away, also
for armor that is being worn. Changing a world doesn't change the preset it came from.

## What stays as it is

- Protection and other enchantments. Breach still makes armor block less, in every mode.
- Damage that ignores armor, such as falls, drowning and magic.
- Mobs' armor follows the same rules as players'.
- Wolf armor, which takes whole hits instead of using a formula.
- How quickly armor wears out.
- Items with stats of their own, from commands or maps, keep their armor and toughness.
- The armor bar shows at most 20 points, even if you have more. Tooltips and `/armor check` show the real numbers.
- Knockback from explosions, which has a separate stat.

## For later

- Armor as a second health bar that hits wear down.
