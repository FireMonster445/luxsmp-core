package com.luxsmp.core.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Live machine state. Converted to a record for persistence by {@link MachineManager}. */
public final class Machine {
	private final String id;
	private final MachineType type;
	private final UUID owner;
	private final Set<UUID> trusted;
	private final ResourceKey<Level> dimension;
	private final BlockPos pos;
	private int level;
	private final Map<String, Integer> storage;
	private final long createdAt;
	private long lastProducedAt;
	private boolean active;

	public Machine(String id, MachineType type, UUID owner, ResourceKey<Level> dimension, BlockPos pos,
			int level, long createdAt, long lastProducedAt) {
		this.id = id;
		this.type = type;
		this.owner = owner;
		this.dimension = dimension;
		this.pos = pos.immutable();
		this.level = level;
		this.createdAt = createdAt;
		this.lastProducedAt = lastProducedAt;
		this.storage = new LinkedHashMap<>();
		this.trusted = new LinkedHashSet<>();
		this.active = true;
	}

	public String id() {
		return this.id;
	}

	public MachineType type() {
		return this.type;
	}

	public UUID owner() {
		return this.owner;
	}

	public Set<UUID> trusted() {
		return this.trusted;
	}

	public ResourceKey<Level> dimension() {
		return this.dimension;
	}

	public BlockPos pos() {
		return this.pos;
	}

	public int level() {
		return this.level;
	}

	public void setLevel(int level) {
		this.level = Math.max(1, level);
	}

	public Map<String, Integer> storage() {
		return this.storage;
	}

	public long createdAt() {
		return this.createdAt;
	}

	public long lastProducedAt() {
		return this.lastProducedAt;
	}

	public void setLastProducedAt(long lastProducedAt) {
		this.lastProducedAt = lastProducedAt;
	}

	public boolean active() {
		return this.active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public boolean isOwner(UUID playerId) {
		return this.owner.equals(playerId);
	}

	public boolean canManage(UUID playerId) {
		return isOwner(playerId) || this.trusted.contains(playerId);
	}

	public int totalStored() {
		int total = 0;
		for (int amount : this.storage.values()) {
			total += amount;
		}
		return total;
	}

	public String dimensionId() {
		return this.dimension.identifier().toString();
	}

	public String positionKey() {
		return this.dimensionId() + ":" + this.pos.asLong();
	}

	/** Adds produced items up to a capacity, returning how many were accepted. */
	public int addItems(String itemId, int amount, int capacity) {
		if (amount <= 0 || itemId == null || itemId.isBlank()) {
			return 0;
		}
		int free = capacity - totalStored();
		if (free <= 0) {
			return 0;
		}
		int accepted = Math.min(amount, free);
		this.storage.merge(itemId, accepted, Integer::sum);
		return accepted;
	}
}
