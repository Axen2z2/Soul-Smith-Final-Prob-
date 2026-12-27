package com.soulsmith.item;

import com.soulsmith.component.ModDataComponents;
import com.soulsmith.component.SpiritData;
import com.soulsmith.spirit.SpiritType;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Main hand: bottle. Offhand: unbound weapon. Right-click to bind. */
public class SoulBottleItem extends Item {
	public SoulBottleItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

		ItemStack bottle = player.getItemInHand(hand);
		ItemStack weapon = player.getOffhandItem();
		List<SpiritType> eligible = Arrays.stream(SpiritType.values()).filter(type -> type.accepts(weapon)).toList();

		if (eligible.isEmpty() || weapon.has(ModDataComponents.SPIRIT)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;

		SpiritType type = bottle.get(ModDataComponents.IMPRINT);

		if (type == null) {
			type = eligible.get(level.getRandom().nextInt(eligible.size()));
		} else if (!type.accepts(weapon)) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.soulsmith.wrong_weapon", type.displayName()));
			return InteractionResult.FAIL;
		}

		weapon.set(ModDataComponents.SPIRIT, SpiritData.fresh(type));
		bottle.consume(1, player);
		level.playSound(null, player.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
		serverPlayer.sendOverlayMessage(Component.translatable("message.soulsmith.bound", type.displayName()));
		return InteractionResult.SUCCESS_SERVER;
	}
}
