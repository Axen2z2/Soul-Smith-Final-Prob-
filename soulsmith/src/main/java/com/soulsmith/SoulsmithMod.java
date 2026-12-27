package com.soulsmith;

import com.soulsmith.command.SoulsmithCommands;
import com.soulsmith.config.SoulsmithConfig;
import com.soulsmith.item.SoulItems;
import com.soulsmith.spirit.SpiritAbilityHandler;
import com.soulsmith.spirit.SpiritProgression;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SoulsmithMod implements ModInitializer {
	public static final String MOD_ID = "soulsmith";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		SoulsmithConfig.load();
		SoulItems.register();
		SpiritProgression.register();
		SpiritAbilityHandler.register();
		SoulsmithCommands.register();
	}
}
