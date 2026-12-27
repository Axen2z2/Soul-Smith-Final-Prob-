package com.soulsmith.spirit;

import com.mojang.serialization.Codec;
import com.soulsmith.SoulsmithMod;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum SpiritType implements StringRepresentable {
	EMBER, TEMPEST, BASTION, PHANTOM;

	public static final Codec<SpiritType> CODEC = StringRepresentable.fromEnum(SpiritType::values);
	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static SpiritType byName(String name) {
		return valueOf(name.toUpperCase(Locale.ROOT));
	}

	public String title() {
		return name().charAt(0) + getSerializedName().substring(1);
	}

	/** Eligible weapons come from data/soulsmith/tags/item/spirit/, so datapacks can change them. */
	public boolean accepts(ItemStack stack) {
		TagKey<Item> tag = TagKey.create(Registries.ITEM, SoulsmithMod.id("spirit/" + getSerializedName()));
		return stack.is(tag);
	}
}
