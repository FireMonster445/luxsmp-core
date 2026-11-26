package com.luxsmp.core.util;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.player.PlayerData;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Gives items to a player, queueing anything that does not fit. Queued grants are retried
 * when the player joins and while they are online, so a full inventory never destroys a
 * purchase or machine.
 */
public final class Delivery {
	private Delivery() {
	}

	public static boolean give(ServerPlayer player, ItemStack stack, String reason) {
		if (stack.isEmpty()) {
			return true;
		}
		ItemStack copy = stack.copy();
		while (!copy.isEmpty()) {
			int batch = Math.min(copy.getCount(), Math.max(1, copy.getMaxStackSize()));
			ItemStack part = copy.copyWithCount(batch);
			if (player.getInventory().add(part)) {
				copy.shrink(batch);
				continue;
			}
			queue(player, part, reason);
			return false;
		}
		return true;
	}

	private static void queue(ServerPlayer player, ItemStack stack, String reason) {
		HolderLookup.Provider registries = player.level().getServer() == null
				? null : player.level().getServer().registryAccess();
		queueFor(player.getUUID(), player.getGameProfile().name(), stack, reason, registries);
	}

	/** Queues an item for a player who is offline (or for any player without a live handle). */
	public static void queueOffline(UUID playerId, String playerName, ItemStack stack, String reason,
			HolderLookup.Provider registries) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		queueFor(playerId, playerName, stack, reason, registries);
	}

	private static void queueFor(UUID playerId, String playerName, ItemStack stack, String reason,
			HolderLookup.Provider registries) {
		PlayerData data = LuxSmpCore.data.player(playerId.toString(), playerName);
		PlayerData.PendingGrant grant = new PlayerData.PendingGrant();
		grant.item = ItemStacks.idOf(stack);
		grant.amount = stack.getCount();
		grant.reason = reason;
		grant.data = registries == null ? "" : ItemStacks.encode(stack, registries);
		data.pending.add(grant);
		LuxSmpCore.data.markDirty();
		LuxSmpCore.data.saveAsync();
	}

	/** Attempts to hand over everything that was previously queued. */
	public static void deliverPending(ServerPlayer player) {
		PlayerData data = LuxSmpCore.data.player(player.getUUID().toString(), player.getGameProfile().name());
		if (data.pending.isEmpty()) {
			return;
		}
		List<PlayerData.PendingGrant> remaining = new ArrayList<>();
		boolean changed = false;
		HolderLookup.Provider registries = player.level().getServer() == null
				? null : player.level().getServer().registryAccess();
		for (PlayerData.PendingGrant grant : data.pending) {
			ItemStack stack = registries == null ? ItemStack.EMPTY : ItemStacks.decode(grant.data, registries);
			if (stack.isEmpty()) {
				stack = ItemStacks.stack(grant.item, grant.amount);
			}
			if (stack.isEmpty()) {
				changed = true;
				continue;
			}
			if (player.getInventory().add(stack)) {
				changed = true;
			} else {
				remaining.add(grant);
			}
		}
		if (changed) {
			data.pending = remaining;
			LuxSmpCore.data.markDirty();
			if (remaining.isEmpty()) {
				player.sendSystemMessage(Text.green("Queued LuxSMP items have been delivered."));
			}
		}
	}
}
