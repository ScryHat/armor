package com.scryhat.armor;

import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** What toughness does. Works with every {@link Mode}. */
public enum ToughnessEffect {
	/** As in the base game: armor holds up better against big hits. Modes where the size of a hit doesn't matter ignore it. */
	VANILLA("armor holds up better against big hits"),
	/** Each point takes a little damage off every hit before armor does its part. */
	FLAT("takes a little damage off every hit first",
			new Value("damage_per_point", 0.1, 0, 1000), Value.maxPercent(50)),
	/** Each point means less knockback, and shorter staggers and stuns: see {@link Toughness}. */
	KNOCKBACK("less knockback, and shorter staggers and stuns from other mods",
			new Value("percent_per_point", 5, 0, 100), Value.maxPercent(80)),
	NONE("nothing");

	private final String id = name().toLowerCase(Locale.ROOT);
	private final String description;
	private final List<Value> numbers;

	ToughnessEffect(String description, Value... numbers) {
		this.description = description;
		this.numbers = List.of(numbers);
	}

	/** The name in the settings and commands, such as {@code knockback}. */
	public String id() {
		return id;
	}

	String description() {
		return description;
	}

	List<Value> numbers() {
		return numbers;
	}

	static @Nullable ToughnessEffect byId(String id) {
		for (ToughnessEffect effect : values()) {
			if (effect.id.equals(id)) {
				return effect;
			}
		}
		return null;
	}
}
