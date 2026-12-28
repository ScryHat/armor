package com.scryhat.armor;

import java.util.LinkedHashMap;
import java.util.Map;

/** What armor pieces start with in the settings that aren't the base game's. All of it is meant to be tuned. */
final class StartingValues {
	private StartingValues() {
	}

	/**
	 * Armor points for {@link Mode#DIMINISHING_SHARE}, where 20 points block half. Full sets have: leather 6, copper 9, gold 10,
	 * chainmail 12, iron 16, diamond 30, netherite 40.
	 */
	static Map<String, Map<String, Double>> diminishingShare() {
		Map<String, Map<String, Double>> pieces = new LinkedHashMap<>();
		set(pieces, "leather", 1, 2, 2, 1);
		set(pieces, "copper", 2, 3, 3, 1);
		set(pieces, "golden", 2, 4, 3, 1);
		set(pieces, "chainmail", 2, 5, 4, 1);
		set(pieces, "iron", 3, 6, 5, 2);
		set(pieces, "diamond", 5, 12, 9, 4);
		set(pieces, "netherite", 6, 16, 12, 6);
		pieces.put("minecraft:turtle_helmet", Map.of(Settings.ARMOR, 3.0));
		return pieces;
	}

	private static void set(Map<String, Map<String, Double>> pieces, String material, double helmet, double chestplate,
			double leggings, double boots) {
		pieces.put("minecraft:" + material + "_helmet", Map.of(Settings.ARMOR, helmet));
		pieces.put("minecraft:" + material + "_chestplate", Map.of(Settings.ARMOR, chestplate));
		pieces.put("minecraft:" + material + "_leggings", Map.of(Settings.ARMOR, leggings));
		pieces.put("minecraft:" + material + "_boots", Map.of(Settings.ARMOR, boots));
	}

	/** In percent for each piece, so a full set has four times as much. */
	static Map<String, Map<String, Double>> resistances() {
		Map<String, Map<String, Double>> pieces = new LinkedHashMap<>();
		pieces.put("minecraft:leather_*", values("frost", 10, "fire", -5));
		pieces.put("minecraft:copper_*", values(Settings.POISON_DURATION, 10, "lightning", -5));
		pieces.put("minecraft:chainmail_*", values("physical", 5, "lightning", -5));
		pieces.put("minecraft:iron_*", values("physical", 5, "lightning", -5));
		pieces.put("minecraft:golden_*", values("arcane", 10, "spirit", 10, "physical", -5));
		pieces.put("minecraft:diamond_*", values("physical", 5, "fire", 3, "frost", 3, "lightning", 3, "arcane", 3, "spirit", 3,
				Settings.POISON_DURATION, 3));
		pieces.put("minecraft:netherite_*", values("physical", 5, "fire", 10, "frost", -5));
		return pieces;
	}

	private static Map<String, Double> values(Object... values) {
		Map<String, Double> map = new LinkedHashMap<>();
		for (int i = 0; i < values.length; i += 2) {
			map.put((String) values[i], ((Integer) values[i + 1]).doubleValue());
		}
		return map;
	}
}
