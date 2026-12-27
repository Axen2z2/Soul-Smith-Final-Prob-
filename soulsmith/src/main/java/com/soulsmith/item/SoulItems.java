package com.soulsmith.item;

import com.soulsmith.component.SpiritData;
import com.soulsmith.component.SpiritStorage;
import com.soulsmith.config.SoulsmithConfig;
import com.soulsmith.spirit.SpiritAbilityHandler;
import com.soulsmith.spirit.SpiritType;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Soul items are vanilla items with a marker in custom_data. */
public final class SoulItems {
	private static final String KIND = "soulsmith_item";
	private static final String IMPRINT = "soulsmith_imprint";

	public static ItemStack shard() {
		return create(new ItemStack(Items.ECHO_SHARD), "shard", "Soul Shard");
	}

	public static ItemStack bottle() {
		return create(new ItemStack(Items.GLASS_BOTTLE), "bottle", "Soul Bottle");
	}

	public static ItemStack imprinted(SpiritType type) {
		ItemStack stack = create(bottle(), "bottle", "Soul Bottle (" + type.title() + ")");
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(IMPRINT, SpiritType.CODEC, type));
		return stack;
	}

	private static ItemStack create(ItemStack stack, String kind, String name) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(KIND, com.mojang.serialization.Codec.STRING, kind));
		stack.set(DataComponents.ITEM_NAME, Component.literal(name));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	private static String kind(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
				.read(KIND, com.mojang.serialization.Codec.STRING).orElse("");
	}

	public static SpiritType imprintOf(ItemStack stack) {
		return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
				.read(IMPRINT, SpiritType.CODEC).orElse(null);
	}

	public static boolean isBlankBottle(ItemStack stack) {
		return kind(stack).equals("bottle") && imprintOf(stack) == null;
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator()) return InteractionResult.PASS;
			if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

			ItemStack held = player.getMainHandItem();
			ItemStack weapon = player.getOffhandItem();

			switch (kind(held)) {
				case "bottle" -> {
					// Always consume the click, so a Soul Bottle is never filled with water.
					List<SpiritType> eligible = Arrays.stream(SpiritType.values()).filter(t -> t.accepts(weapon)).toList();
					if (eligible.isEmpty() || SpiritStorage.get(weapon) != null) return InteractionResult.FAIL;

					SpiritType type = imprintOf(held);

					if (type == null) {
						type = eligible.get(level.getRandom().nextInt(eligible.size()));
					} else if (!type.accepts(weapon)) {
						serverPlayer.sendOverlayMessage(Component.literal(type.title() + " cannot bind to this item"));
						return InteractionResult.FAIL;
					}

					SpiritStorage.set(weapon, SpiritData.fresh(type));
					held.consume(1, player);
					level.playSound(null, player.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
					serverPlayer.sendOverlayMessage(Component.literal(type.title() + " Spirit bound"));
					return InteractionResult.SUCCESS_SERVER;
				}
				case "shard" -> {
					SpiritData data = SpiritStorage.get(weapon);
					if (data == null) return InteractionResult.PASS;

					SpiritData updated = data.addXp(SoulsmithConfig.get().xpPerShard);
					SpiritStorage.set(weapon, updated);
					held.consume(1, player);
					serverPlayer.sendOverlayMessage(Component.literal("Spirit XP " + updated.xp() + ", Tier " + updated.tier()));
					return InteractionResult.SUCCESS_SERVER;
				}
				default -> {
					// Sneak + right-click casts. Bows and tridents keep their normal use; they cast with /spirit.
					boolean melee = held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES);
					if (!player.isShiftKeyDown() || !melee || SpiritStorage.get(held) == null) return InteractionResult.PASS;

					SpiritAbilityHandler.activate(serverPlayer);
					return InteractionResult.SUCCESS_SERVER;
				}
			}
		});
	}

	private SoulItems() {
	}
}
