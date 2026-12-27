package com.soulsmith.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.soulsmith.component.SpiritStorage;
import com.soulsmith.item.SoulItems;
import com.soulsmith.component.SpiritData;
import com.soulsmith.config.SoulsmithConfig;
import com.soulsmith.spirit.SpiritAbilityHandler;
import com.soulsmith.spirit.SpiritType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

public final class SoulsmithCommands {
	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> bind = Commands.literal("bind");

			for (SpiritType type : SpiritType.values()) {
				bind.then(Commands.literal(type.getSerializedName()).executes(context -> bind(context, type)));
			}

			// No permission requirement: every player can cast with this.
			dispatcher.register(Commands.literal("spirit").executes(context -> {
				SpiritAbilityHandler.activate(context.getSource().getPlayerOrException());
				return 1;
			}));

			dispatcher.register(Commands.literal("soulsmith")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(bind)
					.then(Commands.literal("give")
							.then(Commands.literal("shard").executes(context -> give(context, SoulItems.shard())))
							.then(Commands.literal("bottle").executes(context -> give(context, SoulItems.bottle()))))
					.then(Commands.literal("addxp")
							.then(Commands.argument("amount", IntegerArgumentType.integer(1))
									.executes(SoulsmithCommands::addXp)))
					.then(Commands.literal("reload").executes(SoulsmithCommands::reload)));
		});
	}

	private static int give(CommandContext<CommandSourceStack> context, ItemStack stack) throws CommandSyntaxException {
		context.getSource().getPlayerOrException().getInventory()
				.placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
		return 1;
	}

	private static int bind(CommandContext<CommandSourceStack> context, SpiritType type) throws CommandSyntaxException {
		ItemStack stack = context.getSource().getPlayerOrException().getMainHandItem();

		if (!type.accepts(stack)) {
			context.getSource().sendFailure(Component.literal(type.title() + " cannot bind to this item"));
			return 0;
		}

		if (SpiritStorage.get(stack) != null) {
			context.getSource().sendFailure(Component.literal("This weapon already has a Spirit"));
			return 0;
		}

		SpiritStorage.set(stack, SpiritData.fresh(type));
		context.getSource().sendSuccess(() -> Component.literal(type.title() + " Spirit bound"), true);
		return 1;
	}

	private static int addXp(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ItemStack stack = context.getSource().getPlayerOrException().getMainHandItem();
		SpiritData data = SpiritStorage.get(stack);

		if (data == null) {
			context.getSource().sendFailure(Component.literal("This item has no Spirit"));
			return 0;
		}

		SpiritData updated = data.addXp(IntegerArgumentType.getInteger(context, "amount"));
		SpiritStorage.set(stack, updated);
		context.getSource().sendSuccess(
				() -> Component.literal("Spirit XP " + updated.xp() + ", Tier " + updated.tier()), true);
		return 1;
	}

	private static int reload(CommandContext<CommandSourceStack> context) {
		if (!SoulsmithConfig.load()) {
			context.getSource().sendFailure(Component.literal("Config is invalid, keeping previous settings"));
			return 0;
		}

		context.getSource().sendSuccess(() -> Component.literal("Soulsmith config reloaded"), true);
		return 1;
	}

	private SoulsmithCommands() {
	}
}
