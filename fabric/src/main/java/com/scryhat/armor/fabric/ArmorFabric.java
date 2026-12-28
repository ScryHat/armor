package com.scryhat.armor.fabric;

import com.scryhat.armor.ArmorCommand;
import com.scryhat.armor.SettingsPayload;
import com.scryhat.armor.SettingsStore;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/** Fabric entrypoint. */
public final class ArmorFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> ArmorCommand.register(dispatcher));
		ServerLifecycleEvents.SERVER_STARTED.register(server -> SettingsStore.start(server, FabricLoader.getInstance().getConfigDir(),
				payload -> server.getPlayerList().getPlayers().forEach(player -> send(player, payload))));
		ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> SettingsStore.reload());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SettingsStore.stop());
		ServerPlayConnectionEvents.JOIN.register((listener, sender, server) -> send(listener.player, SettingsStore.payload()));
	}

	private static void send(ServerPlayer player, SettingsPayload payload) {
		if (ServerPlayNetworking.canSend(player, SettingsPayload.TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
