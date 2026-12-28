package com.scryhat.armor.mixin;

import com.scryhat.armor.Armor;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The base game stops at 30 armor and 20 toughness. Its own formula has no use for more, but the others do. */
@Mixin(RangedAttribute.class)
abstract class RangedAttributeMixin {
	@Inject(method = "sanitizeValue", at = @At("HEAD"), cancellable = true)
	private void scryhatarmor$noLimit(double value, CallbackInfoReturnable<Double> cir) {
		if (value > 0 && Armor.isUnlimited((RangedAttribute) (Object) this)) {
			cir.setReturnValue(Armor.limit(value));
		}
	}
}
