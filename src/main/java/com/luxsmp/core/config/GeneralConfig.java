package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.List;

public final class GeneralConfig {
	/** Vanilla permission level required for /lux admin. */
	public int adminPermissionLevel = 2;
	/** Play feedback sounds on menu actions. */
	public boolean playSounds = true;
	/** Minimum milliseconds between two menu actions from the same player. */
	public long menuClickCooldownMs = 250L;
	/** Interval between background data saves. */
	public int autosaveSeconds = 60;
	/** Automatically give the Polymer resource pack to joining players (Polymer hosting). */
	public boolean resourcePackEnabled = true;
	/** Announce crate drops from mob kills to the player. */
	public boolean announceCrateDrops = true;

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		if (this.adminPermissionLevel < 0 || this.adminPermissionLevel > 4) {
			problems.add("general.adminPermissionLevel must be between 0 and 4");
		}
		if (this.menuClickCooldownMs < 0L || this.menuClickCooldownMs > 5000L) {
			problems.add("general.menuClickCooldownMs must be between 0 and 5000");
		}
		if (this.autosaveSeconds < 5) {
			problems.add("general.autosaveSeconds must be at least 5");
		}
		return problems;
	}
}
