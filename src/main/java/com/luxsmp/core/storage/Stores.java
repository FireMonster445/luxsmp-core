package com.luxsmp.core.storage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Container objects that Gson serialises for each data file. */
public final class Stores {
	private Stores() {
	}

	public static final class MachineStore {
		public List<MachineRecord> machines = new ArrayList<>();
	}

	public static final class MachineRecord {
		public String id = "";
		public String type = "";
		public String owner = "";
		public List<String> trusted = new ArrayList<>();
		public String dimension = "minecraft:overworld";
		public int x;
		public int y;
		public int z;
		public int level = 1;
		public Map<String, Integer> storage = new LinkedHashMap<>();
		public long createdAt = 0L;
		public long lastProducedAt = 0L;
		public boolean active = true;
	}

	public static final class PlayerStore {
		public Map<String, com.luxsmp.core.player.PlayerData> players = new LinkedHashMap<>();
	}

	public static final class MarketStore {
		public long rotationIndex = -1L;
		public long rotationStartedAt = 0L;
		public Map<String, Integer> stock = new LinkedHashMap<>();
		public Map<String, Long> soldTotals = new LinkedHashMap<>();
	}

	/** The active weekly game mode. Exactly one mode at a time. */
	public static final class WeekStore {
		public String activeMode = "NONE";
		public long activatedAt = 0L;
		public String activatedBy = "";
	}

	/** Every duel that is still pending, running or awaiting a payout, plus recent history. */
	public static final class DuelStore {
		public List<DuelRecord> duels = new ArrayList<>();
		public List<DuelRecord> history = new ArrayList<>();
	}

	public static final class DuelRecord {
		public String id = "";
		/** PENDING, ACCEPTED, COUNTDOWN, ACTIVE, FINISHED or CANCELLED. */
		public String state = "PENDING";
		public String challenger = "";
		public String challengerName = "";
		public String target = "";
		public String targetName = "";
		/** Money the challenger proposed; nothing is withdrawn until the target accepts. */
		public long proposedMoney = 0L;
		/** Money reserved from each side; the winner takes the sum. */
		public long challengerMoney = 0L;
		public long targetMoney = 0L;
		/** Item stakes requested by the challenger before the target accepts. */
		public List<DuelWager> challengerRequested = new ArrayList<>();
		/** Items actually removed from each inventory and held by the duel. */
		public List<DuelWager> challengerItems = new ArrayList<>();
		public List<DuelWager> targetItems = new ArrayList<>();
		public long createdAt = 0L;
		public long acceptedAt = 0L;
		public long countdownEndsAt = 0L;
		public long startedAt = 0L;
		public long endedAt = 0L;
		public String winner = "";
		public String winnerName = "";
		public String reason = "";
		/** A finished duel whose prize has not been paid yet. */
		public boolean payoutPending = false;
		/** A cancelled duel whose stake has not been returned yet. */
		public boolean refundPending = false;
		public boolean challengerRefunded = false;
		public boolean targetRefunded = false;
		public int payoutAttempts = 0;
	}

	/** One staked stack, stored as a full item-encoding so enchantments and components survive. */
	public static final class DuelWager {
		public String item = "";
		public int count = 1;
		/** JSON form of the complete stack; empty when only the item id is known. */
		public String data = "";
	}
}
