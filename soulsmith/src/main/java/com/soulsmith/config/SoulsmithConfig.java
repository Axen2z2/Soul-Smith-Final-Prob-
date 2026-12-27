package com.soulsmith.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.soulsmith.SoulsmithMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class SoulsmithConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static SoulsmithConfig instance = new SoulsmithConfig();

	public int xpPerHit = 5;
	public int xpPerKill = 25;
	public int xpPerShard = 50;
	public int tier2Xp = 250;
	public int tier3Xp = 1000;
	public int chargePerHit = 5;
	public int chargeCost = 40;
	public int passiveCharge = 10;
	public int passiveChargeTicks = 100;
	public int emberCooldownTicks = 400;
	public int tempestCooldownTicks = 500;
	public int bastionCooldownTicks = 600;
	public int phantomCooldownTicks = 500;
	public float soundVolume = 0.35F;
	/** Copy the victim's Spirit type into a blank bottle on a PvP kill. Never drains the victim. */
	public boolean allowStealOnKill = true;

	public static SoulsmithConfig get() {
		return instance;
	}

	/** Returns false and keeps the previous settings if the file cannot be read. */
	public static boolean load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("soulsmith.json");

		try {
			if (Files.notExists(path)) {
				Files.createDirectories(path.getParent());
				Files.writeString(path, GSON.toJson(instance));
				return true;
			}

			SoulsmithConfig loaded = GSON.fromJson(Files.readString(path), SoulsmithConfig.class);
			if (loaded == null) return false;

			loaded.sanitize();
			instance = loaded;
			return true;
		} catch (IOException | RuntimeException e) {
			SoulsmithMod.LOGGER.error("Could not load {}", path, e);
			return false;
		}
	}

	private void sanitize() {
		xpPerHit = Math.max(0, xpPerHit);
		xpPerKill = Math.max(0, xpPerKill);
		xpPerShard = Math.max(0, xpPerShard);
		tier2Xp = Math.max(1, tier2Xp);
		tier3Xp = Math.max(tier2Xp + 1, tier3Xp);
		chargePerHit = Math.clamp(chargePerHit, 0, 100);
		chargeCost = Math.clamp(chargeCost, 0, 100);
		passiveCharge = Math.clamp(passiveCharge, 0, 100);
		passiveChargeTicks = Math.max(1, passiveChargeTicks);
		emberCooldownTicks = Math.max(0, emberCooldownTicks);
		tempestCooldownTicks = Math.max(0, tempestCooldownTicks);
		bastionCooldownTicks = Math.max(0, bastionCooldownTicks);
		phantomCooldownTicks = Math.max(0, phantomCooldownTicks);
		soundVolume = Math.clamp(soundVolume, 0.0F, 1.0F);
	}
}
