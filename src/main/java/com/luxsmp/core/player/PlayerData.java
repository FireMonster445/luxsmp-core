package com.luxsmp.core.player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All persistent per-player LuxSMP data. */
public final class PlayerData {
	public String uuid = "";
	public String name = "";
	/** Unopened crates by crate id. */
	public Map<String, Integer> crates = new LinkedHashMap<>();
	/** Most recent crate rewards, newest first. */
	public List<CrateRecord> crateHistory = new ArrayList<>();
	/** Opens since the last guaranteed reward, per crate id. */
	public Map<String, Integer> cratePity = new LinkedHashMap<>();
	/** Owned cosmetics. */
	public Set<String> cosmetics = new LinkedHashSet<>();
	/** Expiry timestamps for temporary cosmetics; 0 means permanent. */
	public Map<String, Long> cosmeticExpiry = new LinkedHashMap<>();
	/** Equipped cosmetic per type. */
	public Map<String, String> equipped = new LinkedHashMap<>();
	/** Active boost expiry timestamps. */
	public Map<String, Long> boosts = new LinkedHashMap<>();
	public Home home;
	/** Items that could not be delivered (full inventory) and are retried later. */
	public List<PendingGrant> pending = new ArrayList<>();
	/** Active bounty the player carries; other players can claim it by killing them. */
	public long bounty = 0L;
	/** Bounties this player has earned and may claim with /lux bounty. */
	public List<BountyClaim> claims = new ArrayList<>();
	/** Victim uuid to the last time a kill of that victim paid a bounty. */
	public Map<String, Long> killCooldowns = new LinkedHashMap<>();

	public int crateCount(String crateId) {
		return this.crates.getOrDefault(crateId, 0);
	}

	public void addCrates(String crateId, int amount) {
		int next = crateCount(crateId) + amount;
		if (next <= 0) {
			this.crates.remove(crateId);
		} else {
			this.crates.put(crateId, next);
		}
	}

	public boolean consumeCrate(String crateId) {
		int current = crateCount(crateId);
		if (current <= 0) {
			return false;
		}
		addCrates(crateId, -1);
		return true;
	}

	public boolean ownsCosmetic(String cosmeticId) {
		Long expiry = this.cosmeticExpiry.get(cosmeticId);
		if (expiry != null && expiry > 0L && expiry <= System.currentTimeMillis()) {
			this.cosmetics.remove(cosmeticId);
			this.cosmeticExpiry.remove(cosmeticId);
			return false;
		}
		return this.cosmetics.contains(cosmeticId);
	}

	public void addCosmetic(String cosmeticId, long expiryMillis) {
		this.cosmetics.add(cosmeticId);
		if (expiryMillis > 0L) {
			this.cosmeticExpiry.put(cosmeticId, expiryMillis);
		} else {
			this.cosmeticExpiry.remove(cosmeticId);
		}
	}

	public void addHistory(CrateRecord record) {
		this.crateHistory.add(0, record);
		while (this.crateHistory.size() > 50) {
			this.crateHistory.removeLast();
		}
	}

	public static final class Home {
		public String dimension = "minecraft:overworld";
		public double x;
		public double y;
		public double z;
		public float yaw;
		public float pitch;
	}

	public static final class CrateRecord {
		public String crate = "";
		public String reward = "";
		public long openedAt = 0L;
	}

	public static final class PendingGrant {
		public String item = "";
		public int amount = 1;
		public String reason = "";
		/** Full item encoding so enchantments and components survive a queued delivery. */
		public String data = "";
	}

	/** One bounty the killer can claim, created when a victim carrying a bounty is killed. */
	public static final class BountyClaim {
		public String id = "";
		public String victimUuid = "";
		public String victimName = "";
		public long amount = 0L;
		/** Entity type id of the victim, or minecraft:player. */
		public String killType = "";
		public long createdAt = 0L;
		public boolean claimed = false;
		public long claimedAt = 0L;
	}
}
