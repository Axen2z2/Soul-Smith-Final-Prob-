package com.soulsmith.network;

import com.soulsmith.SoulsmithMod;
import com.soulsmith.spirit.SpiritAbilityHandler;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class SoulsmithNetworking {
	/** Empty on purpose: the server decides what is held, ready and affordable. */
	public record Activate() implements CustomPacketPayload {
		public static final Activate INSTANCE = new Activate();
		public static final CustomPacketPayload.Type<Activate> TYPE =
				new CustomPacketPayload.Type<>(SoulsmithMod.id("activate"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Activate> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public CustomPacketPayload.Type<Activate> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(Activate.TYPE, Activate.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Activate.TYPE,
				(payload, context) -> SpiritAbilityHandler.activate(context.player()));
	}

	private SoulsmithNetworking() {
	}
}
