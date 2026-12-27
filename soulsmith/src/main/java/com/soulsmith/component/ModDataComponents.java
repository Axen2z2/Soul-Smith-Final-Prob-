package com.soulsmith.component;

import com.soulsmith.SoulsmithMod;
import com.soulsmith.spirit.SpiritType;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModDataComponents {
	/** Persistent and synced, so the Spirit travels with the physical stack. */
	public static final DataComponentType<SpiritData> SPIRIT = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, SoulsmithMod.id("spirit"),
			DataComponentType.<SpiritData>builder()
					.persistent(SpiritData.CODEC)
					.networkSynchronized(SpiritData.STREAM_CODEC)
					// Stops the held weapon re-playing its equip animation on every charge tick.
					.ignoreSwapAnimation()
					.build());

	public static final DataComponentType<SpiritType> IMPRINT = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, SoulsmithMod.id("imprint"),
			DataComponentType.<SpiritType>builder()
					.persistent(SpiritType.CODEC)
					.networkSynchronized(SpiritType.STREAM_CODEC)
					.build());

	public static void register() {
		// Loading this class performs the registration.
	}

	private ModDataComponents() {
	}
}
