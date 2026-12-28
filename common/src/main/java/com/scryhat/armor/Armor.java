package com.scryhat.armor;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/** Which {@link Settings} apply, and armor by them. */
public final class Armor {
	public static final String MOD_ID = "scryhatarmor";
	/** Instead of the base game's 30 armor and 20 toughness. */
	private static final double HIGHEST = 100_000;

	private static volatile @Nullable Settings server;
	private static volatile @Nullable Settings client;

	private Armor() {
	}

	/**
	 * The settings of the world. The base game's while there is none, and on a server without this mod.
	 */
	public static Settings settings() {
		// In single-player both run in the same game. The server's are never behind.
		Settings current = server;
		if (current == null) {
			current = client;
		}
		return current == null ? Settings.VANILLA : current;
	}

	static void setServer(@Nullable Settings settings) {
		server = settings;
	}

	/** For the entrypoints: what the server sent, or null after leaving it. */
	public static void setClient(@Nullable SettingsPayload payload) {
		client = payload == null ? null : payload.settings();
	}

	/** For the mixin: whether an attribute may go beyond the base game's limit. */
	public static boolean isUnlimited(Attribute attribute) {
		return !settings().isVanillaFormula()
				&& (attribute == Attributes.ARMOR.value() || attribute == Attributes.ARMOR_TOUGHNESS.value());
	}

	/** For the mixin. */
	public static double limit(double value) {
		return Math.min(value, HIGHEST);
	}

	/** For the mixin: what armor lets through. Only for damage that armor protects against. */
	public static float damageAfterArmor(LivingEntity victim, float damage, DamageSource source, float armor, float toughness) {
		Settings settings = settings();
		// The base game rounds armor down. Settings can have half points and less.
		double exact = victim.getAttributeValue(Attributes.ARMOR);
		double points = Mth.floor(exact) == armor ? exact : armor;
		double left = ArmorFormula.afterToughness(settings, damage, toughness);
		float share = (float) ArmorFormula.blockedShare(settings, left, points, toughness);
		// Breach, on maces.
		ItemStack weapon = source.getWeaponItem();
		if (weapon != null && victim.level() instanceof ServerLevel level) {
			share = Math.clamp(EnchantmentHelper.modifyArmorEffectiveness(level, weapon, victim, source, share), 0, 1);
		}
		return (float) (left * (1 - share));
	}
}
