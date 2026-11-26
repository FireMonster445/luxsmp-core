package com.luxsmp.core.util;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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

	public static List<Component> lore(Component... lines) {
		List<Component> out = new ArrayList<>(lines.length);
		for (Component line : lines) {
			out.add(line);
		}
		return out;
	}
}
