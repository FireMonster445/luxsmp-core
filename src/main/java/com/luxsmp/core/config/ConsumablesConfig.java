package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConsumablesConfig {
	public Map<String, TokenConfig> tokens = new LinkedHashMap<>();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		for (Map.Entry<String, TokenConfig> entry : this.tokens.entrySet()) {
			TokenConfig token = entry.getValue();
			if (token == null) {
				problems.add("consumables.tokens." + entry.getKey() + " is null");
				continue;
			}
			if (token.price < 0L) {
				problems.add("consumables.tokens." + entry.getKey() + ".price must not be negative");
			}
			// Only destination based tokens need a non-empty destination list.
			if ("teleport_token".equals(entry.getKey()) && token.destinations.isEmpty()) {
				problems.add("consumables.tokens." + entry.getKey() + ".destinations must not be empty");
			}
		}
		return problems;
	}

	public static final class TokenConfig {
		public String displayName = "Token";
		public String icon = "minecraft:paper";
		public long price = 1000L;
		public boolean enabled = true;
		/** HOME, SPAWN */
		public List<String> destinations = new ArrayList<>(List.of("HOME", "SPAWN"));
		public List<String> blockedWorlds = new ArrayList<>();
		/** Repair durability fraction applied by a repair token (1.0 = full repair). */
		public double repairFraction = 1.0;
		public int cooldownSeconds = 5;
	}
}
