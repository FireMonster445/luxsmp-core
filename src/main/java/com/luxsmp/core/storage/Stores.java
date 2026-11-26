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
}
