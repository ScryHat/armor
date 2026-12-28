package com.scryhat.armor;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.scryhat.damagetypes.DamageKind;
import com.scryhat.damagetypes.Resistances;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The settings are for the whole world, and tests run at the same time. So each test that changes them changes them back
 * before its tick is over: see {@link #with}.
 */
public class ArmorGameTests {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	@GameTest
	public void startsAsTheBaseGame(GameTestHelper helper) {
		helper.assertTrue(Armor.settings().isVanillaFormula(), "not the base game's formula");
		helper.assertTrue(!Armor.settings().hasResistances(), "resistances are on");
		ItemStack stack = new ItemStack(Items.DIAMOND_CHESTPLATE);
		ItemAttributeModifiers modifiers = stack.get(DataComponents.ATTRIBUTE_MODIFIERS);
		helper.assertTrue(ArmorPieces.modify(stack, modifiers) == modifiers, "changed the stats of an item");
		LivingEntity target = target(helper, 15, 0);
		assertClose(helper, 1.38, lost(helper, target, 3), "3 damage with 15 armor");
		assertClose(helper, 16, lost(helper, target, 20), "20 damage with 15 armor");
		// As in the base game, more than 30 armor or 20 toughness isn't possible.
		LivingEntity most = target(helper, 100, 100);
		assertClose(helper, 30, most.getAttributeValue(Attributes.ARMOR), "most armor");
		assertClose(helper, 20, most.getAttributeValue(Attributes.ARMOR_TOUGHNESS), "most toughness");
		helper.succeed();
	}

	/** Our version of the base game's formula, which is there for when its numbers are changed. */
	@GameTest
	public void vanillaFormulaIsTheSame(GameTestHelper helper) {
		LivingEntity victim = target(helper, 0, 0);
		DamageSource source = helper.getLevel().damageSources().cactus();
		for (int armor = 0; armor <= 30; armor++) {
			for (int toughness = 0; toughness <= 20; toughness += 4) {
				for (float damage : new float[] {0.5F, 1, 3, 7, 10, 20, 45, 100, 1000}) {
					assertClose(helper, CombatRules.getDamageAfterAbsorb(victim, damage, source, armor, toughness),
							ArmorFormula.damageAfterArmor(Settings.VANILLA, damage, armor, toughness),
							damage + " damage, " + armor + " armor, " + toughness + " toughness");
				}
			}
		}
		helper.succeed();
	}

	/** The numbers that the formulas were chosen by, with full iron. */
	@GameTest
	public void modes(GameTestHelper helper) {
		assertMode(helper, Mode.DIMINISHING_SHARE, 16, 3, 1.667, 20, 11.111);
		assertMode(helper, Mode.FLAT_PERCENT, 15, 3, 1.2, 20, 8);
		assertMode(helper, Mode.FLAT_AMOUNT, 15, 3, 0.75, 20, 17.75);
		assertMode(helper, Mode.HIT_SIZE_SHARE, 15, 3, 0.857, 20, 14.545);
		// Capped at 80%, or not at all.
		assertMode(helper, Mode.FLAT_PERCENT, 25, 10, 2, 100, 20);
		assertMode(helper, Mode.FLAT_AMOUNT, 100, 10, 2, 100, 85);
		assertMode(helper, Mode.DIMINISHING_SHARE, 180, 10, 1, 100, 10);
		// Half points count.
		assertMode(helper, Mode.FLAT_PERCENT, 2.5, 10, 9, 100, 90);
		helper.succeed();
	}

	private static void assertMode(GameTestHelper helper, Mode mode, double armor, float small, double afterSmall, float big,
			double afterBig) {
		with(helper, Settings.VANILLA.with(text(mode.id()), "mode"), () -> {
			LivingEntity target = target(helper, armor, 0);
			assertClose(helper, afterSmall, lost(helper, target, small), mode + " with " + armor + " armor, " + small + " damage");
			assertClose(helper, afterBig, lost(helper, target, big), mode + " with " + armor + " armor, " + big + " damage");
		});
	}

	@GameTest
	public void numbersOfAModeCanChange(GameTestHelper helper) {
		with(helper, Settings.VANILLA.with(text("diminishing_share"), "mode")
				.with(Settings.toJson(10), "modes", "diminishing_share", "half_at"), () ->
				assertClose(helper, 5, lost(helper, target(helper, 10, 0), 10), "10 damage where 10 armor blocks half"));
		with(helper, Settings.VANILLA.with(Settings.toJson(2), "modes", "vanilla", "percent_per_point"), () ->
				assertClose(helper, 8, lost(helper, target(helper, 15, 0), 10), "10 damage where a point blocks 2%"));
		helper.succeed();
	}

	/** Falls, drowning and magic still ignore armor. */
	@GameTest
	public void someDamageIgnoresArmor(GameTestHelper helper) {
		with(helper, Settings.VANILLA.with(text("flat_percent"), "mode"), () -> {
			LivingEntity target = target(helper, 20, 20);
			assertClose(helper, 10, lost(helper, target, helper.getLevel().damageSources().magic(), 10), "magic");
			assertClose(helper, 10, lost(helper, target, helper.getLevel().damageSources().fall(), 10), "fall");
		});
		helper.succeed();
	}

	@GameTest
	public void toughness(GameTestHelper helper) {
		Settings share = Settings.VANILLA.with(text("diminishing_share"), "mode");
		// 0.1 off for each point, but at most half the hit. Then armor blocks half.
		with(helper, share.with(text("flat"), "toughness", "effect"), () -> {
			assertClose(helper, 4.4, lost(helper, target(helper, 20, 12), 10), "flat toughness, big hit");
			assertClose(helper, 0.5, lost(helper, target(helper, 20, 12), 2), "flat toughness, small hit");
		});
		with(helper, share, () -> assertClose(helper, 5, lost(helper, target(helper, 20, 12), 10), "toughness that does nothing"));
		// 8 toughness makes a hit seem half as big.
		with(helper, Settings.VANILLA.with(text("hit_size_share"), "mode"), () ->
				assertClose(helper, 10 - 10 * 20 / 30.0, lost(helper, target(helper, 20, 8), 10), "toughness with hit size"));
		// Vanilla without toughness.
		with(helper, Settings.VANILLA.with(text("none"), "toughness", "effect"), () ->
				assertClose(helper, 16, lost(helper, target(helper, 15, 20), 20), "toughness that is off"));
		helper.succeed();
	}

	@GameTest
	public void toughnessReducesKnockbackAndStaggers(GameTestHelper helper) {
		double normal = knockback(helper, 0, 0);
		helper.assertTrue(normal > 0.1, "a hit without knockback");
		assertClose(helper, normal, knockback(helper, 0, 12), "knockback in the base game");
		LivingEntity target = target(helper, 0, 12);
		target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
		assertClose(helper, 100, target.getEffect(MobEffects.SLOWNESS).getDuration(), "stagger in the base game");
		with(helper, Settings.VANILLA.with(text("knockback"), "toughness", "effect"), () -> {
			assertClose(helper, normal, knockback(helper, 0, 0), "knockback without toughness");
			// 12 toughness takes 60% off.
			assertClose(helper, normal * 0.4, knockback(helper, 0, 12), "knockback with toughness");
			// And 40% knockback resistance, such as from full netherite, 40% of what is left.
			assertClose(helper, normal * 0.4 * 0.6, knockback(helper, 0.4, 12), "knockback with toughness and resistance");
			// At most 80%.
			assertClose(helper, normal * 0.2, knockback(helper, 0, 100), "knockback with a lot of toughness");
			LivingEntity tough = target(helper, 0, 12);
			tough.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
			tough.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
			assertClose(helper, 40, tough.getEffect(MobEffects.SLOWNESS).getDuration(), "stagger with toughness");
			assertClose(helper, 100, tough.getEffect(MobEffects.WEAKNESS).getDuration(), "an effect that isn't a stagger");
			assertClose(helper, 0.4, Toughness.staggerMultiplier(tough), "stagger multiplier");
		});
		helper.succeed();
	}

	private static double knockback(GameTestHelper helper, double resistance, double toughness) {
		LivingEntity target = target(helper, 0, toughness);
		target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resistance);
		Mob attacker = spawn(helper, "zombie");
		attacker.setPos(target.position().add(2, 0, 0));
		lost(helper, target, helper.getLevel().damageSources().mobAttack(attacker), 1);
		return target.getDeltaMovement().horizontalDistance();
	}

	@GameTest
	public void piecesChangeWhileWorn(GameTestHelper helper) {
		LivingEntity iron = wearing(helper, "iron");
		LivingEntity netherite = wearing(helper, "netherite");
		helper.runAfterDelay(3, () -> {
			assertClose(helper, 15, iron.getAttributeValue(Attributes.ARMOR), "iron");
			with(helper, Settings.VANILLA.with(text("diminishing_share"), "mode"), () -> {
				assertClose(helper, 16, iron.getAttributeValue(Attributes.ARMOR), "iron with a diminishing share");
				assertClose(helper, 40, netherite.getAttributeValue(Attributes.ARMOR), "netherite with a diminishing share");
				assertClose(helper, 12, netherite.getAttributeValue(Attributes.ARMOR_TOUGHNESS), "toughness that isn't set");
				assertClose(helper, 0.4, netherite.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "knockback resistance");
			});
			with(helper, Settings.VANILLA.with(JsonParser.parseString("{ \"toughness\": 2.5 }"),
					"modes", "vanilla", "pieces", "minecraft:iron_*"), () -> {
				assertClose(helper, 10, iron.getAttributeValue(Attributes.ARMOR_TOUGHNESS), "toughness that iron didn't have");
				assertClose(helper, 15, iron.getAttributeValue(Attributes.ARMOR), "iron's armor, which isn't set");
			});
			assertClose(helper, 15, iron.getAttributeValue(Attributes.ARMOR), "iron after changing back");
			assertClose(helper, 0, iron.getAttributeValue(Attributes.ARMOR_TOUGHNESS), "iron's toughness after changing back");
			assertClose(helper, 20, netherite.getAttributeValue(Attributes.ARMOR), "netherite after changing back");
			helper.succeed();
		});
	}

	/** The totals that were chosen for {@link Mode#DIMINISHING_SHARE}. */
	@GameTest
	public void startingPointsOfSets(GameTestHelper helper) {
		Settings settings = Settings.VANILLA.with(text("diminishing_share"), "mode");
		assertSet(helper, settings, "leather", 6);
		assertSet(helper, settings, "copper", 9);
		assertSet(helper, settings, "golden", 10);
		assertSet(helper, settings, "chainmail", 12);
		assertSet(helper, settings, "iron", 16);
		assertSet(helper, settings, "diamond", 30);
		assertSet(helper, settings, "netherite", 40);
		helper.succeed();
	}

	private static void assertSet(GameTestHelper helper, Settings settings, String material, double expected) {
		double armor = 0;
		for (EquipmentSlot slot : SLOTS) {
			armor += settings.piece(item(material, slot)).armor();
		}
		assertClose(helper, expected, armor, material);
	}

	@GameTest
	public void resistances(GameTestHelper helper) {
		LivingEntity netherite = wearing(helper, "netherite");
		LivingEntity golden = wearing(helper, "golden");
		helper.runAfterDelay(3, () -> {
			Settings on = Settings.VANILLA.with(new JsonPrimitive(true), "resistances", "enabled");
			DamageSource arcane = helper.getLevel().damageSources().magic();
			DamageSource frost = DamageKind.FROST.source(helper.getLevel());
			with(helper, on, () -> {
				assertClose(helper, 40, netherite.getAttributeValue(Resistances.attribute(DamageKind.FIRE)), "netherite and fire");
				assertClose(helper, -20, netherite.getAttributeValue(Resistances.attribute(DamageKind.FROST)), "netherite and frost");
				assertClose(helper, -20, golden.getAttributeValue(Resistances.attribute(DamageKind.PHYSICAL)), "gold and physical");
				assertClose(helper, 6, lost(helper, golden, arcane, 10), "gold and arcane damage");
				assertClose(helper, 12, lost(helper, netherite, frost, 10), "netherite and frost damage");
			});
			assertClose(helper, 0, netherite.getAttributeValue(Resistances.attribute(DamageKind.FIRE)), "netherite, turned off");
			assertClose(helper, 10, lost(helper, golden, arcane, 10), "gold, turned off");
			helper.succeed();
		});
	}

	/** Items from commands and maps have stats of their own on purpose. */
	@GameTest
	public void customItemsKeepTheirStats(GameTestHelper helper) {
		with(helper, Settings.VANILLA.with(text("diminishing_share"), "mode"), () -> {
			ItemStack stack = new ItemStack(Items.IRON_CHESTPLATE);
			List<Double> armor = armorOf(stack);
			helper.assertTrue(armor.equals(List.of(6.0)), "an iron chestplate has " + armor);
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemStack(Items.DIAMOND_CHESTPLATE).get(DataComponents.ATTRIBUTE_MODIFIERS));
			armor = armorOf(stack);
			helper.assertTrue(armor.equals(List.of(8.0)), "a custom chestplate has " + armor);
			helper.assertTrue(armorOf(new ItemStack(Items.IRON_SWORD)).isEmpty(), "a sword has armor");
		});
		helper.succeed();
	}

	private static List<Double> armorOf(ItemStack stack) {
		List<Double> found = new ArrayList<>();
		stack.forEachModifier(EquipmentSlot.CHEST, (attribute, modifier) -> {
			if (attribute.equals(Attributes.ARMOR)) {
				found.add(modifier.amount());
			}
		});
		return found;
	}

	/** Each level of Breach on a mace makes armor block 15% less of the hit, whatever the formula. */
	@GameTest
	public void breach(GameTestHelper helper) {
		Mob attacker = spawn(helper, "zombie");
		ItemStack mace = new ItemStack(Items.MACE);
		mace.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BREACH), 2);
		attacker.setItemSlot(EquipmentSlot.MAINHAND, mace);
		with(helper, Settings.VANILLA.with(text("diminishing_share"), "mode"), () -> assertClose(helper, 8,
				lost(helper, target(helper, 20, 0), helper.getLevel().damageSources().mobAttack(attacker), 10), "Breach II"));
		helper.succeed();
	}

	@GameTest
	public void commands(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		Path preset = FabricLoader.getInstance().getConfigDir().resolve("scryhatarmor/presets/gametest.json");
		try {
			run(helper, "armor mode flat_percent");
			run(helper, "armor toughness knockback");
			run(helper, "armor resistances on");
			run(helper, "armor set flat_percent.percent_per_point 3");
			run(helper, "armor set toughness.knockback.max_percent 70.5");
			run(helper, "armor piece minecraft:iron_helmet armor 7.5");
			run(helper, "armor piece minecraft:iron_helmet toughness 1");
			run(helper, "armor piece iron_helmet resistance fire -30");
			assertChanged(helper);
			run(helper, "armor save gametest");
			helper.assertTrue(!SettingsStore.get().hasChangedSincePreset(), "changed right after saving");

			// Nothing of this makes sense, so nothing changes.
			for (String wrong : List.of("armor set flat_percent.percent_per_point 101", "armor set nonsense 1",
					"armor piece minecraft:stick armor 1", "armor piece minecraft:iron_helmet resistance fire 101",
					"armor preset no_such_preset", "armor preset ../x", "armor save vanilla", "armor save Wrong")) {
				run(helper, wrong);
			}
			assertChanged(helper);
			helper.assertTrue(SettingsStore.get().preset().equals("gametest"), "preset is " + SettingsStore.get().preset());

			run(helper, "armor preset vanilla");
			helper.assertTrue(Armor.settings().toJson().equals(Settings.VANILLA.toJson()), "vanilla isn't the base game");
			run(helper, "armor preset gametest");
			assertChanged(helper);
			// What a server does when it starts or reloads.
			SettingsStore.reload();
			assertChanged(helper);
			run(helper, "armor piece minecraft:iron_helmet reset");
			helper.assertTrue(Armor.settings().piece(Items.IRON_HELMET).armor() == null, "not reset");
			helper.assertTrue(SettingsStore.get().hasChangedSincePreset(), "not changed after a reset");

			// A mistake in the file keeps what was there, and a command then keeps a copy of the file.
			Path file = server.getWorldPath(LevelResource.ROOT).resolve("scryhatarmor.json");
			Files.writeString(file, "{ oops");
			SettingsStore.reload();
			helper.assertTrue(Armor.settings().mode() == Mode.FLAT_PERCENT, "a broken file changed the mode");
			run(helper, "armor mode flat_amount");
			Path copy = file.resolveSibling("scryhatarmor.json.broken");
			helper.assertTrue(Files.readString(copy).equals("{ oops"), "no copy of the broken file");
			Files.delete(copy);
			SettingsStore.reload();
			helper.assertTrue(Armor.settings().mode() == Mode.FLAT_AMOUNT, "the new file isn't right");
		} catch (IOException e) {
			throw new IllegalStateException(e);
		} finally {
			run(helper, "armor preset vanilla");
			try {
				Files.deleteIfExists(preset);
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		}
		helper.succeed();
	}

	private static void assertChanged(GameTestHelper helper) {
		Settings settings = Armor.settings();
		helper.assertTrue(settings.mode() == Mode.FLAT_PERCENT, "mode");
		helper.assertTrue(settings.toughnessEffect() == ToughnessEffect.KNOCKBACK, "toughness");
		assertClose(helper, 3, settings.number(Mode.FLAT_PERCENT, "percent_per_point"), "percent_per_point");
		assertClose(helper, 70.5, settings.number(ToughnessEffect.KNOCKBACK, "max_percent"), "max_percent");
		Settings.Piece piece = settings.piece(Items.IRON_HELMET);
		assertClose(helper, 7.5, piece.armor(), "armor of the piece");
		assertClose(helper, 1, piece.toughness(), "toughness of the piece");
		assertClose(helper, -30, piece.resistances().get("fire"), "resistance of the piece");
		assertClose(helper, 5, piece.resistances().get("physical"), "resistance from the group");
	}

	@GameTest
	public void files(GameTestHelper helper) {
		String text = Settings.toText(Settings.VANILLA.toJson());
		Settings same = Settings.parse("// A comment\n" + text, problem -> helper.fail(problem));
		helper.assertTrue(same.toJson().equals(Settings.VANILLA.toJson()), "reading and writing changes something");
		helper.assertTrue(text.contains("\t\"minecraft:leather_*\": { \"frost\": 10, \"fire\": -5 }"), "not on one line: " + text);

		List<String> problems = new ArrayList<>();
		Settings settings = Settings.parse("""
				{
					"mode": "nonsense", "typo": 1,
					"toughness": { "effect": 5, "flat": { "damage_per_point": "x" } },
					"modes": { "vanilla": { "percent_per_point": 500, "pieces": {
						"#minecraft:head_armor": { "armor": 1, "toughness": 1 },
						"*_helmet": { "armor": 2 },
						"minecraft:iron_helmet": { "armor": 3, "luck": 1 },
						"othermod:ruby_helmet": { "armor": 9 }
					} } }
				}""", problems::add);
		helper.assertTrue(problems.size() == 6, "problems: " + problems);
		helper.assertTrue(settings.mode() == Mode.VANILLA && settings.toughnessEffect() == ToughnessEffect.VANILLA, "wrong defaults");
		assertClose(helper, 100, settings.number(Mode.VANILLA, "percent_per_point"), "limited number");
		assertClose(helper, 3, settings.piece(Items.IRON_HELMET).armor(), "the item's own entry");
		assertClose(helper, 1, settings.piece(Items.IRON_HELMET).toughness(), "the tag's entry");
		assertClose(helper, 2, settings.piece(Items.GOLDEN_HELMET).armor(), "the later group");
		helper.assertTrue(settings.piece(Items.IRON_BOOTS) == Settings.Piece.UNCHANGED, "boots changed");
		helper.assertTrue(settings.toJson().toString().contains("othermod:ruby_helmet"), "forgot an item of a missing mod");
		helper.succeed();
	}

	/** Runs something with other settings, and changes them back. */
	private static void with(GameTestHelper helper, Settings settings, Runnable test) {
		MinecraftServer server = helper.getLevel().getServer();
		Settings before = Armor.settings();
		ArmorPieces.change(server, settings);
		try {
			test.run();
		} finally {
			ArmorPieces.change(server, before);
		}
	}

	private static JsonPrimitive text(String text) {
		return new JsonPrimitive(text);
	}

	private static void run(GameTestHelper helper, String command) {
		MinecraftServer server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	/** A mob with a lot of health, and base values instead of armor items. */
	private static LivingEntity target(GameTestHelper helper, double armor, double toughness) {
		LivingEntity target = spawn(helper, "pig");
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		target.setHealth(1000);
		target.getAttribute(Attributes.ARMOR).setBaseValue(armor);
		target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(toughness);
		return target;
	}

	private static LivingEntity wearing(GameTestHelper helper, String material) {
		LivingEntity target = spawn(helper, "skeleton");
		target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		target.setHealth(1000);
		for (EquipmentSlot slot : SLOTS) {
			target.setItemSlot(slot, new ItemStack(item(material, slot)));
		}
		return target;
	}

	private static Item item(String material, EquipmentSlot slot) {
		String piece = switch (slot) {
			case HEAD -> "helmet";
			case CHEST -> "chestplate";
			case LEGS -> "leggings";
			default -> "boots";
		};
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(material + "_" + piece));
	}

	private static double lost(GameTestHelper helper, LivingEntity target, float damage) {
		return lost(helper, target, helper.getLevel().damageSources().cactus(), damage);
	}

	/** The health that a hit takes. For the tests, hits just before don't matter: see the damage type tag bypasses_cooldown. */
	private static double lost(GameTestHelper helper, LivingEntity target, DamageSource source, float damage) {
		target.setHealth(target.getMaxHealth());
		target.hurtServer(helper.getLevel(), source, damage);
		return target.getMaxHealth() - target.getHealth();
	}

	private static void assertClose(GameTestHelper helper, double expected, double actual, String what) {
		helper.assertTrue(Math.abs(expected - actual) < 0.002, what + ": expected " + expected + ", got " + actual);
	}

	private static Mob spawn(GameTestHelper helper, String type) {
		Mob mob = (Mob) helper.spawnWithNoFreeWill(
				(EntityType<? extends Mob>) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(type)), 1, 1, 1);
		return mob;
	}
}
