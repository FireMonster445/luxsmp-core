package com.luxsmp.core.week;

import java.util.Locale;

/** The weekly game modes an administrator can activate. Only one may be active at a time. */
public enum WeeklyMode {
	NONE("none", "No Weekly Mode", "Weekly mode features are closed.", "minecraft:clock"),
	FARMING("farming", "Farming Week",
			"Black Market, machine purchases and /shop are open.", "minecraft:wheat"),
	PVP("pvp", "PvP Week", "Bounties and duels are open; /shop is closed.",
			"minecraft:iron_sword");

	private final String id;
	private final String displayName;
	private final String description;
	private final String icon;

	WeeklyMode(String id, String displayName, String description, String icon) {
		this.id = id;
		this.displayName = displayName;
		this.description = description;
		this.icon = icon;
	}

	public String id() {
		return this.id;
	}

	public String displayName() {
		return this.displayName;
	}

	public String description() {
		return this.description;
	}

	public String icon() {
		return this.icon;
	}

	public boolean farming() {
		return this == FARMING;
	}

	public boolean pvp() {
		return this == PVP;
	}

	/** Parses a config/command value; unknown values become {@link #NONE}. */
	public static WeeklyMode parse(String value) {
		if (value == null || value.isBlank()) {
			return NONE;
		}
		String normalised = value.trim().toUpperCase(Locale.ROOT);
		for (WeeklyMode mode : values()) {
			if (mode.name().equals(normalised) || mode.id.equalsIgnoreCase(normalised)) {
				return mode;
			}
		}
		return NONE;
	}
}
