package com.luxsmp.core.storage;

import com.luxsmp.core.player.PlayerData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns every persistent LuxSMP data file. All writes are atomic. Routine saves run on a
 * dedicated thread; critical saves (purchases, machine changes) are coalesced so a burst of
 * actions still results in at most one write per autosave window plus the shutdown flush.
 */
public final class DataManager {
	private final Logger logger;
	private final AtomicBoolean dirty = new AtomicBoolean(false);
	private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "LuxSMP-Data");
		thread.setDaemon(true);
		return thread;
	});

	private JsonStore<Stores.MachineStore> machines;
	private JsonStore<Stores.PlayerStore> players;
	private JsonStore<Stores.MarketStore> market;
	private JsonStore<Stores.WeekStore> week;
	private JsonStore<Stores.DuelStore> duels;
	private Path transactionLog;
	private long lastSaveAt;

	public DataManager(Logger logger) {
		this.logger = logger;
	}

	public void init(MinecraftServer server) {
		Path root = server.getWorldPath(LevelResource.ROOT).resolve("luxsmp-core");
		try {
			Files.createDirectories(root);
		} catch (IOException exception) {
			this.logger.error("Could not create LuxSMP data directory {}", root, exception);
		}
		this.machines = new JsonStore<>(root.resolve("machines.json"), Stores.MachineStore.class,
				new Stores.MachineStore(), this.logger);
		this.players = new JsonStore<>(root.resolve("players.json"), Stores.PlayerStore.class,
				new Stores.PlayerStore(), this.logger);
		this.market = new JsonStore<>(root.resolve("market.json"), Stores.MarketStore.class,
				new Stores.MarketStore(), this.logger);
		this.week = new JsonStore<>(root.resolve("week.json"), Stores.WeekStore.class,
				new Stores.WeekStore(), this.logger);
		this.duels = new JsonStore<>(root.resolve("duels.json"), Stores.DuelStore.class,
				new Stores.DuelStore(), this.logger);
		this.transactionLog = root.resolve("transactions.jsonl");
		this.machines.load();
		this.players.load();
		this.market.load();
		this.week.load();
		this.duels.load();
		this.lastSaveAt = System.currentTimeMillis();
		this.logger.info("LuxSMP data loaded from {}", root);
	}

	public Stores.MachineStore machines() {
		return this.machines.get();
	}

	public Stores.PlayerStore players() {
		return this.players.get();
	}

	public Stores.MarketStore market() {
		return this.market.get();
	}

	public Stores.WeekStore week() {
		return this.week.get();
	}

	public Stores.DuelStore duels() {
		return this.duels.get();
	}

	public PlayerData player(String uuid, String name) {
		return this.players.get().players.computeIfAbsent(uuid, key -> {
			PlayerData data = new PlayerData();
			data.uuid = key;
			data.name = name == null ? "" : name;
			return data;
		});
	}

	public void markDirty() {
		this.dirty.set(true);
	}

	/** Called from the server tick; saves at most once per autosave window. */
	public void tick(int autosaveSeconds, MinecraftServer server) {
		long now = System.currentTimeMillis();
		if (now - this.lastSaveAt < Math.max(5, autosaveSeconds) * 1000L) {
			return;
		}
		this.lastSaveAt = now;
		if (this.dirty.compareAndSet(true, false)) {
			this.saveAsync();
		}
	}

	public void saveAsync() {
		this.executor.execute(this::saveAllBlocking);
	}

	/** Writes every store. Must not be called on the server thread unless shutting down. */
	public synchronized void saveAllBlocking() {
		try {
			this.machines.save();
			this.players.save();
			this.market.save();
			this.week.save();
			this.duels.save();
		} catch (RuntimeException exception) {
			this.logger.error("Unexpected failure while saving LuxSMP data", exception);
			this.dirty.set(true);
		}
	}

	/**
	 * Writes every store on the calling thread. Used by transactions that must survive a crash
	 * (bounty claims, duel reservations and payouts).
	 */
	public void flushBlocking() {
		this.saveAllBlocking();
		this.dirty.set(false);
	}

	public void appendTransaction(String jsonLine) {
		if (this.transactionLog == null) {
			return;
		}
		this.executor.execute(() -> {
			try {
				Files.createDirectories(this.transactionLog.getParent());
				try (BufferedWriter writer = Files.newBufferedWriter(this.transactionLog, StandardCharsets.UTF_8,
						StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
					writer.write(jsonLine);
					writer.newLine();
				}
			} catch (IOException exception) {
				this.logger.warn("Could not append LuxSMP transaction log entry", exception);
			}
		});
	}

	public void shutdown() {
		this.executor.execute(this::saveAllBlocking);
		this.executor.shutdown();
		try {
			if (!this.executor.awaitTermination(15, TimeUnit.SECONDS)) {
				this.logger.warn("LuxSMP data writer did not finish in time; some recent changes may be missing");
				this.executor.shutdownNow();
			}
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
			this.executor.shutdownNow();
		}
	}
}
