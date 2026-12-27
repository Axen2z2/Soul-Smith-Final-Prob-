package com.soulsmith.item;

import com.soulsmith.SoulsmithMod;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class ModItems {
	public static final Item SOUL_BOTTLE = create("soul_bottle", SoulBottleItem::new, new Item.Properties().stacksTo(16));
	public static final Item SOUL_SHARD = create("soul_shard", SoulShardItem::new, new Item.Properties());

	private static Item create(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, SoulsmithMod.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> {
			entries.accept(SOUL_BOTTLE);
			entries.accept(SOUL_SHARD);
		});
	}

	private ModItems() {
	}
}
