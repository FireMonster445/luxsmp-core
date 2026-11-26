package com.luxsmp.core.machine;

import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.config.MachinesConfig;
import com.luxsmp.core.util.ProductionMath;
import com.luxsmp.core.util.WeightedTable;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Timestamp based production. Runs once per configured interval, never per tick, and does
 * not require chunks to be loaded or force-loaded.
 */
public final class MachineProductionManager {
	private final MachineManager machines;
	private final Supplier<LuxConfig> config;
	private final Logger logger;
	private final Random random = new Random();
	private final Map<MachineType, WeightedTable<MachinesConfig.DropEntry>> tables = new EnumMap<>(MachineType.class);
	private long lastRunAt;
	private long lastVerifyAt;

	public MachineProductionManager(MachineManager machines, Supplier<LuxConfig> config, Logger logger) {
		this.machines = machines;
		this.config = config;
		this.logger = logger;
		this.lastRunAt = System.currentTimeMillis();
	}

	public void invalidateCaches() {
		this.tables.clear();
	}

	public void tick(MinecraftServer server) {
		LuxConfig current = this.config.get();
		if (current == null) {
			return;
		}
		long now = System.currentTimeMillis();
		long interval = Math.max(5, current.machines.productionIntervalSeconds) * 1000L;
		if (now - this.lastRunAt < interval) {
			return;
		}
		this.lastRunAt = now;
		if (now - this.lastVerifyAt > 600_000L) {
			this.lastVerifyAt = now;
			try {
				this.machines.verifyLoadedBlocks(server);
			} catch (RuntimeException exception) {
				this.logger.warn("Machine block verification failed", exception);
			}
		}
		int produced = 0;
		for (Machine machine : this.machines.all()) {
			try {
				produced += produce(machine, now, current);
			} catch (RuntimeException exception) {
				this.logger.error("Machine production failed for {}", machine.id(), exception);
			}
		}
		if (produced > 0) {
			this.machines.persist();
		}
	}

	private int produce(Machine machine, long now, LuxConfig current) {
		if (!machine.active()) {
			return 0;
		}
		if (machine.lastProducedAt() <= 0L) {
			machine.setLastProducedAt(now);
			return 0;
		}
		long maxOffline = Math.max(0, current.machines.maxOfflineProductionHours) * 3_600_000L;
		long elapsed = ProductionMath.creditedMillis(now, machine.lastProducedAt(), maxOffline);
		if (elapsed < 1000L) {
			return 0;
		}
		int capacity = this.machines.capacity(machine);
		if (machine.totalStored() >= capacity) {
			// Storage is full: do not accumulate a backlog, start counting again from now.
			machine.setLastProducedAt(now);
			return 0;
		}
		double rate = this.machines.ratePerMinute(machine);
		int items = ProductionMath.itemsProduced(rate, elapsed);
		if (items <= 0) {
			return 0;
		}
		WeightedTable<MachinesConfig.DropEntry> table = tableFor(machine.type());
		if (table.isEmpty()) {
			return 0;
		}
		int accepted = 0;
		int producedUnits = 0;
		for (int i = 0; i < items; i++) {
			if (machine.totalStored() >= capacity) {
				break;
			}
			MachinesConfig.DropEntry drop = table.pick(this.random);
			if (drop == null) {
				break;
			}
			int amount = Math.max(1, drop.amount);
			int added = this.machines.insert(machine, drop.item, amount);
			if (added <= 0) {
				break;
			}
			accepted += added;
			producedUnits++;
		}
		if (producedUnits > 0) {
			long advanceItems = Math.min(items, producedUnits);
			long next = ProductionMath.advanceTimestamp(machine.lastProducedAt(), rate, (int) advanceItems, now);
			machine.setLastProducedAt(machine.totalStored() >= capacity ? now : next);
		}
		return accepted;
	}

	private WeightedTable<MachinesConfig.DropEntry> tableFor(MachineType type) {
		WeightedTable<MachinesConfig.DropEntry> cached = this.tables.get(type);
		if (cached != null) {
			return cached;
		}
		LuxConfig current = this.config.get();
		MachinesConfig.MachineTypeConfig typeConfig = current == null ? null : current.machines.types.get(type.name());
		if (typeConfig == null) {
			WeightedTable<MachinesConfig.DropEntry> empty = WeightedTable.of(java.util.List.of(), drop -> 0);
			this.tables.put(type, empty);
			return empty;
		}
		WeightedTable<MachinesConfig.DropEntry> table = WeightedTable.of(typeConfig.drops, drop -> drop.weight);
		this.tables.put(type, table);
		return table;
	}
}
