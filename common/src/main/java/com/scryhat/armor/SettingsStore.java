package com.scryhat.armor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Keeps the {@link Settings}: those of each world in {@code scryhatarmor.json} in the world's folder, and presets for all
 * worlds in {@code config/scryhatarmor/presets}. Changing a world never changes the preset that it came from.
 */
public final class SettingsStore {
	/** In a world's file: the preset it came from. */
	static final String PRESET = "preset";
	/** The base game's armor. Always there, and can't be replaced. */
	static final String VANILLA = "vanilla";
	static final String NAMES = "[a-z0-9_-]{1,64}";

	private static final Logger LOGGER = LoggerFactory.getLogger("Armor");
	private static final String HELP = """
			// How armor works in this world. Edit it and run /reload, or use the /armor command. README, with what everything means:
			// https://github.com/ScryHat/armor#settings
			""";

	private static @Nullable SettingsStore current;

	private final MinecraftServer server;
	private final Path file;
	private final Path presets;
	private final Consumer<SettingsPayload> sendToAll;
	private String preset = VANILLA;
	/** The file can't be read. Before writing over it, it is copied. */
	private boolean broken;

	private SettingsStore(MinecraftServer server, Path configFolder, Consumer<SettingsPayload> sendToAll) {
		this.server = server;
		this.file = server.getWorldPath(LevelResource.ROOT).resolve(Armor.MOD_ID + ".json");
		this.presets = configFolder.resolve(Armor.MOD_ID).resolve("presets");
		this.sendToAll = sendToAll;
	}

	/** For the entrypoints: when a server has started. */
	public static void start(MinecraftServer server, Path configFolder, Consumer<SettingsPayload> sendToAll) {
		current = new SettingsStore(server, configFolder, sendToAll);
		current.load();
	}

	/** For the entrypoints: when a server has reloaded its data packs, which also changes tags. */
	public static void reload() {
		if (current != null) {
			current.load();
		}
	}

	/** For the entrypoints: when a server has stopped. */
	public static void stop() {
		current = null;
		Armor.setServer(null);
	}

	/** For the entrypoints: what to send to a player who joins. */
	public static SettingsPayload payload() {
		String json = Armor.settings().toJson().toString();
		if (json.length() > SettingsPayload.MAX_LENGTH) {
			LOGGER.warn("There are too many settings to send to players, so their tooltips show the base game's armor");
			json = "{}";
		}
		return new SettingsPayload(json);
	}

	static SettingsStore get() {
		if (current == null) {
			throw new IllegalStateException("The server hasn't started yet");
		}
		return current;
	}

	private void load() {
		Settings settings = Settings.VANILLA;
		broken = false;
		try {
			Files.createDirectories(presets);
			if (Files.exists(file)) {
				String text = Files.readString(file);
				settings = Settings.parse(text, problem -> LOGGER.warn("In {}: {}", file, problem));
				JsonObject json = JsonParser.parseString(text).getAsJsonObject();
				preset = json.has(PRESET) && json.get(PRESET).isJsonPrimitive() ? json.get(PRESET).getAsString() : VANILLA;
			} else {
				save(settings);
			}
		} catch (IOException | JsonParseException e) {
			broken = true;
			// While a server runs, a typo shouldn't undo everything.
			settings = Armor.settings();
			LOGGER.error("Can't read {}, so armor stays as it is", file, e);
		}
		apply(settings);
	}

	/** Whether the world's file couldn't be read. */
	boolean isBroken() {
		return broken;
	}

	/** Changes the world's settings. */
	void change(Settings settings) throws IOException {
		save(settings);
		apply(settings);
	}

	private void apply(Settings settings) {
		ArmorPieces.change(server, settings);
		sendToAll.accept(payload());
	}

	private void save(Settings settings) throws IOException {
		if (broken) {
			Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			broken = false;
		}
		JsonObject json = new JsonObject();
		json.addProperty(PRESET, preset);
		settings.toJson().entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue()));
		write(file, HELP + Settings.toText(json));
	}

	/** Not directly, so that a crash can't leave half a file. */
	private static void write(Path file, String text) throws IOException {
		Path temporary = file.resolveSibling(file.getFileName() + ".new");
		Files.writeString(temporary, text);
		Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
	}

	/** The preset that this world's settings came from. They can have changed since. */
	String preset() {
		return preset;
	}

	boolean hasChangedSincePreset() {
		try {
			return !readPreset(preset, problem -> { }).toJson().equals(Armor.settings().toJson());
		} catch (IOException | JsonParseException e) {
			return true;
		}
	}

	List<String> presets() {
		try (Stream<Path> files = Files.list(presets)) {
			return Stream.concat(Stream.of(VANILLA), files.map(path -> path.getFileName().toString())
					.filter(name -> name.matches(NAMES + "\\.json"))
					.map(name -> name.substring(0, name.length() - ".json".length()))
					.filter(name -> !name.equals(VANILLA)).sorted()).toList();
		} catch (IOException e) {
			return List.of(VANILLA);
		}
	}

	/** Gives the world the settings of a preset. */
	void usePreset(String name) throws IOException {
		Settings settings = readPreset(name, problem -> LOGGER.warn("In preset {}: {}", name, problem));
		preset = name;
		change(settings);
	}

	private Settings readPreset(String name, Consumer<String> problems) throws IOException {
		return name.equals(VANILLA) ? Settings.VANILLA
				: Settings.parse(Files.readString(presets.resolve(name + ".json")), problems);
	}

	/** Saves the world's settings as a preset, over one of the same name. */
	void savePreset(String name) throws IOException {
		Files.createDirectories(presets);
		write(presets.resolve(name + ".json"), Settings.toText(Armor.settings().toJson()));
		preset = name;
		save(Armor.settings());
	}
}
