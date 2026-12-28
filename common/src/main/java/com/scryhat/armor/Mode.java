package com.scryhat.armor;

import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** The formulas for how much of a hit armor blocks. Each has numbers of its own, which {@link Settings} keep. */
public enum Mode {
	/** The base game's: 4% for each point, but big hits get through more, and toughness makes up for that. */
	VANILLA("base game: big hits get through more",
			new Value("percent_per_point", 4, 0, 100), Value.maxPercent(80)),
	/** The same share of every hit, big or small. More armor always helps, but each point less than the one before. */
	DIMINISHING_SHARE("the same share of every hit, and each point adds less than the last",
			new Value("half_at", 20, 0.01, 10_000), Value.maxPercent(100)),
	/** Each point blocks the same percent of every hit. */
	FLAT_PERCENT("each point blocks a fixed percent",
			new Value("percent_per_point", 4, 0, 100), Value.maxPercent(80)),
	/** Each point takes the same amount off every hit, so armor is best against small ones. */
	FLAT_AMOUNT("each point takes a fixed amount of damage off",
			new Value("damage_per_point", 0.15, 0, 1000), Value.maxPercent(80)),
	/** Armor against the size of the hit: great against small ones, poor against big ones. */
	HIT_SIZE_SHARE("armor weighed against the size of the hit",
			new Value("hit_size_weight", 2, 0.01, 1000), Value.maxPercent(100));

	private final String id = name().toLowerCase(Locale.ROOT);
	private final String description;
	private final List<Value> numbers;

	Mode(String description, Value... numbers) {
		this.description = description;
		this.numbers = List.of(numbers);
	}

	/** The name in the settings and commands, such as {@code flat_percent}. */
	public String id() {
		return id;
	}

	String description() {
		return description;
	}

	List<Value> numbers() {
		return numbers;
	}

	static @Nullable Mode byId(String id) {
		for (Mode mode : Mode.values()) {
			if (mode.id.equals(id)) {
				return mode;
			}
		}
		return null;
	}
}
