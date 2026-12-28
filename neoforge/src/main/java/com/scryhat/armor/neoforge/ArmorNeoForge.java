package com.scryhat.armor.neoforge;

import com.scryhat.armor.Armor;
import com.scryhat.armor.ArmorCommand;
import com.scryhat.armor.ArmorPieces;
import com.scryhat.armor.SettingsPayload;
import com.scryhat.armor.SettingsStore;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** NeoForge entrypoint. */
@Mod(Armor.MOD_ID)
public final class ArmorNeoForge {
	public ArmorNeoForge(IEventBus modBus) {
		modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1")
				.playToClient(SettingsPayload.TYPE, SettingsPayload.CODEC, (payload, context) -> Armor.setClient(payload)));
		NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> ArmorCommand.register(event.getDispatcher()));
		NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> SettingsStore.start(event.getServer(), FMLPaths.CONFIGDIR.get(),
				PacketDistributor::sendToAllPlayers));
		NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> SettingsStore.stop());
		NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
			// For each player who joins, and without a player after a reload.
			if (event.getPlayer() == null) {
				SettingsStore.reload();
			} else {
				PacketDistributor.sendToPlayer(event.getPlayer(), SettingsStore.payload());
			}
		});
		NeoForge.EVENT_BUS.addListener(ArmorNeoForge::modifyPiece);
	}

	private static void modifyPiece(ItemAttributeModifierEvent event) {
		ItemAttributeModifiers before = event.getDefaultModifiers();
		ItemAttributeModifiers after = ArmorPieces.modify(event.getItemStack(), before);
		if (after != before) {
			event.clearModifiers();
			after.modifiers().forEach(entry -> event.addModifier(entry.attribute(), entry.modifier(), entry.slot()));
		}
	}
}
