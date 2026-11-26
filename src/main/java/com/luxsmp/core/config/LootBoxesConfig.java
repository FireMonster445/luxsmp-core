package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class LootBoxesConfig {
	public Map<String, CrateConfig> crates = new LinkedHashMap<>();
	public GameplayDrops gameplayDrops = new GameplayDrops();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.crates.isEmpty()) {
			problems.add("lootboxes.crates must not be empty");
		}
		for (Map.Entry<String, CrateConfig> entry : this.crates.entrySet()) {
			CrateConfig crate = entry.getValue();
			if (crate == null) {
				problems.add("lootboxes.crates." + entry.getKey() + " is null");
				continue;
			}
			if (crate.price < 0L) {
				problems.add("lootboxes.crates." + entry.getKey() + ".price must not be negative");
			}
			if (crate.rewards.isEmpty()) {
				problems.add("lootboxes.crates." + entry.getKey() + ".rewards must not be empty");
			}
			int total = 0;
			for (CrateReward reward : crate.rewards) {
				if (reward == null) {
					problems.add("lootboxes.crates." + entry.getKey() + ".rewards contains a null entry");
					continue;
				}
				if (reward.weight <= 0) {
					problems.add("lootboxes.crates." + entry.getKey() + ".rewards." + reward.id + ".weight must be positive");
				}
				total += Math.max(0, reward.weight);
			}
			if (total <= 0) {
				problems.add("lootboxes.crates." + entry.getKey() + ".rewards has no positive weights");
			}
			if (crate.guaranteedAfterOpens > 0) {
				boolean hasGuaranteed = crate.rewards.stream().anyMatch(r -> r != null && r.guaranteed);
				if (!hasGuaranteed) {
					problems.add("lootboxes.crates." + entry.getKey()
							+ " uses guaranteedAfterOpens but no reward is flagged guaranteed");
				}
			}
		}
		if (this.gameplayDrops.enabled) {
			if (this.gameplayDrops.chance <= 0.0 || this.gameplayDrops.chance > 1.0) {
				problems.add("lootboxes.gameplayDrops.chance must be greater than 0 and at most 1");
			}
			if (!this.crates.containsKey(this.gameplayDrops.crate)) {
				problems.add("lootboxes.gameplayDrops.crate refers to an unknown crate: " + this.gameplayDrops.crate);
			}
		}
		return problems;
	}

	public static final class CrateConfig {
		public String displayName = "Crate";
		public String icon = "minecraft:chest";
		public long price = 1000L;
		/** 0 = disabled. Otherwise the Nth open guarantees a reward flagged guaranteed. */
		public int guaranteedAfterOpens = 0;
		/** Money granted when a cosmetic reward is already owned. */
		public long duplicateRefund = 250L;
		public List<CrateReward> rewards = new ArrayList<>();
	}

	public static final class CrateReward {
		public String id = "reward";
		public String displayName = "Reward";
		/** COSMETIC, MONEY, ITEM, CRATE, BOOST, TOKEN */
		public String type = "MONEY";
		public String value = "";
		public int amount = 1;
		public int weight = 10;
		public boolean guaranteed = false;
	}

	public static final class GameplayDrops {
		public boolean enabled = true;
		public double chance = 0.02;
		public String crate = "COMMON";
		public boolean onlyHostileMobs = true;
	}
}
