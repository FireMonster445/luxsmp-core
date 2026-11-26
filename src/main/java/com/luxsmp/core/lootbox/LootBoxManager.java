package com.luxsmp.core.lootbox;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.reward.RewardService;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import com.luxsmp.core.util.WeightedTable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

/** Crates, pity counters, reward history and gameplay drops. */
public final class LootBoxManager {
	/** A reward chosen before the animation starts; pity is committed only when it is granted. */
	public record SelectedReward(LootBoxesConfig.CrateReward reward, boolean guaranteed, int opens) {
	}

	private final DataManager data;
	private final EconomyManager economy;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private final Random random = new Random();

	public LootBoxManager(DataManager data, EconomyManager economy, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.economy = economy;
		this.logger = logger;
		this.config = config;
	}

	public LootBoxesConfig.CrateConfig crate(String crateId) {
		LuxConfig current = this.config.get();
		if (current == null || crateId == null) {
			return null;
		}
		return current.lootboxes.crates.get(crateId.toUpperCase(Locale.ROOT));
	}

	public List<String> crateIds() {
		LuxConfig current = this.config.get();
		if (current == null) {
			return List.of();
		}
		return List.copyOf(current.lootboxes.crates.keySet());
	}

	public List<LootBoxesConfig.CrateReward> rewards(String crateId) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		return crate == null ? List.of() : crate.rewards;
	}

	public double chance(String crateId, LootBoxesConfig.CrateReward reward) {
		WeightedTable<LootBoxesConfig.CrateReward> table = table(crateId, false);
		if (table.isEmpty()) {
			return 0.0;
		}
		return table.chanceOf(reward);
	}

	/** Gives physical crate blocks, queueing them if the inventory is full. */
	public boolean grantCrate(ServerPlayer player, String crateId, int amount, boolean announce) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		if (crate == null) {
			this.logger.warn("Attempted to grant unknown crate '{}' to {}", crateId, player.getGameProfile().name());
			return false;
		}
		String key = crateId.toUpperCase(Locale.ROOT);
		Item item = ModRegistry.crateItem(key);
		if (item == null) {
			this.logger.error("No crate block item is registered for '{}'", key);
			return false;
		}
		int safe = Math.max(1, Math.min(64, amount));
		boolean delivered = Delivery.give(player, new ItemStack(item, safe), "crate_grant");
		if (announce) {
			player.sendSystemMessage(Text.green("Received " + crate.displayName + " x" + safe
					+ (delivered ? "." : " (queued for delivery).")));
		}
		return true;
	}

	/** Counts crate blocks in the inventory and in the pending-delivery queue. */
	public int countCrateItems(ServerPlayer player, String crateId) {
		String key = crateId == null ? "" : crateId.toUpperCase(Locale.ROOT);
		Item item = ModRegistry.crateItem(key);
		if (item == null) {
			return 0;
		}
		int count = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty() && stack.getItem() == item) {
				count += stack.getCount();
			}
		}
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		String itemId = ItemStacks.idOf(new ItemStack(item));
		if (data.pending != null) {
			for (PlayerData.PendingGrant grant : data.pending) {
				if (grant != null && itemId.equals(grant.item)) {
					count += Math.max(0, grant.amount);
				}
			}
		}
		return count;
	}

	/** Selects the reward for an open crate without changing pity or granting anything yet. */
	public SelectedReward selectReward(ServerPlayer player, String crateId) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		if (crate == null) {
			return null;
		}
		String key = crateId.toUpperCase(Locale.ROOT);
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		int opens = data.cratePity.getOrDefault(key, 0) + 1;
		boolean guaranteed = crate.guaranteedAfterOpens > 0 && opens >= crate.guaranteedAfterOpens;
		WeightedTable<LootBoxesConfig.CrateReward> table = table(key, guaranteed);
		LootBoxesConfig.CrateReward reward = table.pick(this.random);
		return reward == null ? null : new SelectedReward(reward, guaranteed, opens);
	}

	/** Commits a selected reward and its pity/history after the block has been consumed. */
	public boolean grantSelected(ServerPlayer player, String crateId, SelectedReward selected) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		if (crate == null || selected == null || selected.reward() == null) {
			return false;
		}
		String key = crateId.toUpperCase(Locale.ROOT);
		LootBoxesConfig.CrateReward reward = selected.reward();
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		boolean success;
		if ("COSMETIC".equalsIgnoreCase(reward.type) && LuxSmpCore.cosmetics != null
				&& LuxSmpCore.cosmetics.owns(player.getUUID(), reward.value)) {
			success = this.economy != null && this.economy.available()
					&& this.economy.depositReward(player.getUUID(), Math.max(1L, crate.duplicateRefund),
							"crate_duplicate");
		} else {
			success = RewardService.grant(player, reward.type, reward.value, reward.amount);
		}
		if (!success) {
			return false;
		}
		data.cratePity.put(key, selected.guaranteed() ? 0 : selected.opens());
		PlayerData.CrateRecord record = new PlayerData.CrateRecord();
		record.crate = crate.displayName;
		record.reward = reward.displayName;
		record.openedAt = System.currentTimeMillis();
		data.addHistory(record);
		this.data.markDirty();
		this.data.saveAsync();
		return true;
	}

	public boolean buy(ServerPlayer player, String crateId) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		if (crate == null) {
			return false;
		}
		if (this.economy == null || !this.economy.available()) {
			player.sendSystemMessage(Text.red("The economy is unavailable right now."));
			return false;
		}
		if (!this.economy.charge(player.getUUID(), crate.price, "crate_purchase")) {
			player.sendSystemMessage(Text.red("You cannot afford that crate ("
					+ this.economy.format(crate.price) + ")."));
			return false;
		}
		if (!grantCrate(player, crateId, 1, false)) {
			this.economy.refund(player.getUUID(), crate.price, "crate_refund");
			return false;
		}
		player.sendSystemMessage(Text.green("Purchased " + crate.displayName + " for "
				+ this.economy.format(crate.price) + ". Place it to roll."));
		return true;
	}

	/** Converts crate counts saved by the previous item-based version into physical blocks. */
	public void migrateStoredCrates(ServerPlayer player) {
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		if (data.crates == null || data.crates.isEmpty()) {
			return;
		}
		boolean converted = false;
		for (String key : new ArrayList<>(data.crates.keySet())) {
			int count = data.crates.getOrDefault(key, 0);
			String id = key == null ? "" : key.toUpperCase(Locale.ROOT);
			if (count > 0 && crate(id) != null) {
				int remaining = count;
				while (remaining > 0) {
					int batch = Math.min(64, remaining);
					grantCrate(player, id, batch, false);
					remaining -= batch;
				}
				converted = true;
			}
			data.crates.remove(key);
		}
		this.data.markDirty();
		if (converted) {
			player.sendSystemMessage(Text.green("Converted your stored crates into placeable crate blocks."));
		}
	}

	public void onMobKill(ServerPlayer killer) {
		LuxConfig current = this.config.get();
		if (current == null || !current.lootboxes.gameplayDrops.enabled) {
			return;
		}
		if (this.random.nextDouble() >= current.lootboxes.gameplayDrops.chance) {
			return;
		}
		String crateId = current.lootboxes.gameplayDrops.crate;
		if (grantCrate(killer, crateId, 1, false) && current.general.announceCrateDrops) {
			LootBoxesConfig.CrateConfig crate = crate(crateId);
			String name = crate == null ? crateId : crate.displayName;
			killer.sendSystemMessage(Text.gold("Crate drop! ").copy().append(Text.white(name))
					.copy().append(Text.gray(" — place it and right-click to roll")));
		}
	}

	private WeightedTable<LootBoxesConfig.CrateReward> table(String crateId, boolean guaranteedOnly) {
		LootBoxesConfig.CrateConfig crate = crate(crateId);
		if (crate == null) {
			return WeightedTable.of(List.of(), reward -> 0);
		}
		List<LootBoxesConfig.CrateReward> pool = crate.rewards;
		if (guaranteedOnly) {
			List<LootBoxesConfig.CrateReward> filtered = new ArrayList<>();
			for (LootBoxesConfig.CrateReward reward : pool) {
				if (reward != null && reward.guaranteed) {
					filtered.add(reward);
				}
			}
			if (filtered.isEmpty()) {
				filtered.addAll(pool);
			}
			pool = filtered;
		}
		return WeightedTable.of(pool, reward -> reward.weight);
	}
}
