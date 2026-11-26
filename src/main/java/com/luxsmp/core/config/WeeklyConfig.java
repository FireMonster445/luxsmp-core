package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings for the weekly game modes: bounty values per entity type and the duel rules.
 * Everything here is data driven so a server owner can retune both modes without a rebuild.
 */
public final class WeeklyConfig {
	public Bounties bounties = new Bounties();
	public Duels duels = new Duels();

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		problems.addAll(this.bounties.validate());
		problems.addAll(this.duels.validate());
		return problems;
	}

	public static final class Bounties {
		/** Bounty added per entity type id, for example "minecraft:zombie". Player kills use playerKillBounty. */
		public Map<String, Long> entityValues = new LinkedHashMap<>();
		/** Fallback for hostile mobs that are not listed in entityValues. */
		public long defaultMobBounty = 0L;
		/** Bounty added to the killer for a player kill; also the base value of a PvP bounty. */
		public long playerKillBounty = 2_500L;
		/** Upper bound for a single player's active bounty. */
		public long maxBounty = 1_000_000L;
		/** The same killer cannot earn a bounty for the same victim more often than this. */
		public int playerKillCooldownMinutes = 30;
		/** Send the killer a chat message whenever their bounty grows. */
		public boolean announceGains = true;
		/** How many players the bounty leaderboard displays. */
		public int leaderboardSize = 10;

		/** Bounty value for an entity type id; never negative. */
		public long valueFor(String entityTypeId) {
			long value;
			if ("minecraft:player".equals(entityTypeId)) {
				value = this.playerKillBounty;
			} else if (entityTypeId == null || entityTypeId.isBlank()) {
				value = this.defaultMobBounty;
			} else {
				value = this.entityValues.getOrDefault(entityTypeId, this.defaultMobBounty);
			}
			return Math.max(0L, value);
		}

		public List<String> validate() {
			List<String> problems = new ArrayList<>();
			if (this.playerKillBounty < 0L) {
				problems.add("weekly.bounties.playerKillBounty must not be negative");
			}
			if (this.defaultMobBounty < 0L) {
				problems.add("weekly.bounties.defaultMobBounty must not be negative");
			}
			if (this.maxBounty <= 0L) {
				problems.add("weekly.bounties.maxBounty must be greater than 0");
			}
			if (this.playerKillCooldownMinutes < 0) {
				problems.add("weekly.bounties.playerKillCooldownMinutes must not be negative");
			}
			if (this.leaderboardSize < 1 || this.leaderboardSize > 45) {
				problems.add("weekly.bounties.leaderboardSize must be between 1 and 45");
			}
			for (Map.Entry<String, Long> entry : this.entityValues.entrySet()) {
				if (entry.getKey() == null || entry.getKey().isBlank()) {
					problems.add("weekly.bounties.entityValues contains a blank entity id");
					continue;
				}
				if (entry.getValue() == null || entry.getValue() < 0L) {
					problems.add("weekly.bounties.entityValues." + entry.getKey() + " must not be negative");
				}
			}
			return problems;
		}
	}

	public static final class Duels {
		/** How long an unanswered challenge stays valid. */
		public int challengeExpirySeconds = 60;
		/** Freeze period between both wagers being reserved and the duel becoming ACTIVE. */
		public int countdownSeconds = 10;
		/** Largest single-side money wager. */
		public long maxMoneyWager = 500_000L;
		/** Increment used by the wager buttons in the duel screen. */
		public long moneyStep = 1_000L;
		/** A disconnect during an ACTIVE duel forfeits it to the opponent. */
		public boolean forfeitOnDisconnect = true;
		/** An ACTIVE duel that runs longer than this is cancelled and refunded. */
		public int maxDuelMinutes = 30;
		/** Finished and cancelled duels kept for history. */
		public int historyLimit = 100;
		public Arena arena = new Arena();

		public List<String> validate() {
			List<String> problems = new ArrayList<>();
			if (this.challengeExpirySeconds < 5 || this.challengeExpirySeconds > 600) {
				problems.add("weekly.duels.challengeExpirySeconds must be between 5 and 600");
			}
			if (this.countdownSeconds < 0 || this.countdownSeconds > 60) {
				problems.add("weekly.duels.countdownSeconds must be between 0 and 60");
			}
			if (this.maxMoneyWager < 0L) {
				problems.add("weekly.duels.maxMoneyWager must not be negative");
			}
			if (this.moneyStep < 1L) {
				problems.add("weekly.duels.moneyStep must be at least 1");
			}
			if (this.maxDuelMinutes < 1 || this.maxDuelMinutes > 240) {
				problems.add("weekly.duels.maxDuelMinutes must be between 1 and 240");
			}
			if (this.historyLimit < 10 || this.historyLimit > 1000) {
				problems.add("weekly.duels.historyLimit must be between 10 and 1000");
			}
			problems.addAll(this.arena.validate());
			return problems;
		}
	}

	public static final class Arena {
		/** When false, duels start wherever the players already are. */
		public boolean enabled = false;
		public String world = "minecraft:overworld";
		public double challengerX;
		public double challengerY = 64.0;
		public double challengerZ;
		public double targetX = 20.0;
		public double targetY = 64.0;
		public double targetZ;
		public float yaw;

		public List<String> validate() {
			List<String> problems = new ArrayList<>();
			if (this.world == null || this.world.isBlank()) {
				problems.add("weekly.duels.arena.world must be a dimension id");
			}
			if (!finite(this.challengerX) || !finite(this.challengerY) || !finite(this.challengerZ)
					|| !finite(this.targetX) || !finite(this.targetY) || !finite(this.targetZ)) {
				problems.add("weekly.duels.arena coordinates must be finite numbers");
			}
			return problems;
		}

		private static boolean finite(double value) {
			return !Double.isNaN(value) && !Double.isInfinite(value) && Math.abs(value) < 30_000_000.0;
		}
	}
}
