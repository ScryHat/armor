package com.scryhat.armor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.scryhat.damagetypes.DamageKind;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

/**
 * One whole setup: the {@link Mode} and {@link ToughnessEffect}, the numbers of all of them, and the stats of armor pieces.
 * It never changes: {@link #with} makes another one.
 */
public final class Settings {
	static final String ARMOR = "armor";
	static final String TOUGHNESS = "toughness";
	/** Keys of the resistances that aren't a {@link DamageKind}, as in the settings of Damage Types. */
	static final String POISON_DURATION = "poison_duration";
	static final String POISON_SPEED = "poison_speed";
	/** The limits of the resistance attributes. */
	private static final double WEAKEST = -400;
	private static final double IMMUNE = 100;
	private static final double MOST_POINTS = 1000;

	private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** The base game's armor, and the starting values of everything that isn't in use. */
	public static final Settings VANILLA = new Settings();

	private Mode mode = Mode.VANILLA;
	private ToughnessEffect toughnessEffect = ToughnessEffect.VANILLA;
	private boolean resistances;
	private final Map<Mode, Map<String, Double>> modeNumbers = new EnumMap<>(Mode.class);
	private final Map<ToughnessEffect, Map<String, Double>> toughnessNumbers = new EnumMap<>(ToughnessEffect.class);
	/** By item, group or pattern: see {@link #matches}. */
	private final Map<Mode, Map<String, Map<String, Double>>> pieces = new EnumMap<>(Mode.class);
	private Map<String, Map<String, Double>> resistancePieces = new LinkedHashMap<>();

	private boolean vanillaFormula = true;
	/** What applies to each item, looked up once. Tags can change, but then the settings are loaded again. */
	private final Map<Item, Piece> found = new ConcurrentHashMap<>();

	/** What the settings change about an armor piece. Null and what isn't in the map stay as they are. */
	record Piece(@Nullable Double armor, @Nullable Double toughness, Map<String, Double> resistances) {
		static final Piece UNCHANGED = new Piece(null, null, Map.of());
	}

	private Settings() {
		for (Mode mode : Mode.values()) {
			modeNumbers.put(mode, normal(mode.numbers()));
			pieces.put(mode, new LinkedHashMap<>());
		}
		for (ToughnessEffect effect : ToughnessEffect.values()) {
			toughnessNumbers.put(effect, normal(effect.numbers()));
		}
		pieces.put(Mode.DIMINISHING_SHARE, StartingValues.diminishingShare());
		resistancePieces = StartingValues.resistances();
	}

	private static Map<String, Double> normal(List<Value> values) {
		Map<String, Double> numbers = new LinkedHashMap<>();
		values.forEach(value -> numbers.put(value.id(), value.normal()));
		return numbers;
	}

	public Mode mode() {
		return mode;
	}

	public ToughnessEffect toughnessEffect() {
		return toughnessEffect;
	}

	/** Whether armor pieces have resistances and weaknesses. */
	public boolean hasResistances() {
		return resistances;
	}

	double number(Mode mode, String id) {
		return modeNumbers.get(mode).get(id);
	}

	double number(ToughnessEffect effect, String id) {
		return toughnessNumbers.get(effect).get(id);
	}

	/** Whether armor blocks exactly what it does in the base game, so that its own code can do it. */
	public boolean isVanillaFormula() {
		return vanillaFormula;
	}

	Piece piece(Item item) {
		return found.computeIfAbsent(item, this::find);
	}

	private Piece find(Item item) {
		Map<String, Double> stats = combine(pieces.get(mode), item);
		Map<String, Double> resists = resistances ? combine(resistancePieces, item) : Map.of();
		return stats.isEmpty() && resists.isEmpty() ? Piece.UNCHANGED
				: new Piece(stats.get(ARMOR), stats.get(TOUGHNESS), resists);
	}

	/** An item's own entry wins over groups, and later groups over earlier ones. */
	private static Map<String, Double> combine(Map<String, Map<String, Double>> entries, Item item) {
		Identifier id = BuiltInRegistries.ITEM.getKey(item);
		Map<String, Double> values = new LinkedHashMap<>();
		entries.forEach((name, entry) -> {
			if (isGroup(name) && matches(name, item, id)) {
				values.putAll(entry);
			}
		});
		values.putAll(entries.getOrDefault(id.toString(), Map.of()));
		return values;
	}

	private static boolean isGroup(String name) {
		return name.startsWith("#") || name.contains("*");
	}

	/** Whether a tag, such as {@code #othermod:ruby_armor}, or a pattern, such as {@code minecraft:iron_*}, has the item. */
	private static boolean matches(String name, Item item, Identifier id) {
		if (name.startsWith("#")) {
			Identifier tag = Identifier.tryParse(name.substring(1));
			return tag != null && BuiltInRegistries.ITEM.wrapAsHolder(item).is(TagKey.create(Registries.ITEM, tag));
		}
		String[] parts = name.split("\\*", -1);
		String text = id.toString();
		int at = parts[0].length();
		if (!text.startsWith(parts[0])) {
			return false;
		}
		for (int i = 1; i < parts.length - 1; i++) {
			int next = text.indexOf(parts[i], at);
			if (next < 0) {
				return false;
			}
			at = next + parts[i].length();
		}
		String end = parts[parts.length - 1];
		return text.length() - end.length() >= at && text.endsWith(end);
	}

	/**
	 * These settings with one thing changed.
	 *
	 * @param value what to set, or null to remove it
	 * @param path  where it is in the JSON
	 */
	Settings with(@Nullable JsonElement value, String... path) {
		JsonObject json = toJson();
		JsonObject parent = json;
		for (int i = 0; i < path.length - 1; i++) {
			if (!parent.has(path[i])) {
				parent.add(path[i], new JsonObject());
			}
			parent = parent.getAsJsonObject(path[i]);
		}
		if (value == null) {
			parent.remove(path[path.length - 1]);
		} else {
			parent.add(path[path.length - 1], value);
		}
		return read(json, problem -> { });
	}

	/**
	 * Reads settings. What is missing gets its starting value, and so does what makes no sense.
	 *
	 * @param problems told about what makes no sense
	 * @throws JsonParseException if it isn't JSON at all
	 */
	static Settings parse(String text, Consumer<String> problems) {
		// Lenient, so comments are fine.
		JsonElement json = JsonParser.parseString(text);
		if (!json.isJsonObject()) {
			throw new JsonParseException("Expected { ... }");
		}
		return read(json.getAsJsonObject(), problems);
	}

	private static Settings read(JsonObject json, Consumer<String> problems) {
		Settings settings = new Settings();
		new Reader(problems).read(json, settings);
		settings.vanillaFormula = settings.mode == Mode.VANILLA && settings.toughnessEffect == ToughnessEffect.VANILLA
				&& settings.modeNumbers.get(Mode.VANILLA).equals(normal(Mode.VANILLA.numbers()));
		return settings;
	}

	private record Reader(Consumer<String> problems) {
		void read(JsonObject json, Settings into) {
			json.entrySet().forEach(entry -> {
				String key = entry.getKey();
				JsonElement value = entry.getValue();
				switch (key) {
					case "mode" -> {
						Mode mode = Mode.byId(text(value));
						if (mode == null) {
							problems.accept("there is no mode " + value);
						} else {
							into.mode = mode;
						}
					}
					case "toughness" -> object(key, value).entrySet().forEach(e -> toughness(e.getKey(), e.getValue(), into));
					case "modes" -> object(key, value).entrySet().forEach(e -> {
						Mode mode = Mode.byId(e.getKey());
						if (mode == null) {
							problems.accept("there is no mode \"" + e.getKey() + "\"");
							return;
						}
						object(e.getKey(), e.getValue()).entrySet().forEach(number -> {
							if (number.getKey().equals("pieces")) {
								into.pieces.put(mode, pieces(number.getValue(), List.of(ARMOR, TOUGHNESS), 0, MOST_POINTS));
							} else {
								number(mode.id(), mode.numbers(), number.getKey(), number.getValue(), into.modeNumbers.get(mode));
							}
						});
					});
					case "resistances" -> object(key, value).entrySet().forEach(e -> {
						switch (e.getKey()) {
							case "enabled" -> {
								if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isBoolean()) {
									into.resistances = e.getValue().getAsBoolean();
								} else {
									problems.accept("resistances are either enabled true or false, not " + e.getValue());
								}
							}
							case "pieces" -> into.resistancePieces = pieces(e.getValue(), resistanceTypes(), WEAKEST, IMMUNE);
							default -> problems.accept("resistances have no \"" + e.getKey() + "\"");
						}
					});
					// The name of the preset it came from: see SettingsStore.
					case SettingsStore.PRESET -> { }
					default -> problems.accept("there is no setting \"" + key + "\"");
				}
			});
		}

		private void toughness(String key, JsonElement value, Settings into) {
			if (key.equals("effect")) {
				ToughnessEffect effect = ToughnessEffect.byId(text(value));
				if (effect == null) {
					problems.accept("there is no toughness effect " + value);
				} else {
					into.toughnessEffect = effect;
				}
				return;
			}
			ToughnessEffect effect = ToughnessEffect.byId(key);
			if (effect == null) {
				problems.accept("toughness has no \"" + key + "\"");
				return;
			}
			object(key, value).entrySet().forEach(e ->
					number(key, effect.numbers(), e.getKey(), e.getValue(), into.toughnessNumbers.get(effect)));
		}

		private void number(String where, List<Value> known, String key, JsonElement value, Map<String, Double> into) {
			for (Value number : known) {
				if (number.id().equals(key)) {
					Double parsed = number(where + " " + key, value, number.min(), number.max());
					if (parsed != null) {
						into.put(key, parsed);
					}
					return;
				}
			}
			problems.accept(where + " has no \"" + key + "\"");
		}

		private Map<String, Map<String, Double>> pieces(JsonElement json, List<String> keys, double min, double max) {
			Map<String, Map<String, Double>> pieces = new LinkedHashMap<>();
			object("pieces", json).entrySet().forEach(piece -> {
				String name = piece.getKey();
				// Not a problem if it isn't there: presets can be for worlds with other mods.
				if (Identifier.tryParse(name.replace("*", "").replaceFirst("^#", "")) == null) {
					problems.accept("\"" + name + "\" can't be the name of an item");
					return;
				}
				Map<String, Double> values = new LinkedHashMap<>();
				object(name, piece.getValue()).entrySet().forEach(entry -> {
					if (!keys.contains(entry.getKey())) {
						problems.accept(name + " can't have \"" + entry.getKey() + "\", only " + String.join(", ", keys));
						return;
					}
					Double value = number(name + " " + entry.getKey(), entry.getValue(), min, max);
					if (value != null) {
						values.put(entry.getKey(), value);
					}
				});
				pieces.put(isGroup(name) || name.contains(":") ? name : "minecraft:" + name, values);
			});
			return pieces;
		}

		private @Nullable Double number(String what, JsonElement json, double min, double max) {
			if (!json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber() || !Double.isFinite(json.getAsDouble())) {
				problems.accept(what + " has to be a number, not " + json);
				return null;
			}
			double value = json.getAsDouble();
			if (value < min || value > max) {
				problems.accept(what + " has to be from " + show(min) + " to " + show(max));
			}
			return Math.clamp(value, min, max);
		}

		private JsonObject object(String what, JsonElement json) {
			if (json.isJsonObject()) {
				return json.getAsJsonObject();
			}
			problems.accept(what + " has to be { ... }, not " + json);
			return new JsonObject();
		}

		private static String text(JsonElement json) {
			return json.isJsonPrimitive() ? json.getAsString() : "";
		}
	}

	/** What armor pieces can resist. The last two work like the settings of the same names in Damage Types. */
	static List<String> resistanceTypes() {
		List<String> types = new ArrayList<>();
		for (DamageKind kind : DamageKind.values()) {
			if (kind.isResistible()) {
				types.add(kind.id());
			}
		}
		types.add(POISON_DURATION);
		types.add(POISON_SPEED);
		return types;
	}

	/** Everything, starting values included, so that the file shows what there is to change. */
	JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("mode", mode.id());
		JsonObject toughness = new JsonObject();
		toughness.addProperty("effect", toughnessEffect.id());
		toughnessNumbers.forEach((effect, numbers) -> {
			if (!numbers.isEmpty()) {
				toughness.add(effect.id(), toJson(numbers));
			}
		});
		json.add("toughness", toughness);
		JsonObject resists = new JsonObject();
		resists.addProperty("enabled", resistances);
		resists.add("pieces", piecesToJson(resistancePieces));
		json.add("resistances", resists);
		JsonObject modes = new JsonObject();
		modeNumbers.forEach((mode, numbers) -> {
			JsonObject values = toJson(numbers);
			values.add("pieces", piecesToJson(pieces.get(mode)));
			modes.add(mode.id(), values);
		});
		json.add("modes", modes);
		return json;
	}

	private static JsonObject piecesToJson(Map<String, Map<String, Double>> pieces) {
		JsonObject json = new JsonObject();
		pieces.forEach((name, values) -> json.add(name, toJson(values)));
		return json;
	}

	private static JsonObject toJson(Map<String, Double> numbers) {
		JsonObject json = new JsonObject();
		numbers.forEach((key, value) -> json.add(key, toJson(value)));
		return json;
	}

	/** 4 instead of 4.0. */
	static JsonPrimitive toJson(double value) {
		return value == Math.rint(value) && Math.abs(value) < 1e9 ? new JsonPrimitive((long) value) : new JsonPrimitive(value);
	}

	static String show(double value) {
		return toJson(value).getAsString();
	}

	/** For people: like {@link #toJson}, but with each armor piece on one line. */
	static String toText(JsonObject json) {
		// Objects that only have numbers in them.
		return Pattern.compile("\\{\\s*((?:\"[a-z_]+\": -?[0-9.]+(?:E-?[0-9]+)?,?\\s*)+)}").matcher(PRETTY.toJson(json))
				.replaceAll(match -> "{ " + match.group(1).strip().replaceAll("\\s*\\n\\s*", " ") + " }")
				.replace("  ", "\t") + "\n";
	}
}
