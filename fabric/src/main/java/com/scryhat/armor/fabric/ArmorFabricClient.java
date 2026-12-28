package com.scryhat.armor.fabric;

import com.scryhat.armor.Armor;
import com.scryhat.armor.SettingsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Fabric's client entrypoint. */
public final class ArmorFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> Armor.setClient(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> Armor.setClient(null));
	}
}
