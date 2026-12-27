package com.soulsmith.spirit;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.soulsmith.SoulsmithMod;
import com.soulsmith.component.SpiritStorage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

/** Each player's chosen way to cast, saved in config/soulsmith-triggers.json. */
public final class SpiritTrigger {
	public enum Preset {
		SNEAK_CLICK("Sneak + right-click (sword or axe)"),
		DOUBLE_SNEAK("Tap sneak twice quickly"),
		SNEAK_JUMP("Hold sneak and press jump"),
		COMMAND("Only the /spirit command");

		public final String description;

		Preset(String description) {
			this.description = description;
		}
	}

	private static final int DOUBLE_TAP_TICKS = 8;
	private static final Gson GSON = new Gson();
	private static final Map<String, Preset> CHOICES = new HashMap<>();
	private static final Map<UUID, Boolean> WAS_SNEAKING = new HashMap<>();
	private static final Map<UUID, Integer> LAST_TAP = new HashMap<>();
	private static final Map<UUID, Boolean> WAS_COMBO = new HashMap<>();

	public static Preset of(ServerPlayer player) {
		return CHOICES.getOrDefault(player.getUUID().toString(), Preset.SNEAK_CLICK);
	}

	public static void choose(ServerPlayer player, Preset preset) {
		CHOICES.put(player.getUUID().toString(), preset);

		try {
			Files.writeString(file(), GSON.toJson(CHOICES));
		} catch (IOException e) {
			SoulsmithMod.LOGGER.error("Could not save trigger choices", e);
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("soulsmith-triggers.json");
	}

	public static void register() {
		try {
			if (Files.exists(file())) {
				Map<String, Preset> saved = GSON.fromJson(Files.readString(file()),
						new TypeToken<Map<String, Preset>>() { }.getType());
				if (saved != null) CHOICES.putAll(saved);
			}
		} catch (IOException | RuntimeException e) {
			SoulsmithMod.LOGGER.error("Could not load trigger choices", e);
		}

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				UUID id = player.getUUID();
				boolean sneaking = player.getLastClientInput().shift();
				boolean combo = sneaking && player.getLastClientInput().jump();
				boolean tapped = sneaking && !WAS_SNEAKING.getOrDefault(id, false);
				boolean pressed = combo && !WAS_COMBO.getOrDefault(id, false);
				WAS_SNEAKING.put(id, sneaking);
				WAS_COMBO.put(id, combo);

				if (SpiritStorage.get(player.getMainHandItem()) == null) continue;

				Preset preset = of(player);

				if (preset == Preset.SNEAK_JUMP && pressed) {
					SpiritAbilityHandler.activate(player);
				} else if (preset == Preset.DOUBLE_SNEAK && tapped) {
					int now = server.getTickCount();
					Integer last = LAST_TAP.remove(id);

					if (last != null && now - last <= DOUBLE_TAP_TICKS) {
						SpiritAbilityHandler.activate(player);
					} else {
						LAST_TAP.put(id, now);
					}
				}
			}
		});
	}

	private SpiritTrigger() {
	}
}
