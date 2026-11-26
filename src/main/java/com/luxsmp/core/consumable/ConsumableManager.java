package com.luxsmp.core.consumable;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.ConsumablesConfig;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.polymer.TokenItem;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Targeting;
import com.luxsmp.core.util.Text;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Single-use item behaviour. A token is only consumed after its action succeeded. */
public final class ConsumableManager {
	private final DataManager data;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private final Map<String, Long> cooldowns = new HashMap<>();

	public ConsumableManager(DataManager data, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.logger = logger;
		this.config = config;
	}

	public ConsumablesConfig.TokenConfig configFor(String tokenId) {
		LuxConfig current = this.config.get();
		if (current == null || tokenId == null) {
			return null;
		}
		return current.consumables.tokens.get(tokenId);
	}

	public InteractionResult useToken(ServerPlayer player, String tokenId, InteractionHand hand) {
		ConsumablesConfig.TokenConfig token = configFor(tokenId);
		if (token == null || !token.enabled) {
			player.sendSystemMessage(Text.red("That token is disabled."));
			return InteractionResult.FAIL;
		}
		if (isOnCooldown(player, tokenId, token)) {
			return InteractionResult.FAIL;
		}
		return switch (tokenId) {
			case "repair_token" -> repair(player, hand, token);
			case "teleport_token" -> {
				TeleportMenuHook.open(player, hand);
				yield InteractionResult.SUCCESS;
			}
			case "machine_upgrade_token" -> upgradeMachine(player, hand, token);
			default -> {
				player.sendSystemMessage(Text.red("That token has no behaviour configured."));
				yield InteractionResult.FAIL;
			}
		};
	}

	private InteractionResult repair(ServerPlayer player, InteractionHand hand, ConsumablesConfig.TokenConfig token) {
		ItemStack target = findRepairTarget(player, hand);
		if (target == null || !target.isDamageableItem() || target.getDamageValue() <= 0) {
			player.sendSystemMessage(Text.red("Hold or select a damaged item to repair."));
			return InteractionResult.FAIL;
		}
		int damage = target.getDamageValue();
		double fraction = Math.max(0.0, Math.min(1.0, token.repairFraction));
		int repaired = (int) Math.floor(damage * fraction);
		int newDamage = Math.max(0, damage - Math.max(1, repaired));
		target.setDamageValue(newDamage);
		consume(player, hand);
		markCooldown(player, "repair_token", token);
		player.sendSystemMessage(Text.green("Repaired " + target.getHoverName().getString()
				+ " by " + (damage - newDamage) + " durability."));
		return InteractionResult.SUCCESS;
	}

	private InteractionResult upgradeMachine(ServerPlayer player, InteractionHand hand,
			ConsumablesConfig.TokenConfig token) {
		Optional<Machine> optional = Targeting.machine(player, 8.0);
		if (optional.isEmpty()) {
			player.sendSystemMessage(Text.red("Look at one of your machines to upgrade it."));
			return InteractionResult.FAIL;
		}
		Machine machine = optional.get();
		if (!machine.canManage(player.getUUID())) {
			player.sendSystemMessage(Text.red("You do not have access to that machine."));
			return InteractionResult.FAIL;
		}
		int max = LuxSmpCore.machines.maxLevel(machine.type());
		if (machine.level() >= max) {
			player.sendSystemMessage(Text.gray("That machine is already at the maximum level."));
			return InteractionResult.FAIL;
		}
		machine.setLevel(machine.level() + 1);
		LuxSmpCore.machines.persist();
		consume(player, hand);
		markCooldown(player, "machine_upgrade_token", token);
		player.sendSystemMessage(Text.green("Machine upgraded to level " + machine.level() + " for free."));
		return InteractionResult.SUCCESS;
	}

	private ItemStack findRepairTarget(ServerPlayer player, InteractionHand hand) {
		ItemStack other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
		if (other.isDamageableItem() && other.getDamageValue() > 0) {
			return other;
		}
		ItemStack selected = player.getInventory().getSelectedItem();
		if (selected.isDamageableItem() && selected.getDamageValue() > 0) {
			return selected;
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.isDamageableItem() && stack.getDamageValue() > 0) {
				return stack;
			}
		}
		return null;
	}

	/** Consumes one token from the given hand; never consumes in creative mode. */
	public boolean consume(ServerPlayer player, InteractionHand hand) {
		if (player.isCreative()) {
			return true;
		}
		ItemStack stack = player.getItemInHand(hand);
		if (!(stack.getItem() instanceof TokenItem)) {
			return false;
		}
		stack.shrink(1);
		return true;
	}

	public boolean isHolding(ServerPlayer player, InteractionHand hand, String tokenId) {
		ItemStack stack = player.getItemInHand(hand);
		return !stack.isEmpty() && stack.getItem() instanceof TokenItem token && token.tokenId().equals(tokenId);
	}

	private boolean isOnCooldown(ServerPlayer player, String tokenId, ConsumablesConfig.TokenConfig token) {
		String key = player.getUUID() + ":" + tokenId;
		long now = System.currentTimeMillis();
		Long last = this.cooldowns.get(key);
		long cooldown = Math.max(0, token.cooldownSeconds) * 1000L;
		if (last != null && now - last < cooldown) {
			player.sendSystemMessage(Text.gray("Please wait before using that token again."));
			return true;
		}
		return false;
	}

	private void markCooldown(ServerPlayer player, String tokenId, ConsumablesConfig.TokenConfig token) {
		this.cooldowns.put(player.getUUID() + ":" + tokenId, System.currentTimeMillis());
	}

	/** Small indirection so the token manager does not create a GUI package cycle. */
	private static final class TeleportMenuHook {
		private static void open(ServerPlayer player, InteractionHand hand) {
			com.luxsmp.core.gui.TeleportMenu.open(player, hand);
		}
	}
}
