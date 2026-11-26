package com.luxsmp.core.economy;

import com.luxsmp.core.config.EconomyConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.util.UUID;
import java.util.function.Consumer;

/** Selects the economy bridge at runtime and exposes purchase helpers. */
public final class EconomyManager {
	private final Logger logger;
	private final Consumer<String> transactionSink;
	private EconomyConfig config;
	private EconomyBridge bridge;
	private MinecraftServer server;
	private boolean warnedUnavailable;
	private boolean warnedMissing;
	private long lastProbeAt;

	public EconomyManager(Logger logger, Consumer<String> transactionSink) {
		this.logger = logger;
		this.transactionSink = transactionSink;
	}

	public void init(MinecraftServer server, EconomyConfig config) {
		this.server = server;
		this.config = config;
		this.attemptInit();
	}

	/**
	 * EconomyCraft installs its API provider during mod initialisation, which can finish
	 * after our server-start callback. Retry lazily so the bridge always ends up connected.
	 */
	private void attemptInit() {
		this.lastProbeAt = System.currentTimeMillis();
		if (!FabricLoader.getInstance().isModLoaded("economycraft")) {
			if (!this.warnedMissing) {
				this.warnedMissing = true;
				this.logger.error("EconomyCraft is not installed. All LuxSMP purchases are disabled. "
						+ "Install EconomyCraft 1.10.0_26.3 to enable the economy features.");
			}
			this.bridge = new UnavailableBridge();
			return;
		}
		try {
			EconomyCraftBridge candidate = new EconomyCraftBridge(this.server, this.logger);
			if (!candidate.available()) {
				this.bridge = new UnavailableBridge();
				return;
			}
			this.bridge = candidate;
			this.warnedUnavailable = false;
			this.logger.info("Using EconomyCraft Developer API v1 for all LuxSMP transactions");
		} catch (Throwable failure) {
			this.logger.error("Could not initialise the EconomyCraft bridge; purchases are disabled", failure);
			this.bridge = new UnavailableBridge();
		}
	}

	public EconomyBridge bridge() {
		return this.bridge == null ? new UnavailableBridge() : this.bridge;
	}

	public boolean available() {
		if (this.bridge != null && this.bridge.available()) {
			return true;
		}
		if (this.server != null && System.currentTimeMillis() - this.lastProbeAt > 5_000L) {
			this.attemptInit();
		}
		return this.bridge != null && this.bridge.available();
	}

	public long balance(UUID playerId) {
		return available() ? this.bridge.balance(playerId) : 0L;
	}

	public String format(long amount) {
		return available() ? this.bridge.format(amount) : amount + " coins";
	}

	public boolean canAfford(UUID playerId, long price) {
		return available() && this.bridge.balance(playerId) >= price;
	}

	/**
	 * Atomically validates the balance and withdraws. Returns true only when the money
	 * was actually taken.
	 */
	public boolean charge(UUID playerId, long price, String reason) {
		if (!available()) {
			return false;
		}
		if (price <= 0L) {
			return true;
		}
		if (this.bridge.balance(playerId) < price) {
			return false;
		}
		boolean success = this.bridge.withdraw(playerId, price, reason);
		if (success && this.config != null && this.config.logTransactions) {
			this.transactionSink.accept(transaction(playerId, "charge", price, reason));
		}
		return success;
	}

	/** Refund helper used when a granted purchase has to be rolled back. */
	public boolean refund(UUID playerId, long price, String reason) {
		if (!available()) {
			this.logger.error("Cannot refund {} to {} because the economy is unavailable", price, playerId);
			return false;
		}
		boolean success = this.bridge.deposit(playerId, price, reason);
		if (success && this.config != null && this.config.logTransactions) {
			this.transactionSink.accept(transaction(playerId, "refund", price, reason));
		}
		return success;
	}

	public boolean depositReward(UUID playerId, long amount, String reason) {
		if (!available()) {
			this.warnUnavailable();
			return false;
		}
		boolean success = this.bridge.deposit(playerId, amount, reason);
		if (success && this.config != null && this.config.logTransactions) {
			this.transactionSink.accept(transaction(playerId, "reward", amount, reason));
		}
		return success;
	}

	public boolean shouldRefundOnFailure() {
		return this.config == null || this.config.refundOnGrantFailure;
	}

	private void warnUnavailable() {
		if (!this.warnedUnavailable) {
			this.warnedUnavailable = true;
			this.logger.warn("A LuxSMP money reward could not be paid because EconomyCraft is unavailable");
		}
	}

	private static String transaction(UUID playerId, String kind, long amount, String reason) {
		return "{\"time\":" + System.currentTimeMillis() + ",\"player\":\"" + playerId
				+ "\",\"kind\":\"" + kind + "\",\"amount\":" + amount + ",\"reason\":\""
				+ reason.replace("\"", "'") + "\"}";
	}

	private static final class UnavailableBridge implements EconomyBridge {
		@Override
		public boolean available() {
			return false;
		}

		@Override
		public long balance(UUID playerId) {
			return 0L;
		}

		@Override
		public boolean withdraw(UUID playerId, long amount, String reason) {
			return false;
		}

		@Override
		public boolean deposit(UUID playerId, long amount, String reason) {
			return false;
		}

		@Override
		public String format(long amount) {
			return amount + " coins";
		}
	}
}
