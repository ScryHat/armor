#!/usr/bin/env bash
# Starts a NeoForge server, checks with commands that armor's settings work there, and stops it. The game tests cover
# the details, but only run on Fabric. Arguments are passed to Gradle, e.g. -Pminecraft=26.2.
set -uo pipefail
cd "$(dirname "$0")/.."
log=$(mktemp)

# Waits for a line in the server's log. Any further arguments are a command to repeat until it is there.
wait_for() {
	local line=$1
	shift
	for _ in {1..1200}; do
		if grep -qE "$line|BUILD (FAILED|SUCCESSFUL)" "$log"; then break; fi
		if (($#)); then echo "$*"; fi
		sleep 1
	done
}

{
	wait_for 'Done \('
	sed 's/^\t*//' <<-'COMMANDS'
		armor preset vanilla
		forceload add 0 0
		kill @e[type=minecraft:cow]
		summon minecraft:cow 0 300 0 {NoAI:1b,Health:100f,attributes:[{id:"minecraft:max_health",base:100}],Tags:["new","iron"],equipment:{head:{id:"minecraft:iron_helmet"},chest:{id:"minecraft:iron_chestplate"},legs:{id:"minecraft:iron_leggings"},feet:{id:"minecraft:iron_boots"}}}
		summon minecraft:cow 4 300 0 {NoAI:1b,Tags:["new","tough"],attributes:[{id:"minecraft:armor_toughness",base:20}]}
		summon minecraft:cow 8 300 0 {NoAI:1b,Tags:["new","light"]}
	COMMANDS
	# Commands can't find the cows until their chunk has loaded.
	wait_for '\] cows loaded' 'execute if entity @e[tag=iron] if entity @e[tag=tough] if entity @e[tag=light] run say cows loaded'
	# Armor only counts once the cow has ticked, which can take a while on a server that is still catching up.
	wait_for 'Armor for entity Cow is 15.0' 'attribute @e[tag=iron,limit=1] minecraft:armor get'
	sed 's/^\t*//' <<-'COMMANDS'
		armor mode diminishing_share
		attribute @e[tag=iron,limit=1] minecraft:armor get
		damage @e[tag=iron,limit=1] 9 minecraft:cactus
		data get entity @e[tag=iron,limit=1] Health
		armor resistances on
		attribute @e[tag=iron,limit=1] damagetypes:physical_resistance get
		armor toughness knockback
		armor set toughness.knockback.max_percent 100
		damage @e[tag=tough,limit=1] 1 minecraft:mob_attack by @e[tag=iron,limit=1]
		damage @e[tag=light,limit=1] 1 minecraft:mob_attack by @e[tag=iron,limit=1]
		data get entity @e[tag=tough,limit=1] Motion
		data get entity @e[tag=light,limit=1] Motion
		armor save neoforge_test
		armor preset vanilla
		attribute @e[tag=iron,limit=1] minecraft:armor get
		armor preset neoforge_test
		reload
		armor
		attribute @e[tag=iron,limit=1] minecraft:armor get
		armor preset vanilla
		stop
	COMMANDS
} | ./gradlew --no-daemon --max-workers=2 "$@" :neoforge:runServer 2>&1 | tee "$log"
rm -f neoforge/run/config/scryhatarmor/presets/neoforge_test.json

# Without the repeats from waiting.
armor=$(grep -oE 'value of attribute Armor for entity Cow is [0-9.]+' "$log" | grep -oE '[0-9.]+$' | grep -vx '0.0' | uniq | paste -sd ' ')
if [[ $armor != '15.0 16.0 15.0 16.0' ]]; then
	echo "Expected 15.0 16.0 15.0 16.0 armor (vanilla, another mode, vanilla again, saved preset), got: $armor"
	exit 1
fi
motion=$(grep -oE 'entity data: \[.*\]' "$log" | grep -oE '\[[-0-9.]+d' | paste -sd ' ')
if [[ ! $motion =~ ^'[0.0d [0.4'[0-9]*d$ ]]; then
	echo "Expected only the cow without toughness to be knocked back, by 0.4, got: $motion"
	exit 1
fi
for check in 'has the following entity data: 95.0f' 'Physical.* for entity Cow is 20.0' \
	'Preset: neoforge_test$'; do
	if ! grep -qE "$check" "$log"; then
		echo "Missing: $check"
		exit 1
	fi
done
echo "NeoForge armor modes, resistances, toughness and presets work."
