package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.List;

public final class MarketConfig {
	public int rotationHours = 168;
	public int offersPerRotation = 8;
	public List<OfferConfig> offers = new ArrayList<>();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.rotationHours < 1) {
			problems.add("market.rotationHours must be at least 1");
		}
		if (this.offersPerRotation < 1 || this.offersPerRotation > 21) {
			problems.add("market.offersPerRotation must be between 1 and 21");
		}
		if (this.offers.isEmpty()) {
			problems.add("market.offers must not be empty");
		}
		List<String> seen = new ArrayList<>();
		for (OfferConfig offer : this.offers) {
			if (offer == null) {
				problems.add("market.offers contains a null entry");
				continue;
			}
			if (offer.id == null || offer.id.isBlank()) {
				problems.add("market.offers entry is missing an id");
				continue;
			}
			if (seen.contains(offer.id)) {
				problems.add("market.offers has a duplicate id: " + offer.id);
			}
			seen.add(offer.id);
			if (offer.price < 0L) {
				problems.add("market.offers." + offer.id + ".price must not be negative");
			}
			if (offer.reward == null) {
				problems.add("market.offers." + offer.id + ".reward is missing");
			}
		}
		return problems;
	}

	public static final class OfferConfig {
		public String id = "offer";
		public String displayName = "Offer";
		public String icon = "minecraft:paper";
		public String rarity = "COMMON";
		public long price = 1000L;
		/** -1 means unlimited stock. */
		public int stock = 10;
		public boolean enabled = true;
		public RewardConfig reward = new RewardConfig();
	}

	public static final class RewardConfig {
		/** BOOST, CONSUMABLE, CRATE, COSMETIC, MONEY, MACHINE_UPGRADE_TOKEN */
		public String type = "CONSUMABLE";
		public String id = "";
		public int amount = 1;
		public int durationMinutes = 0;
	}
}
