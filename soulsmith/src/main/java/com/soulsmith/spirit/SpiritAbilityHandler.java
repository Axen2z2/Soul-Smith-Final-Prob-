package com.soulsmith.spirit;

import com.soulsmith.component.SpiritStorage;
import com.soulsmith.component.SpiritData;
import com.soulsmith.config.SoulsmithConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative abilities. The client only says "activate". */
public final class SpiritAbilityHandler {
	private static final Map<UUID, Integer> PLAYER_READY = new HashMap<>();
	private static final Map<UUID, Integer> WEAPON_READY = new HashMap<>();
	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static boolean casting;

	/** A particle animation in progress. Position and facing are fixed at the moment of casting. */
	private static final class Effect {
		private final ServerPlayer player;
		private final SpiritType type;
		private final Vec3 origin;
		private final Vec3 forward;
		private Vec3 last;
		private int age;

		private Effect(ServerPlayer player, SpiritType type) {
			this.player = player;
			this.type = type;
			this.origin = player.position();
			double yaw = Math.toRadians(player.getYRot());
			this.forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
			this.last = this.origin;
		}
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> EFFECTS.removeIf(SpiritAbilityHandler::tick));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			PLAYER_READY.clear();
			WEAPON_READY.clear();
			EFFECTS.clear();
		});
	}

	/** True while ability damage is being dealt, so abilities don't feed their own XP. */
	public static boolean isCasting() {
		return casting;
	}

	public static void activate(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) return;

		ItemStack stack = player.getMainHandItem();
		SpiritData data = SpiritStorage.get(stack);

		if (data == null) {
			player.sendOverlayMessage(Component.literal("This item has no Spirit"));
			return;
		}

		if (!data.type().accepts(stack)) {
			player.sendOverlayMessage(Component.literal(data.type().title() + " no longer works with this item"));
			return;
		}

		SoulsmithConfig config = SoulsmithConfig.get();
		int now = player.level().getServer().getTickCount();
		int ready = Math.max(PLAYER_READY.getOrDefault(player.getUUID(), 0), WEAPON_READY.getOrDefault(data.id(), 0));

		if (now < ready) {
			player.sendOverlayMessage(Component.literal("Cooling down: " + (ready - now + 19) / 20 + "s"));
			return;
		}

		if (data.charge() < config.chargeCost) {
			player.sendOverlayMessage(Component.literal("Not enough charge (" + data.charge() + "/" + config.chargeCost + ")"));
			return;
		}

		SpiritStorage.set(stack, data.addCharge(-config.chargeCost));
		int cooldown = switch (data.type()) {
			case EMBER -> config.emberCooldownTicks;
			case TEMPEST -> config.tempestCooldownTicks;
			case BASTION -> config.bastionCooldownTicks;
			case PHANTOM -> config.phantomCooldownTicks;
		};
		PLAYER_READY.put(player.getUUID(), now + cooldown);
		WEAPON_READY.put(data.id(), now + cooldown);

		ServerLevel level = player.level();
		playCastSound(level, player, data.type(), config.soundVolume);
		startEffect(player, data.type());
		casting = true;

		try {
			switch (data.type()) {
				case EMBER -> ember(level, player, data.tier());
				case TEMPEST -> tempest(level, player, data.tier());
				case BASTION -> bastion(level, player, data.tier());
				case PHANTOM -> phantom(level, player, data.tier());
			}
		} finally {
			casting = false;
		}

		player.sendOverlayMessage(Component.literal(data.type().title() + " unleashed"));
	}

	private static void ember(ServerLevel level, ServerPlayer player, int tier) {
		Vec3 look = player.getLookAngle();

		for (LivingEntity target : targets(level, player, player, 3 + tier)) {
			Vec3 toward = target.position().subtract(player.position()).normalize();
			if (toward.dot(look) < 0.3) continue;

			target.igniteForSeconds(2 + 2 * tier);
			strike(level, player, target, 3 + tier);
			burst(level, target, ParticleTypes.FLAME);
			burst(level, target, ParticleTypes.LAVA);
		}
	}

	private static void tempest(ServerLevel level, ServerPlayer player, int tier) {
		Vec3 dash = player.getLookAngle().scale(0.9 + 0.3 * tier);
		player.setDeltaMovement(dash.x, Math.max(0.25, dash.y * 0.6), dash.z);
		syncMotion(player);

		List<LivingEntity> struck = new ArrayList<>();
		LivingEntity from = player;

		for (int jump = 0; jump <= tier; jump++) {
			LivingEntity origin = from;
			LivingEntity next = targets(level, player, origin, jump == 0 ? 8 : 5).stream()
					.filter(target -> !struck.contains(target))
					.min(Comparator.comparingDouble(origin::distanceToSqr))
					.orElse(null);
			if (next == null) break;

			strike(level, player, next, 3 + tier);
			burst(level, next, ParticleTypes.ELECTRIC_SPARK);
			burst(level, next, ParticleTypes.GUST);
			struck.add(next);
			from = next;
		}
	}

	private static void bastion(ServerLevel level, ServerPlayer player, int tier) {
		for (LivingEntity target : targets(level, player, player, 3 + tier)) {
			// knockback() pushes away from the given direction, so pass target -> player.
			target.knockback(0.8 + 0.3 * tier, player.getX() - target.getX(), player.getZ() - target.getZ(),
					level.damageSources().playerAttack(player), 0.0F, false);
			if (target instanceof ServerPlayer other) syncMotion(other);
			burst(level, target, ParticleTypes.CRIT);
		}

		player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100 + 40 * tier, tier - 1));
	}

	private static void phantom(ServerLevel level, ServerPlayer player, int tier) {
		player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40 + 20 * tier, 0));

		Vec3 look = player.getLookAngle();
		targets(level, player, player, 16).stream()
				.filter(target -> target.getEyePosition().subtract(player.getEyePosition()).normalize().dot(look) > 0.9)
				.min(Comparator.comparingDouble(player::distanceToSqr))
				.ifPresent(target -> {
					target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60 + 40 * tier, 0));
					burst(level, target, ParticleTypes.SOUL);
				});
	}

	private static void playCastSound(ServerLevel level, ServerPlayer player, SpiritType type, float volume) {
		SoundEvent sound = switch (type) {
			case EMBER -> SoundEvents.FIRECHARGE_USE;
			case TEMPEST -> SoundEvents.PLAYER_SPLASH_HIGH_SPEED;
			case BASTION -> SoundEvents.ANVIL_LAND;
			case PHANTOM -> SoundEvents.ENDERMAN_TELEPORT;
		};
		float pitch = type == SpiritType.BASTION ? 0.7F : 1.0F;
		level.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	private static void startEffect(ServerPlayer player, SpiritType type) {
		EFFECTS.add(new Effect(player, type));
	}

	/** Draws one frame. Returns true when the animation is over. */
	private static boolean tick(Effect effect) {
		if (effect.player.isRemoved() || !effect.player.isAlive()) return true;

		ServerLevel level = effect.player.level();
		int age = effect.age++;

		return switch (effect.type) {
			case EMBER -> swing(level, effect, age);
			case TEMPEST -> trail(level, effect, age);
			case BASTION -> downSlash(level, effect, age);
			case PHANTOM -> shadow(level, effect, age);
		};
	}

	/** Ember: a flaming sideways swing in front of the player. */
	private static boolean swing(ServerLevel level, Effect effect, int age) {
		Vec3 right = new Vec3(-effect.forward.z, 0, effect.forward.x);

		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(-80 + 160 * (age * 6 + i) / 35.0);

			for (double radius = 1.8; radius <= 2.6; radius += 0.4) {
				Vec3 at = effect.origin.add(effect.forward.scale(Math.cos(angle) * radius))
						.add(right.scale(-Math.sin(angle) * radius));
				dot(level, ParticleTypes.FLAME, at.x, at.y + 1.1 + Math.sin(angle) * 0.3, at.z);
			}
		}

		return age >= 5;
	}

	/** Tempest: a wake that follows the player through the dash. */
	private static boolean trail(ServerLevel level, Effect effect, int age) {
		Vec3 now = effect.player.position();

		for (int i = 1; i <= 8; i++) {
			Vec3 at = effect.last.lerp(now, i / 8.0);
			dot(level, ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.9, at.z);
			dot(level, ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z);
		}

		effect.last = now;
		return age >= 25;
	}

	/** Bastion: a slash from overhead down into the ground, then dust where it lands. */
	private static boolean downSlash(ServerLevel level, Effect effect, int age) {
		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(100 - 120 * (age * 6 + i) / 35.0);

			for (double radius = 1.7; radius <= 2.3; radius += 0.3) {
				Vec3 at = effect.origin.add(effect.forward.scale(Math.cos(angle) * radius));
				dot(level, ParticleTypes.CRIT, at.x, Math.max(at.y + 0.1, at.y + 1.0 + Math.sin(angle) * radius), at.z);
			}
		}

		if (age < 5) return false;

		Vec3 impact = effect.origin.add(effect.forward.scale(2.0));
		level.sendParticles(ParticleTypes.CLOUD, impact.x, impact.y + 0.1, impact.z, 30, 0.6, 0.05, 0.6, 0.08);
		return true;
	}

	/** Phantom: a fading soul shadow left where the player vanished. */
	private static boolean shadow(ServerLevel level, Effect effect, int age) {
		if (age % 4 == 0) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, effect.origin.x, effect.origin.y + 1.0, effect.origin.z,
					25, 0.25, 0.7, 0.25, 0.01);
			level.sendParticles(ParticleTypes.SOUL, effect.origin.x, effect.origin.y + 1.0, effect.origin.z,
					3, 0.2, 0.5, 0.2, 0.02);
		}

		return age >= 20;
	}

	private static void dot(ServerLevel level, SimpleParticleType particle, double x, double y, double z) {
		level.sendParticles(particle, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
	}

	/** Respects line of sight, teams, the PvP setting and the caster's own pets. */
	private static List<LivingEntity> targets(ServerLevel level, ServerPlayer caster, LivingEntity center, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, center.getBoundingBox().inflate(radius), target ->
				target != caster
						&& target.isAlive()
						&& !target.isSpectator()
						&& !(target instanceof ArmorStand)
						&& !(target instanceof Player other && !caster.canHarmPlayer(other))
						&& !(target instanceof OwnableEntity pet && pet.getOwner() == caster)
						&& !caster.isAlliedTo(target)
						&& center.distanceToSqr(target) <= radius * radius
						&& caster.hasLineOfSight(target));
	}

	private static void strike(ServerLevel level, ServerPlayer player, LivingEntity target, float damage) {
		target.hurtServer(level, level.damageSources().playerAttack(player), damage);
	}

	private static void syncMotion(ServerPlayer player) {
		player.connection.send(new ClientboundSetEntityMotionPacket(player));
	}

	private static void burst(ServerLevel level, LivingEntity at, SimpleParticleType particle) {
		level.sendParticles(particle, at.getX(), at.getY() + 1.0, at.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
	}

	private SpiritAbilityHandler() {
	}
}
