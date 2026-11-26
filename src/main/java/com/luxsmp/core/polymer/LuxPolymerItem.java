package com.luxsmp.core.polymer;

import eu.pb4.polymer.core.api.item.PolymerItem;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Base class for LuxSMP items. The client always sees a vanilla item (or our resource pack
 * model when the pack is loaded), so no client mod is required.
 */
public abstract class LuxPolymerItem extends Item implements PolymerItem {
	private final Item vanillaItem;
	private final String modelName;

	protected LuxPolymerItem(Item.Properties properties, Item vanillaItem, String modelName) {
		super(properties);
		this.vanillaItem = vanillaItem;
		this.modelName = modelName;
	}

	@Override
	public Item getPolymerItem(ItemStack stack, PacketContext context) {
		return this.vanillaItem;
	}

	@Override
	public Identifier getPolymerItemModel(ItemStack stack, PacketContext context, HolderLookup.Provider lookup) {
		// assets/luxsmp/models/item/<modelName>.json in our generated resource pack.
		return Identifier.fromNamespaceAndPath("luxsmp", "item/" + this.modelName);
	}
}
