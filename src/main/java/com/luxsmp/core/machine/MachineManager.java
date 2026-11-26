package com.luxsmp.core.machine;

import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.config.MachinesConfig;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.storage.Stores;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** Owns machine instances, position/owner indexes and persistence. */
public final class MachineManager {
	private final DataManager data;
	private final Logger logger;
	private final Supplier<LuxConfig> config;

	private final Map<String, Machine> byId = new HashMap<>();
	private final Map<String, String> byPosition = new HashMap<>();
	private final Map<UUID, List<String>> byOwner = new HashMap<>();

	public MachineManager(DataManager data, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.logger = logger;
		this.config = config;
	}

	public void load() {
		this.byId.clear();
		this.byPosition.clear();
		this.byOwner.clear();
		for (Stores.MachineRecord record : this.data.machines().machines) {
			MachineType type = MachineType.parse(record.type);
			if (type == null) {
				this.logger.warn("Skipping machine {} with unknown type '{}'", record.id, record.type);
				continue;
			}
			ResourceKey<Level> dimension;
			try {
				dimension = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
						Identifier.parse(record.dimension));
			} catch (RuntimeException exception) {
				this.logger.warn("Skipping machine {} with invalid dimension '{}'", record.id, record.dimension);
				continue;
			}
			Machine machine = new Machine(record.id, type, UUID.fromString(record.owner), dimension,
					new BlockPos(record.x, record.y, record.z), record.level, record.createdAt, record.lastProducedAt);
			for (String trusted : record.trusted) {
				try {
					machine.trusted().add(UUID.fromString(trusted));
				} catch (IllegalArgumentException ignored) {
					// Ignore stale trust entries rather than failing the whole machine.
				}
			}
			for (Map.Entry<String, Integer> entry : record.storage.entrySet()) {
				if (entry.getValue() != null && entry.getValue() > 0) {
					machine.storage().put(entry.getKey(), entry.getValue());
				}
			}
			machine.setActive(record.active);
			index(machine);
		}
		this.logger.info("Loaded {} machines", this.byId.size());
	}

	private void index(Machine machine) {
		this.byId.put(machine.id(), machine);
		this.byPosition.put(machine.positionKey(), machine.id());
		this.byOwner.computeIfAbsent(machine.owner(), key -> new ArrayList<>()).add(machine.id());
	}

	private void unindex(Machine machine) {
		this.byId.remove(machine.id());
		this.byPosition.remove(machine.positionKey());
		List<String> owned = this.byOwner.get(machine.owner());
		if (owned != null) {
			owned.remove(machine.id());
			if (owned.isEmpty()) {
				this.byOwner.remove(machine.owner());
			}
		}
	}

	public Collection<Machine> all() {
		return List.copyOf(this.byId.values());
	}

	public Optional<Machine> byId(String id) {
		return Optional.ofNullable(this.byId.get(id));
	}

	public Optional<Machine> at(ResourceKey<Level> dimension, BlockPos pos) {
		String key = dimension.identifier() + ":" + pos.asLong();
		String id = this.byPosition.get(key);
		return id == null ? Optional.empty() : byId(id);
	}

	public List<Machine> ownedBy(UUID owner) {
		List<String> ids = this.byOwner.get(owner);
		if (ids == null || ids.isEmpty()) {
			return List.of();
		}
		List<Machine> result = new ArrayList<>(ids.size());
		for (String id : ids) {
			Machine machine = this.byId.get(id);
			if (machine != null) {
				result.add(machine);
			}
		}
		return result;
	}

	public int countOwned(UUID owner) {
		List<String> ids = this.byOwner.get(owner);
		return ids == null ? 0 : ids.size();
	}

	public boolean isAtAny(BlockPos pos) {
		for (Machine machine : this.byId.values()) {
			if (machine.pos().equals(pos)) {
				return true;
			}
		}
		return false;
	}

	public Machine create(MachineType type, UUID owner, ResourceKey<Level> dimension, BlockPos pos) {
		MachinesConfig.MachineTypeConfig typeConfig = typeConfig(type);
		if (typeConfig == null) {
			return null;
		}
		String positionKey = dimension.identifier() + ":" + pos.asLong();
		if (this.byPosition.containsKey(positionKey)) {
			return null;
		}
		long now = System.currentTimeMillis();
		Machine machine = new Machine(UUID.randomUUID().toString(), type, owner, dimension, pos, 1, now, now);
		index(machine);
		persist();
		return machine;
	}

	public void remove(Machine machine) {
		unindex(machine);
		persist();
	}

	public MachinesConfig.MachineTypeConfig typeConfig(MachineType type) {
		LuxConfig current = this.config.get();
		if (current == null) {
			return null;
		}
		return current.machines.types.get(type.name());
	}

	public int capacity(Machine machine) {
		MachinesConfig.MachineTypeConfig typeConfig = typeConfig(machine.type());
		if (typeConfig == null) {
			return 1;
		}
		return Math.max(1, typeConfig.level(machine.level()).storage);
	}

	public double ratePerMinute(Machine machine) {
		MachinesConfig.MachineTypeConfig typeConfig = typeConfig(machine.type());
		if (typeConfig == null) {
			return 0.0;
		}
		return Math.max(0.0, typeConfig.level(machine.level()).ratePerMinute);
	}

	public long upgradeCost(Machine machine) {
		MachinesConfig.MachineTypeConfig typeConfig = typeConfig(machine.type());
		if (typeConfig == null) {
			return 0L;
		}
		int next = machine.level() + 1;
		if (next > typeConfig.levelCount()) {
			return -1L;
		}
		return Math.max(0L, typeConfig.level(next).upgradeCost);
	}

	public int maxLevel(MachineType type) {
		MachinesConfig.MachineTypeConfig typeConfig = typeConfig(type);
		return typeConfig == null ? 1 : Math.max(1, typeConfig.levelCount());
	}

	public int stored(Machine machine) {
		return machine.totalStored();
	}

	public int insert(Machine machine, String itemId, int amount) {
		int accepted = machine.addItems(itemId, amount, capacity(machine));
		if (accepted > 0) {
			persist();
		}
		return accepted;
	}

	/** Moves machine storage into a player's inventory, queueing anything that does not fit. */
	public int collect(Machine machine, ServerPlayer player) {
		int moved = 0;
		List<Map.Entry<String, Integer>> entries = new ArrayList<>(machine.storage().entrySet());
		for (Map.Entry<String, Integer> entry : entries) {
			int remaining = entry.getValue();
			while (remaining > 0) {
				int batch = Math.min(remaining, 64);
				ItemStack stack = com.luxsmp.core.util.ItemStacks.stack(entry.getKey(), batch);
				if (stack.isEmpty()) {
					remaining -= batch;
					continue;
				}
				if (!player.getInventory().add(stack)) {
					PlayerData data = playerData(player);
					PlayerData.PendingGrant grant = new PlayerData.PendingGrant();
					grant.item = entry.getKey();
					grant.amount = batch;
					grant.reason = "machine_collect";
					data.pending.add(grant);
				}
				remaining -= batch;
				moved += batch;
			}
		}
		machine.storage().clear();
		persist();
		this.data.markDirty();
		return moved;
	}

	/** Returns leftover items to the machine, used when a collection is cancelled. */
	public void returnItems(Machine machine, Map<String, Integer> items) {
		for (Map.Entry<String, Integer> entry : items.entrySet()) {
			machine.addItems(entry.getKey(), entry.getValue(), capacity(machine));
		}
		persist();
	}

	public void grantContentsToOwner(Machine machine, UUID ownerId, ServerPlayer onlineOwner) {
		List<Map.Entry<String, Integer>> entries = new ArrayList<>(machine.storage().entrySet());
		PlayerData data = this.data.player(ownerId.toString(), null);
		for (Map.Entry<String, Integer> entry : entries) {
			int remaining = entry.getValue();
			while (remaining > 0) {
				int batch = Math.min(remaining, 64);
				ItemStack stack = com.luxsmp.core.util.ItemStacks.stack(entry.getKey(), batch);
				boolean delivered = false;
				if (onlineOwner != null && !stack.isEmpty()) {
					delivered = onlineOwner.getInventory().add(stack);
				}
				if (!delivered) {
					PlayerData.PendingGrant grant = new PlayerData.PendingGrant();
					grant.item = entry.getKey();
					grant.amount = batch;
					grant.reason = "machine_removed";
					data.pending.add(grant);
				}
				remaining -= batch;
			}
		}
		machine.storage().clear();
		this.data.markDirty();
	}

	public void persist() {
		List<Stores.MachineRecord> records = new ArrayList<>(this.byId.size());
		for (Machine machine : this.byId.values()) {
			Stores.MachineRecord record = new Stores.MachineRecord();
			record.id = machine.id();
			record.type = machine.type().name();
			record.owner = machine.owner().toString();
			record.trusted = new ArrayList<>();
			for (UUID trusted : machine.trusted()) {
				record.trusted.add(trusted.toString());
			}
			record.dimension = machine.dimensionId();
			record.x = machine.pos().getX();
			record.y = machine.pos().getY();
			record.z = machine.pos().getZ();
			record.level = machine.level();
			record.storage = new LinkedHashMap<>(machine.storage());
			record.createdAt = machine.createdAt();
			record.lastProducedAt = machine.lastProducedAt();
			record.active = machine.active();
			records.add(record);
		}
		this.data.machines().machines = records;
		this.data.markDirty();
	}

	/** Checks that the machine block still exists in a loaded chunk; deactivates orphans. */
	public void verifyLoadedBlocks(net.minecraft.server.MinecraftServer server) {
		for (Machine machine : new ArrayList<>(this.byId.values())) {
			net.minecraft.server.level.ServerLevel level = server.getLevel(machine.dimension());
			if (level == null) {
				continue;
			}
			BlockPos pos = machine.pos();
			if (!level.isLoaded(pos)) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof com.luxsmp.core.polymer.MachineBlock)) {
				this.logger.warn("Machine {} at {} {} has no machine block; deactivating it",
						machine.id(), machine.dimensionId(), pos);
				machine.setActive(false);
				persist();
			}
		}
	}

	public Block blockFor(MachineType type) {
		com.luxsmp.core.polymer.MachineBlock block = com.luxsmp.core.polymer.ModRegistry.machineBlock(type);
		return block == null ? Blocks.AIR : block;
	}

	private PlayerData playerData(ServerPlayer player) {
		return this.data.player(player.getUUID().toString(), player.getGameProfile().name());
	}

}
