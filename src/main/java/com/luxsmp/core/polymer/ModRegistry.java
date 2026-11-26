package com.luxsmp.core.polymer;

import com.luxsmp.core.machine.MachineType;
import eu.pb4.polymer.blocks.api.BlockModelType;
import eu.pb4.polymer.blocks.api.PolymerBlockModel;
import eu.pb4.polymer.blocks.api.PolymerBlockResourceUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Central registration for every LuxSMP block and item. */
public final class ModRegistry {
	public static final String MOD_ID = "luxsmp";

	private static final Map<MachineType, MachineBlock> MACHINE_BLOCKS = new EnumMap<>(MachineType.class);
	private static final Map<MachineType, Item> MACHINE_ITEMS = new EnumMap<>(MachineType.class);
	private static final Map<String, CrateBlock> CRATE_BLOCKS = new LinkedHashMap<>();
	private static final Map<String, Item> CRATE_ITEMS = new LinkedHashMap<>();
	private static Item repairToken;
	private static Item teleportToken;
	private static Item upgradeToken;
	private static boolean registered;

	private ModRegistry() {
	}

	public static void register(Logger logger, boolean customAssets) {
		if (registered) {
			return;
		}
		registered = true;

		for (MachineType type : MachineType.values()) {
			Identifier blockId = id(type.id());
			ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, blockId);
			MachineBlock block = new MachineBlock(type, blockKey, fallbackState(type));
			Registry.register(BuiltInRegistries.BLOCK, blockId, block);
			MACHINE_BLOCKS.put(type, block);

			Identifier itemId = id(type.id());
			Item item = new MachineItem(type, machineProperties(itemId), fallbackItem(type));
			Registry.register(BuiltInRegistries.ITEM, itemId, item);
			MACHINE_ITEMS.put(type, item);
		}

		repairToken = registerToken("repair_token", Items.ANVIL);
		teleportToken = registerToken("teleport_token", Items.ENDER_PEARL);
		upgradeToken = registerToken("machine_upgrade_token", Items.NETHERITE_INGOT);

		for (String crate : new String[]{"COMMON", "RARE", "LEGENDARY"}) {
			String name = "crate_" + crate.toLowerCase(Locale.ROOT);
			Identifier blockId = id(name);
			ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, blockId);
			CrateBlock block = new CrateBlock(crate, blockKey, crateFallbackState(crate));
			Registry.register(BuiltInRegistries.BLOCK, blockId, block);
			CRATE_BLOCKS.put(crate, block);

			Identifier crateId = id(name);
			Item item = Registry.register(BuiltInRegistries.ITEM, crateId,
					new CrateItem(crate, crateProperties(crateId), crateVanillaItem(crate)));
			CRATE_ITEMS.put(crate, item);
		}

		if (!customAssets) {
			logger.info("Polymer resource pack disabled by general.resourcePackEnabled; using vanilla fallbacks");
			return;
		}

		requestBlockModels(logger);

		if (PolymerResourcePackUtils.addModAssets(MOD_ID)) {
			logger.info("Registered LuxSMP assets with the Polymer resource pack builder");
		} else {
			logger.warn("Could not register LuxSMP assets with Polymer; custom textures will not be sent");
		}
	}

	private static Item registerToken(String tokenId, Item vanillaItem) {
		Identifier id = id(tokenId);
		return Registry.register(BuiltInRegistries.ITEM, id,
				new TokenItem(tokenId, tokenProperties(id), vanillaItem));
	}

	private static void requestBlockModels(Logger logger) {
		for (MachineType type : MachineType.values()) {
			MachineBlock block = MACHINE_BLOCKS.get(type);
			try {
				// Use a unique full-block state for every machine. In particular, avoid a
				// natural leaves state for the greenhouse: a mismatched or overridden leaf
				// variant makes vanilla clients fall back to the leaf model.
				BlockState state = PolymerBlockResourceUtils.requestBlock(BlockModelType.FULL_BLOCK,
						PolymerBlockModel.of(Identifier.fromNamespaceAndPath(MOD_ID, "block/" + type.id())));
				if (state != null) {
					block.setPolymerState(state);
					logger.info("Polymer client state for {}: {}", type.id(), state);
				} else {
					logger.warn("Polymer returned no block model for {}; using vanilla fallback", type.id());
				}
			} catch (Throwable failure) {
				logger.warn("Could not request a Polymer block model for {}; using vanilla fallback", type.id(), failure);
			}
		}
		for (Map.Entry<String, CrateBlock> entry : CRATE_BLOCKS.entrySet()) {
			String modelName = "crate_" + entry.getKey().toLowerCase(Locale.ROOT);
			try {
				BlockState state = PolymerBlockResourceUtils.requestBlock(BlockModelType.FULL_BLOCK,
						PolymerBlockModel.of(Identifier.fromNamespaceAndPath(MOD_ID, "block/" + modelName)));
				if (state != null) {
					entry.getValue().setPolymerState(state);
				} else {
					logger.warn("Polymer returned no block model for {}; using vanilla fallback", modelName);
				}
			} catch (Throwable failure) {
				logger.warn("Could not request a Polymer block model for {}; using vanilla fallback", modelName, failure);
			}
		}
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	private static Item.Properties machineProperties(Identifier id) {
		return new Item.Properties()
				.setId(ResourceKey.create(Registries.ITEM, id))
				.stacksTo(1);
	}

	private static Item.Properties tokenProperties(Identifier id) {
		return new Item.Properties()
				.setId(ResourceKey.create(Registries.ITEM, id))
				.stacksTo(16);
	}

	private static Item.Properties crateProperties(Identifier id) {
		return new Item.Properties()
				.setId(ResourceKey.create(Registries.ITEM, id))
				.stacksTo(16);
	}

	private static Item fallbackItem(MachineType type) {
		return switch (type) {
			case WOODCUTTER -> Items.BARREL;
			case QUARRY -> Items.STONECUTTER;
			case GREENHOUSE -> Items.MOSS_BLOCK;
			case MOB_COLLECTOR -> Items.SPAWNER;
		};
	}

	private static Item crateVanillaItem(String crateId) {
		return switch (crateId) {
			case "COMMON" -> Items.CHEST;
			case "RARE" -> Items.ENDER_CHEST;
			default -> Items.BEACON;
		};
	}

	private static BlockState crateFallbackState(String crateId) {
		Block block = switch (crateId) {
			case "RARE" -> Blocks.ENDER_CHEST;
			case "LEGENDARY" -> Blocks.BEACON;
			default -> Blocks.CHEST;
		};
		return block.defaultBlockState();
	}

	private static BlockState fallbackState(MachineType type) {
		Block block = switch (type) {
			case WOODCUTTER -> Blocks.BARREL;
			case QUARRY -> Blocks.STONECUTTER;
			case GREENHOUSE -> Blocks.MOSS_BLOCK;
			case MOB_COLLECTOR -> Blocks.SPAWNER;
		};
		return block.defaultBlockState();
	}

	public static MachineBlock machineBlock(MachineType type) {
		MachineBlock block = MACHINE_BLOCKS.get(type);
		if (block == null) {
			throw new IllegalStateException("Machine block not registered for " + type);
		}
		return block;
	}

	public static Item machineItem(MachineType type) {
		return MACHINE_ITEMS.get(type);
	}

	public static CrateBlock crateBlock(String crateId) {
		return crateId == null ? null : CRATE_BLOCKS.get(crateId.toUpperCase(Locale.ROOT));
	}

	public static Item crateItem(String crateId) {
		return crateId == null ? null : CRATE_ITEMS.get(crateId.toUpperCase(Locale.ROOT));
	}

	public static Item repairToken() {
		return repairToken;
	}

	public static Item teleportToken() {
		return teleportToken;
	}

	public static Item upgradeToken() {
		return upgradeToken;
	}
}
