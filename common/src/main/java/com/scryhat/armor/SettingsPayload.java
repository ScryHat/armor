package com.scryhat.armor;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Tells clients the settings, so that armor shows its real stats in tooltips. */
public record SettingsPayload(String json) implements CustomPacketPayload {
	public static final Type<SettingsPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Armor.MOD_ID, "settings"));
	/** The game allows a megabyte. */
	static final int MAX_LENGTH = 250_000;
	public static final StreamCodec<RegistryFriendlyByteBuf, SettingsPayload> CODEC =
			ByteBufCodecs.stringUtf8(MAX_LENGTH).<SettingsPayload>map(SettingsPayload::new, SettingsPayload::json).cast();

	Settings settings() {
		return Settings.parse(json, problem -> { });
	}

	@Override
	public Type<SettingsPayload> type() {
		return TYPE;
	}
}
