package com.scryhat.armor;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * For mods with staggers or stuns: how toughness helps against them, when the settings say that it does
 * ({@link ToughnessEffect#KNOCKBACK}).
 *
 * <p>If the stagger is a mob effect, put it in the tag {@link #STAGGERS}, and toughness shortens it. No code needed. For
 * anything else, multiply its length or strength by {@link #staggerMultiplier}.
 */
public final class Toughness {
	/** The mob effect tag {@code scryhatarmor:staggers}: effects that toughness shortens. Empty by default. */
	public static final TagKey<MobEffect> STAGGERS =
			TagKey.create(Registries.MOB_EFFECT, Identifier.fromNamespaceAndPath(Armor.MOD_ID, "staggers"));

	private Toughness() {
	}

	/** What the length or strength of a stagger or stun is multiplied by: 1 is all of it, and 0 none. */
	public static float staggerMultiplier(LivingEntity entity) {
		return (float) (1 - reduction(entity));
	}

	/** The share of knockback and staggers that toughness takes off, from 0 to 1. */
	private static double reduction(LivingEntity entity) {
		Settings settings = Armor.settings();
		if (settings.toughnessEffect() != ToughnessEffect.KNOCKBACK) {
			return 0;
		}
		double percent = entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS)
				* settings.number(ToughnessEffect.KNOCKBACK, "percent_per_point");
		return Math.min(percent, settings.number(ToughnessEffect.KNOCKBACK, "max_percent")) / 100;
	}

	/** For the mixin: knockback resistance, and what toughness takes off the rest. So the two never add up to all of it. */
	public static double knockbackResistance(LivingEntity entity, double resistance) {
		return 1 - (1 - resistance) * (1 - reduction(entity));
	}

	/** For the mixin: an effect that is being given to an entity. */
	public static MobEffectInstance shorten(LivingEntity entity, MobEffectInstance effect) {
		if (entity.level().isClientSide() || effect.isInfiniteDuration() || !effect.getEffect().is(STAGGERS)) {
			return effect;
		}
		float multiplier = staggerMultiplier(entity);
		return multiplier == 1 ? effect : effect.withScaledDuration(multiplier);
	}
}
