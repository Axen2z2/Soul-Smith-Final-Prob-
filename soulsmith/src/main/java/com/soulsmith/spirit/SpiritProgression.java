package com.soulsmith.spirit;

import com.soulsmith.component.SpiritStorage;
import com.soulsmith.component.SpiritData;
import com.soulsmith.config.SoulsmithConfig;
import com.soulsmith.item.SoulItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** XP, charge and imprints. Nothing here (or anywhere else) lowers XP or tier. */
public final class SpiritProgression {
	private static final int HIT_INTERVAL_TICKS = 10;
	private static final Map<UUID, Integer> LAST_HIT = new HashMap<>();
	/** Victim's Spirit, captured before death drops empty their hands. */
	private static final Map<UUID, SpiritType> DYING = new HashMap<>();

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
			if (blocked || damage <= 0 || SpiritAbilityHandler.isCasting()) return;
			if (!(source.getEntity() instanceof ServerPlayer player) || player == victim) return;

			int now = player.level().getServer().getTickCount();
			Integer last = LAST_HIT.get(player.getUUID());
			if (last != null && now - last < HIT_INTERVAL_TICKS) return;

			SoulsmithConfig config = SoulsmithConfig.get();

			if (grant(findWeapon(player, source), config.xpPerHit, config.chargePerHit)) {
				LAST_HIT.put(player.getUUID(), now);
			}
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayer victim) {
				SpiritType type = heldSpirit(victim);
				if (type == null) DYING.remove(victim.getUUID());
				else DYING.put(victim.getUUID(), type);
			}

			return true;
		});

		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, attacker, killed, source) -> {
			if (!(attacker instanceof ServerPlayer player) || attacker == killed) return;

			SoulsmithConfig config = SoulsmithConfig.get();
			grant(findWeapon(player, source), config.xpPerKill, config.chargePerHit);

			if (killed instanceof ServerPlayer victim) {
				SpiritType type = DYING.remove(victim.getUUID());
				if (type != null && config.allowStealOnKill) imprint(player, type);
			}
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> DYING.remove(entity.getUUID()));

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SoulsmithConfig config = SoulsmithConfig.get();
			if (server.getTickCount() % config.passiveChargeTicks != 0) return;

			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Inventory inventory = player.getInventory();

				for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
					grant(inventory.getItem(slot), 0, config.passiveCharge);
				}
			}
		});

		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LAST_HIT.clear();
			DYING.clear();
		});
	}

	private static boolean grant(ItemStack stack, int xp, int charge) {
		SpiritData data = SpiritStorage.get(stack);
		if (data == null) return false;

		SpiritData updated = data.addXp(xp).addCharge(charge);
		if (!updated.equals(data)) SpiritStorage.set(stack, updated);
		return true;
	}

	/** The real stack that dealt the damage, even if the player has since switched slots. */
	private static ItemStack findWeapon(ServerPlayer player, DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct == player) return player.getMainHandItem();
		if (!(direct instanceof Projectile)) return ItemStack.EMPTY;

		ItemStack used = source.getWeaponItem();
		if (used == null) return ItemStack.EMPTY;

		SpiritData data = SpiritStorage.get(used);
		if (data == null) return ItemStack.EMPTY;

		Inventory inventory = player.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack candidate = inventory.getItem(slot);
			SpiritData other = SpiritStorage.get(candidate);
			if (other != null && other.id().equals(data.id())) return candidate;
		}

		// A thrown trident is out of the inventory: update the stack the projectile carries.
		return used.is(Items.TRIDENT) ? used : ItemStack.EMPTY;
	}

	private static SpiritType heldSpirit(LivingEntity entity) {
		for (InteractionHand hand : InteractionHand.values()) {
			SpiritData data = SpiritStorage.get(entity.getItemInHand(hand));
			if (data != null) return data.type();
		}

		return null;
	}

	/** Copies the victim's Spirit type into a blank bottle held in the killer's offhand. */
	private static void imprint(ServerPlayer killer, SpiritType type) {
		ItemStack blank = killer.getOffhandItem();
		if (!SoulItems.isBlankBottle(blank)) return;

		blank.shrink(1);
		killer.getInventory().placeItemBackInInventory(SoulItems.imprinted(type), Prediction.SERVER_ONLY);
		killer.sendOverlayMessage(Component.literal("Captured a " + type.title() + " imprint"));
	}

	private SpiritProgression() {
	}
}
