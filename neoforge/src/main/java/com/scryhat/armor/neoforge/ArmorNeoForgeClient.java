package com.scryhat.armor.neoforge;

import com.scryhat.armor.Armor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge's client entrypoint. */
@Mod(value = Armor.MOD_ID, dist = Dist.CLIENT)
public final class ArmorNeoForgeClient {
	public ArmorNeoForgeClient() {
		NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> Armor.setClient(null));
	}
}
