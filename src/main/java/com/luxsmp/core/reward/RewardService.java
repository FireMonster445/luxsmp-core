package com.luxsmp.core.reward;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.BoostsConfig;
import com.luxsmp.core.config.CosmeticsConfig.CosmeticConfig;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Grants every reward type used by the market, crates and events. */
public final class RewardService {
	private RewardService() {
	}

	public static boolean grant(ServerPlayer player, String type, String value, int amount) {
		if (type == null) {
			return false;
		}
		int safeAmount = Math.max(1, amount);
		switch (type.toUpperCase(Locale.ROOT)) {
			case "MONEY" -> {
				if (LuxSmpCore.economy == null || !LuxSmpCore.economy.available()) {
					return false;
				}
				return LuxSmpCore.economy.depositReward(player.getUUID(), safeAmount, "lux_reward");
			}
			case "CRATE" -> {
				if (LuxSmpCore.lootBoxes == null) {
					return false;
				}
				return LuxSmpCore.lootBoxes.grantCrate(player, value.toUpperCase(Locale.ROOT), safeAmount, false);
			}
			case "COSMETIC" -> {
				if (LuxSmpCore.cosmetics == null) {
					return false;
				}
				return LuxSmpCore.cosmetics.unlock(player, value, "reward");
			}
			case "BOOST" -> {
				if (LuxSmpCore.boosts == null) {
					return false;
				}
				return LuxSmpCore.boosts.grant(player, value, -1) > 0L;
			}
			case "TOKEN", "CONSUMABLE" -> {
				String itemId = value.contains(":") ? value : "luxsmp:" + value;
				ItemStack stack = ItemStacks.stack(itemId, safeAmount);
				if (stack.isEmpty()) {
					return false;
				}
				// A queued delivery is still a successful grant, not a failure.
				Delivery.give(player, stack, "token_reward");
				return true;
			}
			case "MACHINE_UPGRADE_TOKEN" -> {
				if (ModRegistry.upgradeToken() == null) {
					return false;
				}
				Delivery.give(player, new ItemStack(ModRegistry.upgradeToken(), safeAmount), "upgrade_token");
				return true;
			}
			case "ITEM" -> {
				ItemStack stack = ItemStacks.stack(value, safeAmount);
				if (stack.isEmpty()) {
					return false;
				}
				Delivery.give(player, stack, "item_reward");
				return true;
			}
			default -> {
				LuxSmpCore.LOGGER.warn("Unknown LuxSMP reward type '{}'", type);
				return false;
			}
		}
	}

	/** Icon used by the crate spin line for a reward type. */
	public static ItemStack icon(String type, String value) {
		if (type == null) {
			return new ItemStack(Items.PAPER);
		}
		return switch (type.toUpperCase(Locale.ROOT)) {
			case "MONEY" -> new ItemStack(Items.GOLD_INGOT);
			case "CRATE" -> {
				Item item = ModRegistry.crateItem(value == null ? "" : value);
				yield item == null ? new ItemStack(Items.CHEST) : new ItemStack(item);
			}
			case "COSMETIC" -> {
				CosmeticConfig cosmetic = LuxSmpCore.cosmetics == null ? null
						: LuxSmpCore.cosmetics.configFor(value);
				yield cosmetic == null ? new ItemStack(Items.PAPER) : ItemStacks.stack(cosmetic.icon, 1);
			}
			case "BOOST" -> {
				BoostsConfig.BoostConfig boost = LuxSmpCore.boosts == null ? null
						: LuxSmpCore.boosts.configFor(value);
				yield boost == null ? new ItemStack(Items.PAPER) : ItemStacks.stack(boost.icon, 1);
			}
			case "TOKEN", "CONSUMABLE" -> {
				String id = value != null && value.contains(":") ? value : "luxsmp:" + value;
				yield ItemStacks.stack(id, 1);
			}
			case "ITEM" -> ItemStacks.stack(value, 1);
			case "MACHINE_UPGRADE_TOKEN" -> ModRegistry.upgradeToken() == null
					? new ItemStack(Items.NETHERITE_INGOT) : new ItemStack(ModRegistry.upgradeToken());
			default -> new ItemStack(Items.PAPER);
		};
	}

	public static String describe(String type, String value, int amount) {
		if (type == null) {
			return "Reward";
		}
		int safeAmount = Math.max(1, amount);
		return switch (type.toUpperCase(Locale.ROOT)) {
			case "MONEY" -> Text.formatNumber(safeAmount) + " coins";
			case "CRATE" -> safeAmount + "x " + prettify(value) + " Crate";
			case "COSMETIC" -> "Cosmetic: " + prettify(value);
			case "BOOST" -> "Boost: " + prettify(value);
			case "TOKEN", "CONSUMABLE" -> safeAmount + "x " + prettify(value);
			case "ITEM" -> safeAmount + "x " + prettify(value);
			case "MACHINE_UPGRADE_TOKEN" -> "Machine Upgrade Token";
			default -> type;
		};
	}

	private static String prettify(String value) {
		if (value == null || value.isBlank()) {
			return "Reward";
		}
		String cleaned = value.contains(":") ? value.substring(value.indexOf(':') + 1) : value;
		cleaned = cleaned.replace('_', ' ');
		StringBuilder builder = new StringBuilder(cleaned.length());
		for (String part : cleaned.split(" ")) {
			if (part.isEmpty()) {
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return builder.isEmpty() ? value : builder.toString();
	}
}
