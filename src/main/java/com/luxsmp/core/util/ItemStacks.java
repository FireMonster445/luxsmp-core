package com.luxsmp.core.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/** Converts configuration item ids into stacks without ever throwing. */
public final class ItemStacks {
	private static final Logger LOGGER = LogUtils.getLogger();

	private ItemStacks() {
	}

	public static Item item(String id) {
		if (id == null || id.isBlank()) {
			return Items.AIR;
		}
		Identifier identifier;
		try {
			identifier = Identifier.parse(id);
		} catch (RuntimeException exception) {
			LOGGER.warn("Invalid item id in LuxSMP config: {}", id);
			return Items.AIR;
		}
		Item found = BuiltInRegistries.ITEM.getValue(identifier);
		if (found == null) {
			LOGGER.warn("Unknown item id in LuxSMP config: {}", id);
			return Items.AIR;
		}
		return found;
	}

	public static ItemStack stack(String id, int count) {
		Item item = item(id);
		if (item == Items.AIR || count <= 0) {
			return ItemStack.EMPTY;
		}
		return new ItemStack(item, count);
	}

	public static String idOf(ItemStack stack) {
		if (stack.isEmpty()) {
			return "";
		}
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	/**
	 * Serialises a complete stack (item, count and every data component) to JSON so wagers and
	 * queued deliveries never lose enchantments. Returns an empty string when it cannot be encoded.
	 */
	public static String encode(ItemStack stack, HolderLookup.Provider registries) {
		if (stack == null || stack.isEmpty()) {
			return "";
		}
		try {
			var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
			JsonElement json = ItemStack.CODEC.encodeStart(ops, stack).result().orElse(null);
			return json == null ? "" : json.toString();
		} catch (RuntimeException exception) {
			LOGGER.warn("Could not serialise an item stack for LuxSMP storage", exception);
			return "";
		}
	}

	/** Restores a stack written by {@link #encode}; returns an empty stack on failure. */
	public static ItemStack decode(String json, HolderLookup.Provider registries) {
		if (json == null || json.isBlank()) {
			return ItemStack.EMPTY;
		}
		try {
			var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
			JsonElement parsed = JsonParser.parseString(json);
			return ItemStack.CODEC.parse(ops, parsed).result().orElse(ItemStack.EMPTY);
		} catch (RuntimeException exception) {
			LOGGER.warn("Could not read a stored item stack for LuxSMP", exception);
			return ItemStack.EMPTY;
		}
	}

	/** Identity of a stack ignoring its count, used to match wager requests against an inventory. */
	public static String key(ItemStack stack, HolderLookup.Provider registries) {
		if (stack == null || stack.isEmpty()) {
			return "";
		}
		String encoded = encode(stack.copyWithCount(1), registries);
		return encoded.isBlank() ? idOf(stack) : encoded;
	}

	/** Builds a read-only display stack with name and lore for inventory GUIs. */
	public static ItemStack display(String iconId, Component name, List<Component> lore) {
		ItemStack stack = stack(iconId, 1);
		if (stack.isEmpty()) {
			stack = new ItemStack(Items.BARRIER);
		}
		if (name != null) {
			stack.set(DataComponents.CUSTOM_NAME, name);
		}
		if (lore != null && !lore.isEmpty()) {
			stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lore)));
		}
		return stack;
	}

	/** A player-head icon; no profile is set so it renders as the default head. */
	public static ItemStack head() {
		return new ItemStack(Items.PLAYER_HEAD);
	}

	public static List<Component> lore(Component... lines) {
		List<Component> out = new ArrayList<>(lines.length);
		for (Component line : lines) {
			out.add(line);
		}
		return out;
	}
}
