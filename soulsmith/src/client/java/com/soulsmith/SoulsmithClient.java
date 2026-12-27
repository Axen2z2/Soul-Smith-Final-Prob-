package com.soulsmith;

import com.mojang.blaze3d.platform.InputConstants;
import com.soulsmith.component.ModDataComponents;
import com.soulsmith.component.SpiritData;
import com.soulsmith.network.SoulsmithNetworking;
import com.soulsmith.spirit.SpiritType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

public class SoulsmithClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping activate = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.soulsmith.activate", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, KeyMapping.Category.MISC));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (activate.consumeClick()) {
				if (client.player != null && ClientPlayNetworking.canSend(SoulsmithNetworking.Activate.TYPE)) {
					ClientPlayNetworking.send(SoulsmithNetworking.Activate.INSTANCE);
				}
			}
		});

		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			SpiritData data = stack.get(ModDataComponents.SPIRIT);

			if (data != null) {
				lines.add(Component.translatable("tooltip.soulsmith.spirit", data.type().displayName(), data.tier())
						.withStyle(ChatFormatting.LIGHT_PURPLE));
				lines.add(Component.translatable("tooltip.soulsmith.stats", data.xp(), data.charge())
						.withStyle(ChatFormatting.GRAY));
			}

			SpiritType imprint = stack.get(ModDataComponents.IMPRINT);

			if (imprint != null) {
				lines.add(Component.translatable("tooltip.soulsmith.imprint", imprint.displayName())
						.withStyle(ChatFormatting.AQUA));
			}
		});
	}
}
