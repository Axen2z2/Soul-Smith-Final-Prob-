package com.soulsmith.item;

import com.soulsmith.component.ModDataComponents;
import com.soulsmith.component.SpiritData;
import com.soulsmith.config.SoulsmithConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Main hand: shard. Offhand: bound weapon. Right-click to feed it XP. */
public class SoulShardItem extends Item {
	public SoulShardItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

		ItemStack weapon = player.getOffhandItem();
		SpiritData data = weapon.get(ModDataComponents.SPIRIT);

		if (data == null) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;

		SpiritData updated = data.addXp(SoulsmithConfig.get().xpPerShard);
		weapon.set(ModDataComponents.SPIRIT, updated);
		player.getItemInHand(hand).consume(1, player);
		serverPlayer.sendOverlayMessage(Component.translatable("message.soulsmith.xp", updated.xp(), updated.tier()));
		return InteractionResult.SUCCESS_SERVER;
	}
}
