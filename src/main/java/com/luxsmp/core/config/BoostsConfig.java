package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.List;

public final class BoostsConfig {
	/** How often active boosts refresh their potion effect. */
	public int refreshIntervalSeconds = 5;
	/** Maximum total remaining time a single boost may be stacked to. */
	public int maxStackingMinutes = 180;
	public List<BoostConfig> boosts = new ArrayList<>();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.refreshIntervalSeconds < 1) {
			problems.add("boosts.refreshIntervalSeconds must be at least 1");
		}
		if (this.maxStackingMinutes < 1) {
			problems.add("boosts.maxStackingMinutes must be at least 1");
		}
		List<String> seen = new ArrayList<>();
		for (BoostConfig boost : this.boosts) {
			if (boost == null) {
				problems.add("boosts.boosts contains a null entry");
				continue;
			}
			if (boost.id == null || boost.id.isBlank()) {
				problems.add("boosts.boosts entry is missing an id");
				continue;
			}
			if (seen.contains(boost.id)) {
				problems.add("boosts.boosts has a duplicate id: " + boost.id);
			}
			seen.add(boost.id);
			if (boost.durationMinutes < 1) {
				problems.add("boosts.boosts." + boost.id + ".durationMinutes must be at least 1");
			}
			if (boost.xpMultiplier < 1.0) {
				problems.add("boosts.boosts." + boost.id + ".xpMultiplier must be at least 1.0");
			}
		}
		return problems;
	}

	public static final class BoostConfig {
		public String id = "boost";
		public String displayName = "Boost";
		public String icon = "minecraft:blaze_powder";
		/** Vanilla effect id used for potion style boosts, empty for pure numeric boosts (XP). */
		public String effect = "";
		public int amplifier = 0;
		public int durationMinutes = 30;
		public long price = 1000L;
		public boolean purchasable = true;
		public double xpMultiplier = 1.0;
	}
}
