package com.scryhat.armor;

/** A number in the settings, with its default and limits. */
record Value(String id, double normal, double min, double max) {
	/** The most that something can block or reduce. */
	static Value maxPercent(double normal) {
		return new Value("max_percent", normal, 0, 100);
	}
}
