package com.scryhat.armor;

/** How much damage armor lets through, by the {@link Settings}. Only numbers, so that it can be tested by itself. */
final class ArmorFormula {
	private ArmorFormula() {
	}

	/** What {@link ToughnessEffect#FLAT} leaves of a hit. Before {@link #blockedShare}. */
	static double afterToughness(Settings settings, double damage, double toughness) {
		if (settings.toughnessEffect() != ToughnessEffect.FLAT) {
			return damage;
		}
		double most = damage * settings.number(ToughnessEffect.FLAT, "max_percent") / 100;
		return damage - Math.min(most, toughness * settings.number(ToughnessEffect.FLAT, "damage_per_point"));
	}

	/** The share of a hit that armor blocks, from 0 to 1. */
	static double blockedShare(Settings settings, double damage, double armor, double toughness) {
		if (damage <= 0 || armor <= 0) {
			return 0;
		}
		Mode mode = settings.mode();
		double max = settings.number(mode, "max_percent") / 100;
		// The base game divides the damage by 2 + toughness / 4. This is that, as how much smaller a hit seems.
		double hitSize = settings.toughnessEffect() == ToughnessEffect.VANILLA ? damage / (1 + toughness / 8) : damage;
		double share = switch (mode) {
			case VANILLA -> {
				double perPoint = settings.number(mode, "percent_per_point") / 100;
				yield Math.max(armor - hitSize / 2, armor * 0.2) * perPoint;
			}
			case DIMINISHING_SHARE -> armor / (armor + settings.number(mode, "half_at"));
			case FLAT_PERCENT -> armor * settings.number(mode, "percent_per_point") / 100;
			case FLAT_AMOUNT -> armor * settings.number(mode, "damage_per_point") / damage;
			case HIT_SIZE_SHARE -> armor / (armor + settings.number(mode, "hit_size_weight") * hitSize);
		};
		return Math.clamp(share, 0, max);
	}

	/** What is left of a hit after toughness and armor. */
	static double damageAfterArmor(Settings settings, double damage, double armor, double toughness) {
		double left = afterToughness(settings, damage, toughness);
		return left * (1 - blockedShare(settings, left, armor, toughness));
	}
}
