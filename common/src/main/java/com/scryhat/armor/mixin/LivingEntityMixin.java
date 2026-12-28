package com.scryhat.armor.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.scryhat.armor.Armor;
import com.scryhat.armor.Toughness;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Where armor blocks damage, and toughness reduces knockback and staggers. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@WrapOperation(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
	private float scryhatarmor$absorb(LivingEntity victim, float damage, DamageSource source, float armor, float toughness,
			Operation<Float> vanilla) {
		return Armor.settings().isVanillaFormula() ? vanilla.call(victim, damage, source, armor, toughness)
				: Armor.damageAfterArmor(victim, damage, source, armor, toughness);
	}

	// From 26.2 there are two methods with this name, and one calls the other.
	@ModifyExpressionValue(method = "knockback*", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double scryhatarmor$knockback(double resistance) {
		return Toughness.knockbackResistance((LivingEntity) (Object) this, resistance);
	}

	@ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"), argsOnly = true)
	private MobEffectInstance scryhatarmor$stagger(MobEffectInstance effect) {
		return Toughness.shorten((LivingEntity) (Object) this, effect);
	}
}
