package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.List;

public final class CosmeticsConfig {
	/** Ticks between particle aura emissions. 20 = once per second. */
	public int particleIntervalTicks = 20;
	/** Hard cap on particles per emission to protect server performance. */
	public int maxParticlesPerEmission = 4;
	public List<CosmeticConfig> cosmetics = new ArrayList<>();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.particleIntervalTicks < 5) {
			problems.add("cosmetics.particleIntervalTicks must be at least 5");
		}
		if (this.maxParticlesPerEmission < 1 || this.maxParticlesPerEmission > 20) {
			problems.add("cosmetics.maxParticlesPerEmission must be between 1 and 20");
		}
		List<String> seen = new ArrayList<>();
		for (CosmeticConfig cosmetic : this.cosmetics) {
			if (cosmetic == null) {
				problems.add("cosmetics.cosmetics contains a null entry");
				continue;
			}
			if (cosmetic.id == null || cosmetic.id.isBlank()) {
				problems.add("cosmetics.cosmetics entry is missing an id");
				continue;
			}
			if (seen.contains(cosmetic.id)) {
				problems.add("cosmetics.cosmetics has a duplicate id: " + cosmetic.id);
			}
			seen.add(cosmetic.id);
			if (cosmetic.type == null || cosmetic.type.isBlank()) {
				problems.add("cosmetics.cosmetics." + cosmetic.id + ".type is missing");
			}
			if (!List.of("PARTICLE", "TITLE", "JOIN_EFFECT", "KILL_EFFECT", "VICTORY_EFFECT").contains(cosmetic.type)) {
				problems.add("cosmetics.cosmetics." + cosmetic.id + ".type is not supported: " + cosmetic.type);
			}
			if (cosmetic.price < 0L) {
				problems.add("cosmetics.cosmetics." + cosmetic.id + ".price must not be negative");
			}
			if (cosmetic.durationHours < 0) {
				problems.add("cosmetics.cosmetics." + cosmetic.id + ".durationHours must not be negative");
			}
		}
		return problems;
	}

	public static final class CosmeticConfig {
		public String id = "cosmetic";
		public String displayName = "Cosmetic";
		public String type = "PARTICLE";
		public String icon = "minecraft:name_tag";
		public String particle = "minecraft:happy_villager";
		public String title = "";
		public String rarity = "COMMON";
		public long price = 1000L;
		/** 0 = permanent, otherwise unlocked for this many hours. */
		public int durationHours = 0;
		public String description = "";
	}
}
