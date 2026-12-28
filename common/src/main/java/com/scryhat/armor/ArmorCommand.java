package com.scryhat.armor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;

/** {@code /armor}, which changes the {@link Settings} of the world while playing. For operators. */
public final class ArmorCommand {
	private static final double[] EXAMPLE_HITS = {3, 6, 10, 20, 40};

	private ArmorCommand() {
	}

	@FunctionalInterface
	private interface Action {
		void run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException, IOException;
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> mode = Commands.literal("mode");
		for (Mode each : Mode.values()) {
			mode.then(does(Commands.literal(each.id()), context ->
					change(context, "Armor mode: " + each.id() + " (" + each.description() + ")", text(each.id()), "mode")));
		}
		LiteralArgumentBuilder<CommandSourceStack> toughness = Commands.literal("toughness");
		for (ToughnessEffect each : ToughnessEffect.values()) {
			toughness.then(does(Commands.literal(each.id()), context ->
					change(context, "Toughness: " + each.id() + " (" + each.description() + ")", text(each.id()), "toughness", "effect")));
		}
		LiteralArgumentBuilder<CommandSourceStack> resistances = Commands.literal("resistances");
		for (boolean on : new boolean[] {true, false}) {
			resistances.then(does(Commands.literal(on ? "on" : "off"), context ->
					change(context, "Resistances of armor: " + (on ? "on" : "off"), new JsonPrimitive(on), "resistances", "enabled")));
		}

		dispatcher.register(does(Commands.literal("armor").requires(Versioned.operators()),
				ArmorCommand::show)
				.then(mode)
				.then(toughness)
				.then(resistances)
				.then(Commands.literal("set").then(word("value").suggests(
						Versioned.suggestions(() -> numbers().keySet()))
						.then(does(Commands.argument("number", Versioned.number()), ArmorCommand::set))))
				.then(Commands.literal("piece").then(item()
						.then(piece(Settings.ARMOR, false))
						.then(piece(Settings.TOUGHNESS, false))
						.then(resistance())
						.then(does(Commands.literal("reset"), ArmorCommand::reset))))
				.then(does(Commands.literal("check"), ArmorCommand::check))
				.then(does(Commands.literal("presets"), context -> tell(context,
						"Presets: " + String.join(", ", SettingsStore.get().presets()))))
				.then(Commands.literal("preset").then(does(word("name").suggests(
						Versioned.suggestions(() -> SettingsStore.get().presets())), ArmorCommand::preset)))
				.then(Commands.literal("save").then(does(word("name").suggests(
						Versioned.suggestions(() -> SettingsStore.get().presets().stream()
								.filter(name -> !name.equals(SettingsStore.VANILLA)).toList())), ArmorCommand::save))));
	}

	private static <T extends ArgumentBuilder<CommandSourceStack, T>> T does(T node, Action action) {
		return node.executes(context -> {
			try {
				action.run(context);
				return 1;
			} catch (NoSuchFileException e) {
				throw error("There is no such preset. See /armor presets");
			} catch (IOException e) {
				throw error("Can't read or write the settings: " + e);
			} catch (JsonParseException e) {
				throw error("That preset isn't valid JSON: " + e.getMessage());
			}
		});
	}

	private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name) {
		return Commands.argument(name, Versioned.word());
	}

	private static RequiredArgumentBuilder<CommandSourceStack, Identifier> item() {
		return Commands.argument("item", IdentifierArgument.id()).suggests(
				Versioned.suggestions(() -> BuiltInRegistries.ITEM.stream().filter(ArmorCommand::isArmor)
						.map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).toList()));
	}

	private static boolean isArmor(Item item) {
		Equippable equippable = item.components().get(DataComponents.EQUIPPABLE);
		return equippable != null && equippable.slot().isArmor();
	}

	private static LiteralArgumentBuilder<CommandSourceStack> piece(String stat, boolean resistance) {
		return Commands.literal(stat).then(does(Commands.argument("number", Versioned.number()), context -> {
			String item = armorPiece(context);
			double number = Versioned.number(context, "number");
			Settings settings = Armor.settings();
			String[] pieces = resistance ? new String[] {"resistances", "pieces"} : new String[] {"modes", settings.mode().id(), "pieces"};
			// Only what is set for the item itself, not what it has from groups: those keep working.
			JsonObject json = settings.toJson();
			for (String key : pieces) {
				json = json.getAsJsonObject(key);
			}
			JsonObject values = json.has(item) ? json.getAsJsonObject(item) : new JsonObject();
			values.add(stat, Settings.toJson(number));
			String where = resistance ? (settings.hasResistances() ? "" : ". Resistances are off: /armor resistances on")
					: " in mode " + settings.mode().id();
			change(context, item + ": " + stat + " " + Settings.show(number) + (resistance ? "%" : "") + where, values,
					append(pieces, item));
		}));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> resistance() {
		LiteralArgumentBuilder<CommandSourceStack> resistance = Commands.literal("resistance");
		Settings.resistanceTypes().forEach(type -> resistance.then(piece(type, true)));
		return resistance;
	}

	private static void reset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException, IOException {
		String item = armorPiece(context);
		Settings settings = Armor.settings();
		SettingsStore.get().change(settings.with(null, "modes", settings.mode().id(), "pieces", item)
				.with(null, "resistances", "pieces", item));
		say(context, item + " has no settings of its own any more in mode " + settings.mode().id());
	}

	private static String armorPiece(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		Identifier id = IdentifierArgument.getId(context, "item");
		if (BuiltInRegistries.ITEM.getOptional(id).filter(ArmorCommand::isArmor).isEmpty()) {
			throw error(id + " isn't an armor item");
		}
		return id.toString();
	}

	private static String[] append(String[] path, String last) {
		String[] longer = Arrays.copyOf(path, path.length + 1);
		longer[path.length] = last;
		return longer;
	}

	/** The numbers that {@code /armor set} can change, such as {@code flat_percent.max_percent}, and where they are. */
	private static Map<String, String[]> numbers() {
		Map<String, String[]> numbers = new LinkedHashMap<>();
		for (Mode mode : Mode.values()) {
			mode.numbers().forEach(value -> numbers.put(mode.id() + "." + value.id(), new String[] {"modes", mode.id(), value.id()}));
		}
		for (ToughnessEffect effect : ToughnessEffect.values()) {
			effect.numbers().forEach(value ->
					numbers.put("toughness." + effect.id() + "." + value.id(), new String[] {"toughness", effect.id(), value.id()}));
		}
		return numbers;
	}

	private static void set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException, IOException {
		String name = Versioned.word(context, "value");
		String[] path = numbers().get(name);
		if (path == null) {
			throw error("There is no value " + name + ". There are: " + String.join(", ", numbers().keySet()));
		}
		double number = Versioned.number(context, "number");
		change(context, name + ": " + Settings.show(number), Settings.toJson(number), path);
	}

	/** Changes one thing, or says why it can't be that. */
	private static void change(CommandContext<CommandSourceStack> context, String message, JsonElement value, String... path)
			throws CommandSyntaxException, IOException {
		JsonObject json = new JsonObject();
		JsonObject parent = json;
		for (int i = 0; i < path.length - 1; i++) {
			JsonObject child = new JsonObject();
			parent.add(path[i], child);
			parent = child;
		}
		parent.add(path[path.length - 1], value);
		StringBuilder problem = new StringBuilder();
		Settings.parse(json.toString(), found -> problem.append(problem.isEmpty() ? "" : ", ").append(found));
		if (!problem.isEmpty()) {
			throw error("Not changed: " + problem);
		}
		SettingsStore.get().change(Armor.settings().with(value, path));
		say(context, message);
	}

	private static void preset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException, IOException {
		String name = presetName(context);
		SettingsStore.get().usePreset(name);
		say(context, "This world now uses the armor preset " + name + ": " + summary(Armor.settings()));
	}

	private static void save(CommandContext<CommandSourceStack> context) throws CommandSyntaxException, IOException {
		String name = presetName(context);
		if (name.equals(SettingsStore.VANILLA)) {
			throw error("The preset vanilla is always the base game's armor. Pick another name");
		}
		SettingsStore.get().savePreset(name);
		say(context, "Saved this world's armor as the preset " + name + ". Use it in any world with /armor preset " + name);
	}

	private static String presetName(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		String name = Versioned.word(context, "name");
		if (!name.matches(SettingsStore.NAMES)) {
			throw error("Names of presets can only have small letters, digits, _ and -");
		}
		return name;
	}

	private static void show(CommandContext<CommandSourceStack> context) {
		SettingsStore store = SettingsStore.get();
		Settings settings = Armor.settings();
		tell(context, "Preset: " + store.preset() + (store.hasChangedSincePreset() ? " (changed since)" : ""));
		tell(context, "Mode: " + settings.mode().id() + " (" + settings.mode().description() + ")"
				+ numbers(settings.mode().numbers(), value -> settings.number(settings.mode(), value.id())));
		ToughnessEffect effect = settings.toughnessEffect();
		tell(context, "Toughness: " + effect.id() + " (" + (isUseless(settings) ? "does nothing in this mode" : effect.description()) + ")"
				+ numbers(effect.numbers(), value -> settings.number(effect, value.id())));
		tell(context, "Resistances of armor: " + (settings.hasResistances() ? "on" : "off"));
		if (store.isBroken()) {
			tell(context, "The world's scryhatarmor.json can't be read. See the log. Changing anything here replaces it, and keeps a copy.");
		}
	}

	private static String summary(Settings settings) {
		return "mode " + settings.mode().id() + ", toughness " + settings.toughnessEffect().id() + ", resistances "
				+ (settings.hasResistances() ? "on" : "off");
	}

	/** The base game's toughness is about big hits, and in these modes the size of a hit doesn't matter to armor. */
	private static boolean isUseless(Settings settings) {
		return settings.toughnessEffect() == ToughnessEffect.VANILLA && settings.mode() != Mode.VANILLA
				&& settings.mode() != Mode.HIT_SIZE_SHARE;
	}

	private static String numbers(List<Value> values, ToDoubleFunction<Value> number) {
		return values.stream().map(value -> ", " + value.id() + " " + Settings.show(number.applyAsDouble(value)))
				.collect(Collectors.joining());
	}

	/** What the armor of whoever runs it does against some hits. */
	private static void check(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		if (!(context.getSource().getEntityOrException() instanceof LivingEntity entity)) {
			throw error("Only something alive can wear armor");
		}
		Settings settings = Armor.settings();
		double armor = entity.getAttributeValue(Attributes.ARMOR);
		// The base game rounds down.
		double points = settings.isVanillaFormula() ? Math.floor(armor) : armor;
		double toughness = entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
		tell(context, "You have " + rounded(armor) + " armor and " + rounded(toughness) + " toughness");
		for (double hit : EXAMPLE_HITS) {
			double left = ArmorFormula.damageAfterArmor(settings, hit, points, toughness);
			tell(context, "A hit of " + Settings.show(hit) + " deals " + rounded(left) + " (" + Math.round(100 - 100 * left / hit)
					+ "% blocked)");
		}
		double knockback = Toughness.knockbackResistance(entity, entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
		if (knockback != 0) {
			tell(context, Math.round(100 * knockback) + "% less knockback");
		}
	}

	private static String rounded(double value) {
		return Settings.show(Math.round(value * 100) / 100.0);
	}

	private static JsonPrimitive text(String text) {
		return new JsonPrimitive(text);
	}

	private static void tell(CommandContext<CommandSourceStack> context, String message) {
		context.getSource().sendSuccess(() -> Component.literal(message), false);
	}

	/** Like {@link #tell}, but other operators see it too, because something changed. */
	private static void say(CommandContext<CommandSourceStack> context, String message) {
		context.getSource().sendSuccess(() -> Component.literal(message), true);
	}

	private static CommandSyntaxException error(String message) {
		return new SimpleCommandExceptionType(Component.literal(message)).create();
	}
}
