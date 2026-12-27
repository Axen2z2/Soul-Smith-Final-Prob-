package com.soulsmith.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.soulsmith.config.SoulsmithConfig;
import com.soulsmith.spirit.SpiritType;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Immutable Spirit state. The id identifies one weapon, for cooldowns and for
 * finding a bow again after its arrow lands. Tier is stored so that raising the
 * thresholds in the config never demotes an existing weapon.
 */
public record SpiritData(SpiritType type, int xp, int tier, int charge, UUID id) {
	public static final int MAX_CHARGE = 100;
	public static final int MAX_TIER = 3;

	public static final Codec<SpiritData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			SpiritType.CODEC.fieldOf("type").forGetter(SpiritData::type),
			Codec.INT.optionalFieldOf("xp", 0).forGetter(SpiritData::xp),
			Codec.INT.optionalFieldOf("tier", 1).forGetter(SpiritData::tier),
			Codec.INT.optionalFieldOf("charge", 0).forGetter(SpiritData::charge),
			UUIDUtil.CODEC.fieldOf("id").forGetter(SpiritData::id)
	).apply(instance, SpiritData::new));

	public SpiritData {
		xp = Math.max(0, xp);
		tier = Math.clamp(tier, 1, MAX_TIER);
		charge = Math.clamp(charge, 0, MAX_CHARGE);
	}

	public static SpiritData fresh(SpiritType type) {
		return new SpiritData(type, 0, 1, 0, UUID.randomUUID());
	}

	public SpiritData addXp(int amount) {
		int total = (int) Math.min(Integer.MAX_VALUE, (long) xp + Math.max(0, amount));
		SoulsmithConfig config = SoulsmithConfig.get();
		int earned = total >= config.tier3Xp ? 3 : total >= config.tier2Xp ? 2 : 1;
		return new SpiritData(type, total, Math.max(tier, earned), charge, id);
	}

	public SpiritData addCharge(int amount) {
		return new SpiritData(type, xp, tier, charge + amount, id);
	}
}
