package com.scryhat.armor.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.scryhat.armor.ArmorPieces;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gives armor its stats from the settings, when it is worn and in its tooltip. NeoForge has an event for it. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@ModifyExpressionValue(method = "forEachModifier*", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object scryhatarmor$pieces(Object modifiers) {
		return ArmorPieces.modify((ItemStack) (Object) this, (ItemAttributeModifiers) modifiers);
	}
}
