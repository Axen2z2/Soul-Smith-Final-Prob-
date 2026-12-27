package com.soulsmith.component;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

/** Keeps Spirit state in vanilla components, so clients need no mod. */
public final class SpiritStorage {
	private static final String KEY = "soulsmith_spirit";

	public static SpiritData get(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
				.read(KEY, SpiritData.CODEC).orElse(null);
	}

	/** Also rewrites the item's lore, which replaces any lore the weapon already had. */
	public static void set(ItemStack stack, SpiritData data) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(KEY, SpiritData.CODEC, data));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal(data.type().title() + " Spirit, Tier " + data.tier())
						.withStyle(ChatFormatting.LIGHT_PURPLE),
				Component.literal("XP " + data.xp() + ", Charge " + data.charge() + "/100")
						.withStyle(ChatFormatting.GRAY))));
	}

	private SpiritStorage() {
	}
}
