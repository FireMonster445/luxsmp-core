package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MachinesConfig {
	public int maxMachinesPerPlayer = 8;
	/** How often the production task runs. Production itself is timestamp based. */
	public int productionIntervalSeconds = 60;
	/** Maximum offline time credited to a machine after a restart. */
	public int maxOfflineProductionHours = 12;
	public Map<String, MachineTypeConfig> types = new LinkedHashMap<>();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.maxMachinesPerPlayer < 1) {
			problems.add("machines.maxMachinesPerPlayer must be at least 1");
		}
		if (this.productionIntervalSeconds < 5) {
			problems.add("machines.productionIntervalSeconds must be at least 5");
		}
		if (this.maxOfflineProductionHours < 0) {
			problems.add("machines.maxOfflineProductionHours must be 0 or greater");
		}
		if (this.types.isEmpty()) {
			problems.add("machines.types is empty, no machine can be purchased");
		}
		for (Map.Entry<String, MachineTypeConfig> entry : this.types.entrySet()) {
			String type = entry.getKey();
			MachineTypeConfig config = entry.getValue();
			if (config == null) {
				problems.add("machines.types." + type + " is null");
				continue;
			}
			problems.addAll(config.validate(type));
		}
		return problems;
	}

	public static final class MachineTypeConfig {
		public String displayName = "Machine";
		public String icon = "minecraft:barrel";
		public long purchasePrice = 1000L;
		public List<LevelConfig> levels = new ArrayList<>();
		public List<DropEntry> drops = new ArrayList<>();

		List<String> validate(String type) {
			List<String> problems = new ArrayList<>();
			if (this.levels.isEmpty()) {
				problems.add("machines.types." + type + ".levels must not be empty");
			}
			for (int i = 0; i < this.levels.size(); i++) {
				LevelConfig level = this.levels.get(i);
				if (level == null) {
					problems.add("machines.types." + type + ".levels[" + i + "] is null");
					continue;
				}
				if (level.ratePerMinute < 0.0) {
					problems.add("machines.types." + type + ".levels[" + i + "].ratePerMinute must not be negative");
				}
				if (level.storage < 1) {
					problems.add("machines.types." + type + ".levels[" + i + "].storage must be at least 1");
				}
			}
			if (this.drops.isEmpty()) {
				problems.add("machines.types." + type + ".drops must not be empty");
			}
			int totalWeight = 0;
			for (DropEntry drop : this.drops) {
				if (drop == null || drop.item == null || drop.item.isBlank()) {
					problems.add("machines.types." + type + ".drops contains an entry without an item");
					continue;
				}
				if (drop.weight <= 0) {
					problems.add("machines.types." + type + ".drops." + drop.item + ".weight must be positive");
				}
				totalWeight += Math.max(0, drop.weight);
			}
			if (totalWeight <= 0) {
				problems.add("machines.types." + type + ".drops has no positive weights");
			}
			if (this.purchasePrice < 0L) {
				problems.add("machines.types." + type + ".purchasePrice must not be negative");
			}
			return problems;
		}

		public int levelCount() {
			return this.levels.size();
		}

		public LevelConfig level(int level) {
			if (this.levels.isEmpty()) {
				return new LevelConfig();
			}
			int index = Math.max(0, Math.min(this.levels.size() - 1, level - 1));
			return this.levels.get(index);
		}
	}

	public static final class LevelConfig {
		/** Items produced per minute at this level. */
		public double ratePerMinute = 10.0;
		public int storage = 200;
		public long upgradeCost = 0L;
	}

	public static final class DropEntry {
		public String item = "minecraft:cobblestone";
		public int weight = 10;
		/** Optional per-drop multiplier used by configs that want stacks at once. */
		public int amount = 1;
	}
}
