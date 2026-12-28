package com.scryhat.armor;

import com.scryhat.damagetypes.DamageKind;
import com.scryhat.damagetypes.Poison;
import com.scryhat.damagetypes.Resistances;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemAttributeModifiers.Entry;
import net.minecraft.world.item.equipment.Equippable;
import org.jspecify.annotations.Nullable;

/** Gives armor pieces the stats that the {@link Settings} have for them, as if the items had them. */
public final class ArmorPieces {
	private ArmorPieces() {
	}

	/** For the loaders' hooks: the attribute modifiers of an item, with those of the settings. */
	public static ItemAttributeModifiers modify(ItemStack stack, ItemAttributeModifiers modifiers) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable == null || !equippable.slot().isArmor()) {
			return modifiers;
		}
		Settings.Piece piece = Armor.settings().piece(stack.getItem());
		if (piece == Settings.Piece.UNCHANGED) {
			return modifiers;
		}
		List<Entry> entries = new ArrayList<>(modifiers.modifiers());
		// An item with stats of its own, such as from a command or a loot table, keeps them.
		if (!stack.hasNonDefault(DataComponents.ATTRIBUTE_MODIFIERS)) {
			set(entries, equippable.slot(), Attributes.ARMOR, piece.armor());
			set(entries, equippable.slot(), Attributes.ARMOR_TOUGHNESS, piece.toughness());
		}
		piece.resistances().forEach((type, percent) -> {
			if (percent != 0) {
				Identifier id = Identifier.fromNamespaceAndPath(Armor.MOD_ID, "armor." + equippable.slot().getName());
				entries.add(entry(resistance(type), id, percent, equippable.slot()));
			}
		});
		return new ItemAttributeModifiers(entries);
	}

	private static void set(List<Entry> entries, EquipmentSlot slot, Holder<Attribute> attribute,
			@Nullable Double value) {
		if (value == null) {
			return;
		}
		int at = entries.size();
		// The same id as the item's, so that it is replaced on whoever is wearing it.
		Identifier id = Identifier.withDefaultNamespace("armor." + slot.getName());
		for (int i = entries.size() - 1; i >= 0; i--) {
			Entry entry = entries.get(i);
			if (entry.attribute().equals(attribute) && entry.modifier().operation() == Operation.ADD_VALUE) {
				id = entry.modifier().id();
				entries.remove(i);
				at = i;
			}
		}
		if (value != 0) {
			entries.add(at, entry(attribute, id, value, slot));
		}
	}

	private static Entry entry(Holder<Attribute> attribute, Identifier id, double value, EquipmentSlot slot) {
		return new Entry(attribute, new AttributeModifier(id, value, Operation.ADD_VALUE), EquipmentSlotGroup.bySlot(slot));
	}

	private static Holder<Attribute> resistance(String type) {
		return switch (type) {
			case Settings.POISON_DURATION -> Poison.durationResistance();
			case Settings.POISON_SPEED -> Poison.speedResistance();
			default -> {
				for (DamageKind kind : DamageKind.values()) {
					if (kind.id().equals(type)) {
						yield Resistances.attribute(kind);
					}
				}
				throw new IllegalArgumentException(type);
			}
		};
	}

	/** Changes the settings, for armor that is being worn too. */
	static void change(MinecraftServer server, Settings settings) {
		List<LivingEntity> wearers = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof LivingEntity living) {
					wearers.add(living);
				}
			}
		}
		wearers.forEach(entity -> forEachModifier(entity, (instance, modifier) -> instance.removeModifier(modifier.id())));
		Armor.setServer(settings);
		wearers.forEach(entity -> forEachModifier(entity, AttributeInstance::addOrUpdateTransientModifier));
	}

	private static void forEachModifier(LivingEntity entity,
			BiConsumer<AttributeInstance, AttributeModifier> action) {
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			ItemStack stack = slot.isArmor() ? entity.getItemBySlot(slot) : ItemStack.EMPTY;
			if (stack.isEmpty() || stack.isBroken()) {
				continue;
			}
			stack.forEachModifier(slot, (attribute, modifier) -> {
				AttributeInstance instance = entity.getAttributes().getInstance(attribute);
				if (instance != null) {
					action.accept(instance, modifier);
				}
			});
		}
	}
}
